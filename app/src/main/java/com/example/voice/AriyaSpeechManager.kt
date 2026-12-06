package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.VoicePersona
import com.example.service.AriyaWakeWordService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "AriyaSpeechManager"

/**
 * Low-latency Voice Pipeline Manager:
 * - Reuses initialized SpeechRecognizer & TextToSpeech instances
 * - Exposes live RMS microphone audio level for animated waveforms
 * - Supports streaming sentence-by-sentence TTS queue & instant interrupt
 * - Supports user-configured speed & pitch multipliers
 */
class AriyaSpeechManager(private val context: Context) {

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerLanguage: AppLanguage? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var currentActiveCallback: ((String) -> Unit)? = null
    private var lastQueuedUtteranceId: String? = null
    private var onSpeechCycleComplete: (() -> Unit)? = null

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
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == lastQueuedUtteranceId) {
                                _isSpeaking.value = false
                                onSpeechCycleComplete?.invoke()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == null || utteranceId == lastQueuedUtteranceId) {
                                _isSpeaking.value = false
                            }
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    private fun ensureRecognizer(): SpeechRecognizer {
        val existing = speechRecognizer
        if (existing != null) return existing
        val created = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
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
                _isListening.value = false
                _rmsLevel.value = 0f
                val lang = recognizerLanguage ?: AppLanguage.BENGALI
                _speechError.value = mapSpeechError(error, lang)
                AriyaWakeWordService.resumeAfterForegroundMic(context)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _rmsLevel.value = 0f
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
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer = created
        return created
    }

    fun startListening(
        language: AppLanguage,
        onFinalResult: (String) -> Unit
    ) {
        stopSpeaking()
        _speechError.value = null
        _partialTranscript.value = ""
        recognizerLanguage = language
        currentActiveCallback = onFinalResult

        if (!isRecognitionAvailable()) {
            _speechError.value = when (language) {
                AppLanguage.BENGALI -> "এই ডিভাইসে ভয়েস রিকগনিশন সার্ভিস উপলব্ধ নয়। নিচের টেক্সট বক্সে টাইপ করে কথা বলুন।"
                AppLanguage.ARABIC -> "خدمة التعرف على الصوت غير متوفرة على هذا الجهاز. يمكنك الكتابة أدناه."
                AppLanguage.ENGLISH -> "Speech recognition service is unavailable on this device. Please type below."
            }
            return
        }

        try {
            AriyaWakeWordService.pauseForForegroundMic(context)
            val recognizer = ensureRecognizer()
            runCatching { recognizer.cancel() }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _rmsLevel.value = 0f
            _speechError.value = e.localizedMessage ?: "Failed to start microphone recognition."
            AriyaWakeWordService.resumeAfterForegroundMic(context)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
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
    }

    fun destroy() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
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
