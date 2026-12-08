package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.BatteryManager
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
import com.example.core.AriyaConstants
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.LocalizedStrings
import com.example.domain.model.AssistantStatus
import com.example.domain.model.ErrorType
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

enum class WakeWordStatus {
    IDLE,
    STARTING,
    LISTENING,
    PAUSED_FOR_SESSION,
    RECONNECTING,
    FAILED,
    DETECTED
}

/**
 * Foreground microphone wake-word service for "Hello ARIYA" (V6.2).
 * Features self-healing, WakeWordStatus, lastErrorCode, pauseForSession, resumeAfterSession, and retry.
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
    private var lowBatteryAutoPauseEnabled = true
    internal var shouldKeepListening = false
    private var isHandlingWakeTrigger = false
    private var isRecognitionInFlight = false
    private var currentBackoffDelayMs = INITIAL_RETRY_DELAY_MS
    private var batteryReceiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            intent ?: return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val statusVal = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = statusVal == BatteryManager.BATTERY_STATUS_CHARGING ||
                statusVal == BatteryManager.BATTERY_STATUS_FULL
            if (level >= 0) {
                val pct = ((level * 100f) / scale).toInt().coerceIn(0, 100)
                _batteryPercent.value = pct
                val isLow = pct <= AriyaConstants.LOW_BATTERY_THRESHOLD_PERCENT && !isCharging
                if (isLow && lowBatteryAutoPauseEnabled && shouldKeepListening) {
                    _lowBatteryPaused.value = true
                    _lastEventMessage.value = "Low battery ($pct%): Wake Word auto-paused"
                    stopServiceGracefully()
                } else if (!isLow) {
                    _lowBatteryPaused.value = false
                }
            }
        }
    }

    private val wakeReplyFallbackRunnable = Runnable {
        if (isHandlingWakeTrigger) {
            isHandlingWakeTrigger = false
            runCatching { tts?.stop() }
            launchVoiceScreen(autoListen = true, quickCommand = null)
        }
    }

    private val restartRunnable = Runnable {
        if (shouldKeepListening && !isStopRequested && !pausedForForegroundMic && !isHandlingWakeTrigger) {
            beginWakeRecognitionCycle()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = UserPreferencesRepository(applicationContext)
        createNotificationChannel()
        initTts()
        runCatching {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            batteryReceiverRegistered = true
        }
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(applicationContext) { statusResult ->
                isTtsReady = (statusResult == TextToSpeech.SUCCESS)
                if (isTtsReady) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == "wake_reply") {
                                mainHandler.removeCallbacks(wakeReplyFallbackRunnable)
                                mainHandler.postDelayed({
                                    if (isHandlingWakeTrigger) {
                                        isHandlingWakeTrigger = false
                                        launchVoiceScreen(autoListen = true, quickCommand = null)
                                    }
                                }, 320L)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == "wake_reply") {
                                mainHandler.removeCallbacks(wakeReplyFallbackRunnable)
                                mainHandler.postDelayed({
                                    if (isHandlingWakeTrigger) {
                                        isHandlingWakeTrigger = false
                                        launchVoiceScreen(autoListen = true, quickCommand = null)
                                    }
                                }, 200L)
                            }
                        }
                    })
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            AriyaConstants.ACTION_EMERGENCY_STOP_ALL -> {
                AriyaAccessibilityService.triggerEmergencyStop()
                AriyaScreenCaptureService.stopSharing(applicationContext)
                AriyaFloatingBubbleService.stop(applicationContext)
                stopServiceGracefully()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopServiceGracefully()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                pausedForForegroundMic = true
                _isListeningForWake.value = false
                _status.value = WakeWordStatus.PAUSED_FOR_SESSION
                _engineState.value = WakeEngineState.STARTING
                mainHandler.removeCallbacks(restartRunnable)
                mainHandler.post { destroyRecognizerSafely() }
                return START_STICKY
            }
            ACTION_RESUME -> {
                pausedForForegroundMic = false
                if (shouldKeepListening && !isStopRequested && !isHandlingWakeTrigger) {
                    _status.value = WakeWordStatus.STARTING
                    _engineState.value = WakeEngineState.STARTING
                    scheduleNextCycle(INITIAL_RETRY_DELAY_MS)
                }
                return START_STICKY
            }
            ACTION_RETRY -> {
                val hasMic = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasMic) {
                    stopServiceGracefully()
                    return START_NOT_STICKY
                }
                isStopRequested = false
                shouldKeepListening = true
                pausedForForegroundMic = false
                isHandlingWakeTrigger = false
                _isRunning.value = true
                resetBackoffAndFailures()
                _status.value = WakeWordStatus.STARTING
                _engineState.value = WakeEngineState.STARTING
                startForegroundWithNotification()
                mainHandler.removeCallbacks(restartRunnable)
                mainHandler.post {
                    destroyRecognizerSafely()
                    if (shouldKeepListening && !isStopRequested && !pausedForForegroundMic && !isHandlingWakeTrigger) {
                        scheduleNextCycle(150L)
                    }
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
                    _status.value = WakeWordStatus.FAILED
                    _engineState.value = WakeEngineState.STOPPED
                    stopSelf()
                    return START_NOT_STICKY
                }

                isStopRequested = false
                shouldKeepListening = true
                pausedForForegroundMic = false
                isHandlingWakeTrigger = false
                resetBackoffAndFailures()
                _isRunning.value = true
                _status.value = WakeWordStatus.STARTING
                _engineState.value = WakeEngineState.STARTING

                serviceScope.launch {
                    val prefs = preferencesRepository.preferences.first()
                    currentUiLanguage = prefs.language
                    currentAiLanguage = prefs.aiResponseLanguage
                    lowBatteryAutoPauseEnabled = prefs.lowBatteryAutoPauseWakeWord
                    val (isLow, pct) = readBatteryState(applicationContext)
                    _batteryPercent.value = pct
                    if (isLow && lowBatteryAutoPauseEnabled) {
                        _lowBatteryPaused.value = true
                        mainHandler.post { stopServiceGracefully() }
                        return@launch
                    } else {
                        _lowBatteryPaused.value = false
                    }
                    mainHandler.post {
                        if (shouldKeepListening && !isStopRequested) {
                            startForegroundWithNotification()
                        }
                    }
                }
                startForegroundWithNotification()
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

    private fun createFreshRecognizer(): SpeechRecognizer? {
        destroyRecognizerSafely()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return null
        val created = SpeechRecognizer.createSpeechRecognizer(applicationContext)
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isRecognitionInFlight = true
                _isListeningForWake.value = true
                _isReconnecting.value = false
                _wakeErrorAfterRetries.value = null
                _lastErrorCode.value = null
                _status.value = WakeWordStatus.LISTENING
                _engineState.value = WakeEngineState.LISTENING
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListeningForWake.value = false
                if (shouldKeepListening && !isStopRequested) {
                    _status.value = WakeWordStatus.STARTING
                    _engineState.value = WakeEngineState.STARTING
                }
            }

            override fun onError(error: Int) {
                handleRecognitionError(error)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                handleRecognitionResults(matches)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                handlePartialRecognitionResults(matches)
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
        _isListeningForWake.value = false
        if (existing != null) {
            runCatching { existing.cancel() }
            runCatching { existing.destroy() }
        }
    }

    private fun beginWakeRecognitionCycle() {
        if (!shouldKeepListening || isStopRequested || pausedForForegroundMic || isHandlingWakeTrigger) return
        if (isRecognitionInFlight) return

        val recognizer = createFreshRecognizer()
        if (recognizer == null) {
            _lastEventMessage.value = "SpeechRecognizer unavailable on device"
            _isListeningForWake.value = false
            _isReconnecting.value = false
            _wakeErrorAfterRetries.value = SpeechRecognizer.ERROR_CLIENT
            _lastErrorCode.value = SpeechRecognizer.ERROR_CLIENT
            _status.value = WakeWordStatus.FAILED
            _engineState.value = WakeEngineState.FAILED
            shouldKeepListening = false
            isRecognitionInFlight = false
            return
        }
        val isRec = _isReconnecting.value
        _status.value = if (isRec) WakeWordStatus.RECONNECTING else WakeWordStatus.STARTING
        _engineState.value = if (isRec) WakeEngineState.RECONNECTING else WakeEngineState.STARTING
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            isRecognitionInFlight = true
            recognizer.startListening(intent)
        }.onFailure {
            Log.w(WAKE_TAG, "Wake cycle start failed", it)
            handleRecognitionError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    internal fun handleRecognitionError(error: Int) {
        isRecognitionInFlight = false
        _isListeningForWake.value = false
        destroyRecognizerSafely()
        _lastErrorCode.value = error

        if (!shouldKeepListening || isStopRequested) {
            mainHandler.removeCallbacks(restartRunnable)
            _isReconnecting.value = false
            _status.value = WakeWordStatus.IDLE
            _engineState.value = WakeEngineState.STOPPED
            return
        }
        if (pausedForForegroundMic || isHandlingWakeTrigger) return

        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            _wakeErrorAfterRetries.value = error
            _status.value = WakeWordStatus.FAILED
            _engineState.value = WakeEngineState.FAILED
            stopServiceGracefully()
            return
        }

        // ERROR_NO_MATCH (7) and ERROR_SPEECH_TIMEOUT (6) must quietly restart listening after ~450ms and NOT count as failures.
        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
            _isReconnecting.value = false
            _status.value = WakeWordStatus.STARTING
            _engineState.value = WakeEngineState.STARTING
            scheduleNextCycle(450L)
            return
        }

        val isTransportOrServerFailure = when (error) {
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_AUDIO,
            SpeechRecognizer.ERROR_CLIENT -> true
            else -> true
        }

        if (isTransportOrServerFailure) {
            val failures = _consecutiveFailures.value + 1
            _consecutiveFailures.value = failures
            if (failures >= MAX_RETRIES_BEFORE_ERROR) {
                shouldKeepListening = false
                mainHandler.removeCallbacks(restartRunnable)
                _isReconnecting.value = false
                _isListeningForWake.value = false
                _wakeErrorAfterRetries.value = error
                _status.value = WakeWordStatus.FAILED
                _engineState.value = WakeEngineState.FAILED
                return
            }
            val delayToSchedule = currentBackoffDelayMs
            _currentBackoffMs.value = delayToSchedule
            currentBackoffDelayMs = (currentBackoffDelayMs * 2L).coerceAtMost(MAX_RETRY_DELAY_MS)
            _isReconnecting.value = true
            _status.value = WakeWordStatus.RECONNECTING
            _engineState.value = WakeEngineState.RECONNECTING
            scheduleNextCycle(delayToSchedule)
            return
        }

        _isReconnecting.value = false
        _status.value = WakeWordStatus.STARTING
        _engineState.value = WakeEngineState.STARTING
        scheduleNextCycle(INITIAL_RETRY_DELAY_MS)
    }

    internal fun handleRecognitionResults(matches: List<String>) {
        isRecognitionInFlight = false
        _isListeningForWake.value = false
        resetBackoffAndFailures()
        destroyRecognizerSafely()

        val matchedTranscript = matches.firstOrNull { isWakeWordMatch(it) }
        if (matchedTranscript != null) {
            handleWakeWordDetected(matchedTranscript)
        } else if (shouldKeepListening && !isStopRequested && !pausedForForegroundMic && !isHandlingWakeTrigger) {
            _status.value = WakeWordStatus.STARTING
            _engineState.value = WakeEngineState.STARTING
            scheduleNextCycle(INITIAL_RETRY_DELAY_MS)
        }
    }

    internal fun handlePartialRecognitionResults(matches: List<String>) {
        val matched = matches.firstOrNull { isWakeWordMatch(it) }
        if (matched != null && !isHandlingWakeTrigger) {
            resetBackoffAndFailures()
            destroyRecognizerSafely()
            handleWakeWordDetected(matched)
        }
    }

    private fun resetBackoffAndFailures() {
        currentBackoffDelayMs = INITIAL_RETRY_DELAY_MS
        _currentBackoffMs.value = INITIAL_RETRY_DELAY_MS
        _consecutiveFailures.value = 0
        _isReconnecting.value = false
        _wakeErrorAfterRetries.value = null
        _lastErrorCode.value = null
    }

    private fun handleWakeWordDetected(transcript: String) {
        if (isHandlingWakeTrigger) return
        isHandlingWakeTrigger = true
        _isListeningForWake.value = false
        _status.value = WakeWordStatus.DETECTED
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(wakeReplyFallbackRunnable)

        _wakeCount.value = _wakeCount.value + 1
        _lastEventMessage.value = transcript

        val followUp = extractPostWakeCommand(transcript)
        if (followUp.isNotBlank()) {
            isHandlingWakeTrigger = false
            launchVoiceScreen(autoListen = false, quickCommand = followUp)
            if (shouldKeepListening && !isStopRequested) {
                _status.value = WakeWordStatus.STARTING
                _engineState.value = WakeEngineState.STARTING
                scheduleNextCycle(3500L)
            }
            return
        }

        pausedForForegroundMic = true
        _status.value = WakeWordStatus.PAUSED_FOR_SESSION
        _engineState.value = WakeEngineState.STARTING
        val replyPhrase = LocalizedStrings.forLanguage(currentAiLanguage).wakeWordGreetingReply
        val engine = tts
        if (isTtsReady && engine != null) {
            val locale = Locale.forLanguageTag(currentAiLanguage.bcp47Tag)
            val res = engine.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.ENGLISH)
            }
            engine.speak(replyPhrase, TextToSpeech.QUEUE_FLUSH, null, "wake_reply")
            mainHandler.postDelayed(wakeReplyFallbackRunnable, 4800L)
        } else {
            isHandlingWakeTrigger = false
            launchVoiceScreen(autoListen = true, quickCommand = null)
        }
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
        if (shouldKeepListening && !isStopRequested) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun stopServiceGracefully() {
        shouldKeepListening = false
        isStopRequested = true
        pausedForForegroundMic = false
        isHandlingWakeTrigger = false
        isRecognitionInFlight = false
        _isListeningForWake.value = false
        _isRunning.value = false
        _status.value = WakeWordStatus.IDLE
        _engineState.value = WakeEngineState.STOPPED
        resetBackoffAndFailures()
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(wakeReplyFallbackRunnable)
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post { destroyRecognizerSafely() }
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
        val emergencyIntent = PendingIntent.getService(
            this,
            32,
            Intent(this, AriyaWakeWordService::class.java).apply {
                action = AriyaConstants.ACTION_EMERGENCY_STOP_ALL
            },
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
            .addAction(0, strings.emergencyStopLabel, emergencyIntent)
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
        isRecognitionInFlight = false
        _isListeningForWake.value = false
        _isRunning.value = false
        _isReconnecting.value = false
        _status.value = WakeWordStatus.IDLE
        _engineState.value = WakeEngineState.STOPPED
        mainHandler.removeCallbacksAndMessages(null)
        if (batteryReceiverRegistered) {
            runCatching { unregisterReceiver(batteryReceiver) }
            batteryReceiverRegistered = false
        }
        destroyRecognizerSafely()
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
        const val ACTION_RETRY = "com.example.ariya.ACTION_RETRY_WAKE_WORD"

        internal const val INITIAL_RETRY_DELAY_MS = 1000L
        internal const val MAX_RETRY_DELAY_MS = 6000L
        internal const val MAX_RETRIES_BEFORE_ERROR = 5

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

        @Volatile
        private var isStopRequested = false

        private val _status = MutableStateFlow(WakeWordStatus.IDLE)
        val status: StateFlow<WakeWordStatus> = _status.asStateFlow()

        private val _lastErrorCode = MutableStateFlow<Int?>(null)
        val lastErrorCode: StateFlow<Int?> = _lastErrorCode.asStateFlow()

        private val _engineState = MutableStateFlow(WakeEngineState.STOPPED)
        val engineState: StateFlow<WakeEngineState> = _engineState.asStateFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isListeningForWake = MutableStateFlow(false)
        val isListeningForWake: StateFlow<Boolean> = _isListeningForWake.asStateFlow()

        private val _isReconnecting = MutableStateFlow(false)
        val isReconnecting: StateFlow<Boolean> = _isReconnecting.asStateFlow()

        private val _consecutiveFailures = MutableStateFlow(0)
        val consecutiveFailures: StateFlow<Int> = _consecutiveFailures.asStateFlow()

        private val _wakeErrorAfterRetries = MutableStateFlow<Int?>(null)
        val wakeErrorAfterRetries: StateFlow<Int?> = _wakeErrorAfterRetries.asStateFlow()

        private val _currentBackoffMs = MutableStateFlow(INITIAL_RETRY_DELAY_MS)
        val currentBackoffMs: StateFlow<Long> = _currentBackoffMs.asStateFlow()

        private val _lastEventMessage = MutableStateFlow("")
        val lastEventMessage: StateFlow<String> = _lastEventMessage.asStateFlow()

        private val _wakeCount = MutableStateFlow(0)
        val wakeCount: StateFlow<Int> = _wakeCount.asStateFlow()

        private val _lowBatteryPaused = MutableStateFlow(false)
        val lowBatteryPaused: StateFlow<Boolean> = _lowBatteryPaused.asStateFlow()

        private val _batteryPercent = MutableStateFlow(100)
        val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

        fun readBatteryState(context: Context): Pair<Boolean, Int> {
            return runCatching {
                val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = (sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
                val statusVal = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val isCharging = statusVal == BatteryManager.BATTERY_STATUS_CHARGING ||
                    statusVal == BatteryManager.BATTERY_STATUS_FULL
                if (level < 0) return false to 100
                val pct = ((level * 100f) / scale).toInt().coerceIn(0, 100)
                val isLow = pct <= AriyaConstants.LOW_BATTERY_THRESHOLD_PERCENT && !isCharging
                isLow to pct
            }.getOrDefault(false to 100)
        }

        fun toAssistantStatus(context: Context): AssistantStatus {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                return AssistantStatus.WakeEngineNotInstalled
            }
            return when (_status.value) {
                WakeWordStatus.IDLE -> AssistantStatus.Idle
                WakeWordStatus.STARTING, WakeWordStatus.RECONNECTING -> AssistantStatus.WakeEngineStarting
                WakeWordStatus.LISTENING, WakeWordStatus.DETECTED -> AssistantStatus.WakeListening
                WakeWordStatus.PAUSED_FOR_SESSION -> AssistantStatus.Idle
                WakeWordStatus.FAILED -> {
                    val err = _wakeErrorAfterRetries.value ?: _lastErrorCode.value
                    val errType = if (err == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        ErrorType.MIC_PERMISSION_DENIED
                    } else {
                        ErrorType.WAKE_ENGINE_DISCONNECTED
                    }
                    AssistantStatus.Error(errType, recoverable = true)
                }
            }
        }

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
            isStopRequested = false
            _status.value = WakeWordStatus.STARTING
            _engineState.value = WakeEngineState.STARTING
            val intent = Intent(context, AriyaWakeWordService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            isStopRequested = true
            val intent = Intent(context, AriyaWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
            _isRunning.value = false
            _isListeningForWake.value = false
            _isReconnecting.value = false
            _status.value = WakeWordStatus.IDLE
            _engineState.value = WakeEngineState.STOPPED
            _consecutiveFailures.value = 0
            _wakeErrorAfterRetries.value = null
            _lastErrorCode.value = null
            _currentBackoffMs.value = INITIAL_RETRY_DELAY_MS
        }

        fun retryNow(context: Context) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return
            isStopRequested = false
            _consecutiveFailures.value = 0
            _wakeErrorAfterRetries.value = null
            _lastErrorCode.value = null
            _currentBackoffMs.value = INITIAL_RETRY_DELAY_MS
            _isReconnecting.value = false
            _status.value = WakeWordStatus.STARTING
            _engineState.value = WakeEngineState.STARTING
            val intent = Intent(context, AriyaWakeWordService::class.java).apply {
                action = ACTION_RETRY
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun retry(context: Context) {
            retryNow(context)
        }

        fun pauseForForegroundMic(context: Context) {
            pauseForSession(context)
        }

        fun resumeAfterForegroundMic(context: Context) {
            resumeAfterSession(context)
        }

        fun pauseForSession(context: Context) {
            if (!_isRunning.value || isStopRequested) return
            pausedForForegroundMic = true
            _status.value = WakeWordStatus.PAUSED_FOR_SESSION
            _isListeningForWake.value = false
            runCatching {
                context.startService(
                    Intent(context, AriyaWakeWordService::class.java).apply { action = ACTION_PAUSE }
                )
            }
        }

        fun resumeAfterSession(context: Context) {
            if (!_isRunning.value || isStopRequested) return
            pausedForForegroundMic = false
            _status.value = WakeWordStatus.STARTING
            runCatching {
                context.startService(
                    Intent(context, AriyaWakeWordService::class.java).apply { action = ACTION_RESUME }
                )
            }
        }
    }
}

enum class WakeEngineState {
    STOPPED,
    STARTING,
    LISTENING,
    RECONNECTING,
    FAILED
}
