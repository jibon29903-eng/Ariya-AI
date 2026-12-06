package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.ui.navigation.AriyaRoutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

private const val WAKE_TAG = "AriyaWakeWordSvc"
private const val WAKE_CHANNEL_ID = "ariya_wake_word_channel"
private const val WAKE_NOTIFICATION_ID = 2050

/**
 * Foreground microphone wake-word service for "Hello ARIYA" (V4.0).
 * Strict safety & transparency:
 * - Only runs when explicitly enabled by user AND RECORD_AUDIO permission is granted.
 * - Always displays a persistent Android foreground microphone notification with Stop action.
 * - Never records or stores audio files.
 * - Automatically pauses when the foreground Voice screen manual mic is active.
 */
class AriyaWakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var preferencesRepository: UserPreferencesRepository

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var currentUiLanguage = AppLanguage.BENGALI
    private var currentAiLanguage = AppLanguage.BENGALI
    private var shouldKeepListening = false
    private var isHandlingWakeTrigger = false

    private val restartRunnable = Runnable {
        if (shouldKeepListening && !pausedForForegroundMic && !isHandlingWakeTrigger) {
            beginWakeRecognitionCycle()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = UserPreferencesRepository(applicationContext)
        createNotificationChannel()
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(applicationContext) { status ->
                isTtsReady = (status == TextToSpeech.SUCCESS)
                if (isTtsReady) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == "wake_reply") {
                                mainHandler.post {
                                    isHandlingWakeTrigger = false
                                    launchVoiceScreen(autoListen = true, quickCommand = null)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == "wake_reply") {
                                mainHandler.post {
                                    isHandlingWakeTrigger = false
                                    launchVoiceScreen(autoListen = true, quickCommand = null)
                                }
                            }
                        }
                    })
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServiceGracefully()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                pausedForForegroundMic = true
                _isListeningForWake.value = false
                mainHandler.removeCallbacks(restartRunnable)
                mainHandler.post { runCatching { speechRecognizer?.cancel() } }
                return START_STICKY
            }
            ACTION_RESUME -> {
                pausedForForegroundMic = false
                if (shouldKeepListening && !isHandlingWakeTrigger) {
                    scheduleNextCycle(500L)
                }
                return START_STICKY
            }
            else -> {
                val hasMic = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasMic) {
                    _lastEventMessage.value = "RECORD_AUDIO permission missing"
                    stopSelf()
                    return START_NOT_STICKY
                }

                serviceScope.launch {
                    val prefs = preferencesRepository.preferences.first()
                    currentUiLanguage = prefs.language
                    currentAiLanguage = prefs.aiResponseLanguage
                    mainHandler.post {
                        startForegroundWithNotification()
                    }
                }
                startForegroundWithNotification()
                shouldKeepListening = true
                pausedForForegroundMic = false
                _isRunning.value = true
                scheduleNextCycle(350L)
            }
        }
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification(currentUiLanguage)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                WAKE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(WAKE_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return null
        val existing = speechRecognizer
        if (existing != null) return existing
        val created = SpeechRecognizer.createSpeechRecognizer(applicationContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListeningForWake.value = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListeningForWake.value = false
            }

            override fun onError(error: Int) {
                _isListeningForWake.value = false
                if (shouldKeepListening && !pausedForForegroundMic && !isHandlingWakeTrigger) {
                    val delayMs = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        SpeechRecognizer.ERROR_CLIENT -> 1400L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            stopServiceGracefully()
                            return
                        }
                        else -> 700L
                    }
                    scheduleNextCycle(delayMs)
                }
            }

            override fun onResults(results: Bundle?) {
                _isListeningForWake.value = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val matchedTranscript = matches.firstOrNull { isWakeWordMatch(it) }
                if (matchedTranscript != null) {
                    handleWakeWordDetected(matchedTranscript)
                } else if (shouldKeepListening && !pausedForForegroundMic && !isHandlingWakeTrigger) {
                    scheduleNextCycle(450L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val matched = matches.firstOrNull { isWakeWordMatch(it) }
                if (matched != null && !isHandlingWakeTrigger) {
                    runCatching { speechRecognizer?.cancel() }
                    handleWakeWordDetected(matched)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer = created
        return created
    }

    private fun beginWakeRecognitionCycle() {
        if (!shouldKeepListening || pausedForForegroundMic || isHandlingWakeTrigger) return
        val recognizer = ensureRecognizer()
        if (recognizer == null) {
            _lastEventMessage.value = "SpeechRecognizer unavailable on device"
            _isListeningForWake.value = false
            return
        }
        runCatching {
            recognizer.cancel()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(intent)
        }.onFailure {
            Log.w(WAKE_TAG, "Wake cycle start failed", it)
            scheduleNextCycle(1500L)
        }
    }

    private fun handleWakeWordDetected(transcript: String) {
        if (isHandlingWakeTrigger) return
        isHandlingWakeTrigger = true
        _isListeningForWake.value = false
        mainHandler.removeCallbacks(restartRunnable)

        _wakeCount.value = _wakeCount.value + 1
        _lastEventMessage.value = transcript

        val followUp = extractPostWakeCommand(transcript)
        if (followUp.isNotBlank()) {
            isHandlingWakeTrigger = false
            launchVoiceScreen(autoListen = false, quickCommand = followUp)
            scheduleNextCycle(3500L)
            return
        }

        val replyPhrase = LocalizedStrings.forLanguage(currentAiLanguage).wakeWordGreetingReply
        val engine = tts
        if (isTtsReady && engine != null) {
            val locale = Locale.forLanguageTag(currentAiLanguage.bcp47Tag)
            val res = engine.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.ENGLISH)
            }
            engine.speak(replyPhrase, TextToSpeech.QUEUE_FLUSH, null, "wake_reply")
            mainHandler.postDelayed({
                if (isHandlingWakeTrigger) {
                    isHandlingWakeTrigger = false
                    launchVoiceScreen(autoListen = true, quickCommand = null)
                }
            }, 3500L)
        } else {
            isHandlingWakeTrigger = false
            launchVoiceScreen(autoListen = true, quickCommand = null)
        }
        scheduleNextCycle(4500L)
    }

    private fun launchVoiceScreen(autoListen: Boolean, quickCommand: String?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AriyaFloatingBubbleService.EXTRA_NAV_ROUTE, AriyaRoutes.VOICE)
            putExtra(AriyaFloatingBubbleService.EXTRA_AUTO_LISTEN, autoListen)
            if (!quickCommand.isNullOrBlank()) {
                putExtra(AriyaFloatingBubbleService.EXTRA_QUICK_COMMAND, quickCommand)
            }
        }
        runCatching { startActivity(intent) }
    }

    private fun scheduleNextCycle(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun stopServiceGracefully() {
        shouldKeepListening = false
        pausedForForegroundMic = false
        isHandlingWakeTrigger = false
        _isListeningForWake.value = false
        _isRunning.value = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun buildNotification(language: AppLanguage): Notification {
        val strings = LocalizedStrings.forLanguage(language)
        val openIntent = PendingIntent.getActivity(
            this,
            30,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AriyaFloatingBubbleService.EXTRA_NAV_ROUTE, AriyaRoutes.VOICE)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            31,
            Intent(this, AriyaWakeWordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, WAKE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.wakeWordTitle)
            .setContentText(strings.wakeWordActiveBadge)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, strings.stopSpeaking, stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WAKE_CHANNEL_ID,
                "ARIYA Wake Word Microphone",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Visible status notification while Hello ARIYA wake word listening is enabled"
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        shouldKeepListening = false
        _isListeningForWake.value = false
        _isRunning.value = false
        mainHandler.removeCallbacksAndMessages(null)
        runCatching {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
        runCatching {
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.ariya.ACTION_START_WAKE_WORD"
        const val ACTION_STOP = "com.example.ariya.ACTION_STOP_WAKE_WORD"
        const val ACTION_PAUSE = "com.example.ariya.ACTION_PAUSE_WAKE_WORD"
        const val ACTION_RESUME = "com.example.ariya.ACTION_RESUME_WAKE_WORD"

        private val wakePhrases = listOf(
            "hello ariya",
            "hello aria",
            "hello aliya",
            "hey ariya",
            "hey aria",
            "hi ariya",
            "hi aria",
            "হ্যালো আরিয়া",
            "হেলো আরিয়া",
            "مرحبا أريا",
            "مرحبا اريا",
            "أهلا أريا"
        )

        @Volatile
        private var pausedForForegroundMic = false

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isListeningForWake = MutableStateFlow(false)
        val isListeningForWake: StateFlow<Boolean> = _isListeningForWake.asStateFlow()

        private val _lastEventMessage = MutableStateFlow("")
        val lastEventMessage: StateFlow<String> = _lastEventMessage.asStateFlow()

        private val _wakeCount = MutableStateFlow(0)
        val wakeCount: StateFlow<Int> = _wakeCount.asStateFlow()

        fun isWakeWordMatch(transcript: String): Boolean {
            val normalized = transcript.trim().lowercase().replace(Regex("\\s+"), " ")
            if (normalized.isEmpty()) return false
            return wakePhrases.any { phrase -> normalized.contains(phrase) }
        }

        fun extractPostWakeCommand(transcript: String): String {
            var remaining = transcript.trim()
            for (phrase in wakePhrases) {
                val idx = remaining.lowercase().indexOf(phrase)
                if (idx >= 0) {
                    remaining = (remaining.substring(0, idx) + remaining.substring(idx + phrase.length)).trim()
                    break
                }
            }
            return remaining.trim(',', '.', '!', '?', '।', ' ')
        }

        fun start(context: Context) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return
            val intent = Intent(context, AriyaWakeWordService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AriyaWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
            _isRunning.value = false
            _isListeningForWake.value = false
        }

        fun pauseForForegroundMic(context: Context) {
            if (!_isRunning.value) return
            pausedForForegroundMic = true
            runCatching {
                context.startService(
                    Intent(context, AriyaWakeWordService::class.java).apply { action = ACTION_PAUSE }
                )
            }
        }

        fun resumeAfterForegroundMic(context: Context) {
            if (!_isRunning.value) return
            pausedForForegroundMic = false
            runCatching {
                context.startService(
                    Intent(context, AriyaWakeWordService::class.java).apply { action = ACTION_RESUME }
                )
            }
        }
    }
}
