package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.model.AssistantStatus
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import com.example.model.VoicePersona
import com.example.service.AriyaWakeWordService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "AriyaSpeechManager"
private const val INITIAL_BACKOFF_MS = 500L
private const val MAX_BACKOFF_MS = 5000L
private const val MAX_CONSECUTIVE_FAILURES = 5

/**
 * Low-latency, Self-Healing Voice Pipeline Manager (V4.0.1):
 * - Automatically recreates SpeechRecognizer after cancel() -> destroy() on recoverable errors
 *   (ERROR_SERVER_DISCONNECTED 11, network errors, timeouts, no-match, busy) with backoff 500ms..5s
 * - Surfaces neutral "Reconnecting..." state while auto-retrying; only surfaces red error after
 *   5 consecutive failures in a row
 * - Guards against starting overlapping recognizer sessions
 * - Exposes live RMS microphone audio level for animated waveforms & streaming TTS queue
 */
class AriyaSpeechManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isReconnecting = MutableStateFlow(false)
    val isReconnecting: StateFlow<Boolean> = _isReconnecting.asStateFlow()

    private val _consecutiveFailures = MutableStateFlow(0)
    val consecutiveFailures: StateFlow<Int> = _consecutiveFailures.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    private val _lastErrorType = MutableStateFlow<ErrorType?>(null)
    val lastErrorType: StateFlow<ErrorType?> = _lastErrorType.asStateFlow()

    private val _assistantStatus = MutableStateFlow<AssistantStatus>(AssistantStatus.Idle)
    val assistantStatus: StateFlow<AssistantStatus> = _assistantStatus.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerLanguage: AppLanguage? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var currentActiveCallback: ((String) -> Unit)? = null
    private var lastQueuedUtteranceId: String? = null
    private var onSpeechCycleComplete: (() -> Unit)? = null

    private var isRecognitionInFlight = false
    private var userRequestedStop = false
    private var currentBackoffMs = INITIAL_BACKOFF_MS

    private val retryRunnable = Runnable {
        if (!userRequestedStop && !isRecognitionInFlight) {
            val lang = recognizerLanguage ?: return@Runnable
            val callback = currentActiveCallback ?: return@Runnable
            startRecognitionCycle(lang, callback)
        }
    }

    init {
        initTts()
    }

    fun setOnSpeechCycleComplete(listener: (() -> Unit)?) {
        onSpeechCycleComplete = listener
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                isTtsReady = (status == TextToSpeech.SUCCESS)
                if (isTtsReady) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                            if (!_isListening.value) {
                                _assistantStatus.value = AssistantStatus.Speaking
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == lastQueuedUtteranceId) {
                                _isSpeaking.value = false
                                if (!_isListening.value && _lastErrorType.value == null) {
                                    _assistantStatus.value = AssistantStatus.Idle
                                }
                                onSpeechCycleComplete?.invoke()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == lastQueuedUtteranceId) {
                                _isSpeaking.value = false
                                _lastErrorType.value = ErrorType.TTS_NOT_AVAILABLE
                                _assistantStatus.value = AssistantStatus.Error(ErrorType.TTS_NOT_AVAILABLE, recoverable = true)
                            }
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    fun isTtsAvailable(): Boolean = isTtsReady

    fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    private fun createFreshRecognizer(): SpeechRecognizer {
        destroyRecognizerSafely()
        val created = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isRecognitionInFlight = true
                _isListening.value = true
                _isReconnecting.value = false
                _lastErrorType.value = null
                _assistantStatus.value = AssistantStatus.Recording
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                _rmsLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _rmsLevel.value = 0f
            }

            override fun onError(error: Int) {
                handleRecognitionError(error)
            }

            override fun onResults(results: Bundle?) {
                isRecognitionInFlight = false
                _isListening.value = false
                _rmsLevel.value = 0f
                resetRetryState()
                destroyRecognizerSafely()

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    _partialTranscript.value = text
                    currentActiveCallback?.invoke(text)
                }
                AriyaWakeWordService.resumeAfterForegroundMic(context)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    _partialTranscript.value = text
                    resetRetryState()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer = created
        return created
    }

    private fun destroyRecognizerSafely() {
        val existing = speechRecognizer
        speechRecognizer = null
        isRecognitionInFlight = false
        _isListening.value = false
        _rmsLevel.value = 0f
        if (existing != null) {
            runCatching { existing.cancel() }
            runCatching { existing.destroy() }
        }
    }

    private fun resetRetryState() {
        currentBackoffMs = INITIAL_BACKOFF_MS
        _consecutiveFailures.value = 0
        _isReconnecting.value = false
        _speechError.value = null
        _lastErrorType.value = null
        if (!_isSpeaking.value && !_isListening.value) {
            _assistantStatus.value = AssistantStatus.Idle
        }
    }

    internal fun handleRecognitionError(error: Int) {
        isRecognitionInFlight = false
        _isListening.value = false
        _rmsLevel.value = 0f
        destroyRecognizerSafely()

        if (userRequestedStop) {
            _isReconnecting.value = false
            _assistantStatus.value = AssistantStatus.Idle
            mainHandler.removeCallbacks(retryRunnable)
            return
        }

        val lang = recognizerLanguage ?: AppLanguage.BENGALI
        val mappedErrorType = toErrorType(error)
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            _isReconnecting.value = false
            _lastErrorType.value = ErrorType.MIC_PERMISSION_DENIED
            _assistantStatus.value = AssistantStatus.Error(ErrorType.MIC_PERMISSION_DENIED, recoverable = true)
            _speechError.value = mapSpeechError(error, lang)
            AriyaWakeWordService.resumeAfterForegroundMic(context)
            return
        }

        val isRecoverable = when (error) {
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> true
            else -> false
        }

        if (isRecoverable && currentActiveCallback != null) {
            val failures = _consecutiveFailures.value + 1
            _consecutiveFailures.value = failures
            if (failures < MAX_CONSECUTIVE_FAILURES) {
                _isReconnecting.value = true
                _speechError.value = null
                val delay = currentBackoffMs
                currentBackoffMs = (currentBackoffMs * 2L).coerceAtMost(MAX_BACKOFF_MS)
                mainHandler.removeCallbacks(retryRunnable)
                mainHandler.postDelayed(retryRunnable, delay)
                return
            }
        }

        _isReconnecting.value = false
        _lastErrorType.value = mappedErrorType
        _assistantStatus.value = AssistantStatus.Error(mappedErrorType, recoverable = true)
        _speechError.value = mapSpeechError(error, lang)
        AriyaWakeWordService.resumeAfterForegroundMic(context)
    }

    fun startListening(
        language: AppLanguage,
        onFinalResult: (String) -> Unit
    ) {
        val wasSpeaking = _isSpeaking.value || (runCatching { tts?.isSpeaking == true }.getOrDefault(false))
        stopSpeaking()
        mainHandler.removeCallbacks(retryRunnable)
        userRequestedStop = false
        resetRetryState()
        _partialTranscript.value = ""
        recognizerLanguage = language
        currentActiveCallback = onFinalResult

        if (isRecognitionInFlight) {
            destroyRecognizerSafely()
        }
        if (wasSpeaking) {
            mainHandler.postDelayed({
                if (!userRequestedStop && !isRecognitionInFlight) {
                    startRecognitionCycle(language, onFinalResult)
                }
            }, 260L)
        } else {
            startRecognitionCycle(language, onFinalResult)
        }
    }

    private fun startRecognitionCycle(
        language: AppLanguage,
        onFinalResult: (String) -> Unit
    ) {
        if (userRequestedStop || isRecognitionInFlight) return

        if (!isRecognitionAvailable()) {
            _isReconnecting.value = false
            _lastErrorType.value = ErrorType.WAKE_ENGINE_MISSING
            _assistantStatus.value = AssistantStatus.WakeEngineNotInstalled
            _speechError.value = when (language) {
                AppLanguage.BENGALI -> "এই ডিভাইসে ভয়েস রিকগনিশন সার্ভিস উপলব্ধ নয়। নিচের টেক্সট বক্সে টাইপ করে কথা বলুন।"
                AppLanguage.ARABIC -> "خدمة التعرف على الصوت غير متوفرة على هذا الجهاز. يمكنك الكتابة أدناه."
                AppLanguage.ENGLISH -> "Speech recognition service is unavailable on this device. Please type below."
            }
            return
        }

        currentActiveCallback = onFinalResult
        recognizerLanguage = language

        try {
            AriyaWakeWordService.pauseForForegroundMic(context)
            val recognizer = createFreshRecognizer()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 7000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            }
            isRecognitionInFlight = true
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isRecognitionInFlight = false
            _isListening.value = false
            _rmsLevel.value = 0f
            _isReconnecting.value = false
            _speechError.value = e.localizedMessage ?: "Failed to start microphone recognition."
            AriyaWakeWordService.resumeAfterForegroundMic(context)
        }
    }

    fun retryListening(fallbackLanguage: AppLanguage? = null) {
        val lang = recognizerLanguage ?: fallbackLanguage ?: AppLanguage.BENGALI
        val callback = currentActiveCallback ?: return
        resetRetryState()
        userRequestedStop = false
        mainHandler.removeCallbacks(retryRunnable)
        destroyRecognizerSafely()
        startRecognitionCycle(lang, callback)
    }

    fun stopListening() {
        userRequestedStop = true
        mainHandler.removeCallbacks(retryRunnable)
        _isReconnecting.value = false
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        isRecognitionInFlight = false
        _isListening.value = false
        _rmsLevel.value = 0f
        AriyaWakeWordService.resumeAfterForegroundMic(context)
    }

    fun speak(
        text: String,
        language: AppLanguage,
        persona: VoicePersona,
        speedMultiplier: Float = 1.0f,
        pitchMultiplier: Float = 1.0f
    ) {
        speakInternal(text, language, persona, speedMultiplier, pitchMultiplier, TextToSpeech.QUEUE_FLUSH)
    }

    fun speakStreamingChunk(
        sentence: String,
        language: AppLanguage,
        persona: VoicePersona,
        speedMultiplier: Float = 1.0f,
        pitchMultiplier: Float = 1.0f,
        flushFirst: Boolean = false
    ) {
        val queueMode = if (flushFirst) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        speakInternal(sentence, language, persona, speedMultiplier, pitchMultiplier, queueMode)
    }

    private fun speakInternal(
        text: String,
        language: AppLanguage,
        persona: VoicePersona,
        speedMultiplier: Float,
        pitchMultiplier: Float,
        queueMode: Int
    ) {
        val engine = tts ?: return
        if (!isTtsReady || text.isBlank()) return

        val locale = Locale.forLanguageTag(language.bcp47Tag)
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.ENGLISH)
        }
        engine.setPitch((persona.pitch * pitchMultiplier).coerceIn(0.6f, 1.6f))
        engine.setSpeechRate((persona.speechRate * speedMultiplier).coerceIn(0.6f, 1.7f))
        val cleanText = text.replace("**", "").replace("#", "").replace("`", "").take(3800)
        val utteranceId = "ariya_${System.nanoTime()}"
        lastQueuedUtteranceId = utteranceId
        engine.speak(cleanText, queueMode, null, utteranceId)
    }

    fun stopSpeaking() {
        lastQueuedUtteranceId = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun interruptAll() {
        stopListening()
        stopSpeaking()
        currentActiveCallback = null
    }

    fun clearError() {
        _speechError.value = null
        _consecutiveFailures.value = 0
        _isReconnecting.value = false
    }

    fun destroy() {
        userRequestedStop = true
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizerSafely()
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }

    fun toErrorType(errorCode: Int): ErrorType = when (errorCode) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ErrorType.MIC_PERMISSION_DENIED
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> ErrorType.MIC_BUSY
        SpeechRecognizer.ERROR_AUDIO,
        SpeechRecognizer.ERROR_CLIENT -> ErrorType.MIC_INIT_FAILED
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> ErrorType.NETWORK_OFFLINE
        12, // ERROR_LANGUAGE_NOT_SUPPORTED (API 31+)
        13  // ERROR_LANGUAGE_UNAVAILABLE (API 31+)
        -> ErrorType.STT_LANGUAGE_UNAVAILABLE
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> ErrorType.WAKE_ENGINE_DISCONNECTED
        else -> ErrorType.MIC_INIT_FAILED
    }

    private fun mapSpeechError(errorCode: Int, language: AppLanguage): String = when (errorCode) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> when (language) {
            AppLanguage.BENGALI -> "স্পষ্ট কোনো কথা শোনা যায়নি। আবার চেষ্টা করুন বা নিচে লিখুন।"
            AppLanguage.ARABIC -> "لم يتم التقاط صوت واضح. حاول مرة أخرى أو اكتب أدناه."
            AppLanguage.ENGLISH -> "No speech detected. Try again or type below."
        }
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> when (language) {
            AppLanguage.BENGALI -> "মাইক্রোফোনের অনুমতি প্রয়োজন।"
            AppLanguage.ARABIC -> "مطلوب إذن الميكروفون."
            AppLanguage.ENGLISH -> "Microphone permission is required."
        }
        else -> when (language) {
            AppLanguage.BENGALI -> "ভয়েস ইনপুটে সমস্যা হয়েছে (কোড $errorCode)। আবার চেষ্টা করুন।"
            AppLanguage.ARABIC -> "تعذر التعرف على الصوت (رمز $errorCode)."
            AppLanguage.ENGLISH -> "Speech input error (code $errorCode). Please retry."
        }
    }
}
