package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.core.AriyaConstants
import com.example.core.AriyaResult
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.UserPreferences
import com.example.di.AppContainer
import com.example.domain.CommandExecutionOutcome
import com.example.domain.PendingActionConfirmation
import com.example.domain.SuggestedActionType
import com.example.domain.brain.CommandOrchestrator
import com.example.domain.model.AssistantStatus
import com.example.domain.model.ErrorType
import com.example.domain.model.PorcupineConfigState
import com.example.domain.usecase.VoiceConfirmationDecision
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.ControlMode
import com.example.model.VoicePersona
import com.example.service.AriyaScreenCaptureService
import com.example.service.AriyaWakeWordService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "VoiceViewModel"

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data object Thinking : VoiceUiState
    data class Streaming(val reply: String) : VoiceUiState
    data class Ready(val userText: String, val reply: String) : VoiceUiState
    data class BlockedNotice(
        val titleBn: String,
        val messageBn: String,
        val suggestedAction: SuggestedActionType
    ) : VoiceUiState
    data class Error(val message: String, val lastPrompt: String) : VoiceUiState
}

class VoiceViewModel(private val container: AppContainer) : ViewModel() {
    val speechManager = container.speechManager
    val actionEngine = container.androidActionEngine

    private val _uiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private val _autoSpeakReplies = MutableStateFlow(true)
    val autoSpeakReplies: StateFlow<Boolean> = _autoSpeakReplies.asStateFlow()

    private val _voiceCommandModeEnabled = MutableStateFlow(true)
    val voiceCommandModeEnabled: StateFlow<Boolean> = _voiceCommandModeEnabled.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingActionConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    private val _voiceHistory = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    val voiceHistory: StateFlow<List<ChatMessageEntity>> = _voiceHistory.asStateFlow()

    private val _isVoiceScreenActive = MutableStateFlow(false)
    private val _restartListeningSignal = MutableSharedFlow<AppLanguage>(extraBufferCapacity = 1)
    val restartListeningSignal: SharedFlow<AppLanguage> = _restartListeningSignal.asSharedFlow()

    private val _activeErrorType = MutableStateFlow<ErrorType?>(null)
    val activeErrorType: StateFlow<ErrorType?> = _activeErrorType.asStateFlow()

    private val _porcupineConfig = MutableStateFlow(PorcupineConfigState())
    val porcupineConfig: StateFlow<PorcupineConfigState> = _porcupineConfig.asStateFlow()

    private var activeVoiceJob: Job? = null
    private var voiceConfirmTimeoutJob: Job? = null
    private var userInterrupted = false

    init {
        speechManager.setOnSpeechCycleComplete {
            viewModelScope.launch {
                val prefs = container.preferencesRepository.preferences.first()
                if (prefs.continuousVoiceMode &&
                    prefs.micFeatureEnabled &&
                    _autoSpeakReplies.value &&
                    _isVoiceScreenActive.value &&
                    !userInterrupted &&
                    activeVoiceJob?.isActive != true
                ) {
                    delay(450)
                    if (_isVoiceScreenActive.value &&
                        !userInterrupted &&
                        !speechManager.isSpeaking.value &&
                        !speechManager.isListening.value
                    ) {
                        _restartListeningSignal.tryEmit(prefs.aiResponseLanguage)
                    }
                }
            }
        }
        viewModelScope.launch {
            container.preferencesRepository.preferences.collect { prefs ->
                _porcupineConfig.value = PorcupineConfigState(
                    hasAccessKey = container.secureVault.hasPorcupineAccessKey(),
                    ppnFilePath = prefs.porcupinePpnPath
                )
            }
        }
    }

    fun refreshPorcupineState() {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            _porcupineConfig.value = PorcupineConfigState(
                hasAccessKey = container.secureVault.hasPorcupineAccessKey(),
                ppnFilePath = prefs.porcupinePpnPath
            )
        }
    }

    fun savePorcupineAccessKey(key: String) {
        if (container.secureVault.setPorcupineAccessKey(key)) {
            refreshPorcupineState()
        }
    }

    fun setPorcupinePpnPath(path: String) {
        viewModelScope.launch {
            container.preferencesRepository.setPorcupinePpnPath(path)
            refreshPorcupineState()
        }
    }

    fun clearPorcupineConfig() {
        container.secureVault.clearPorcupineAccessKey()
        viewModelScope.launch {
            container.preferencesRepository.setPorcupinePpnPath("")
            refreshPorcupineState()
        }
    }

    fun setLowBatteryAutoPause(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setLowBatteryAutoPauseWakeWord(enabled)
        }
    }

    fun recordMicPrivacyUsage(reason: String) {
        viewModelScope.launch {
            container.privacyLogUseCase.record("MIC", reason)
        }
    }

    fun emergencyStopAll() {
        viewModelScope.launch {
            _pendingConfirmation.value = null
            voiceConfirmTimeoutJob?.cancel()
            activeVoiceJob?.cancel()
            container.emergencyStopAllUseCase()
            _uiState.value = VoiceUiState.Idle
        }
    }

    fun currentAssistantStatus(): AssistantStatus {
        val speechStatus = speechManager.assistantStatus.value
        val activeErr = _activeErrorType.value
        if (speechStatus !is AssistantStatus.Idle) return speechStatus
        if (activeErr != null) return AssistantStatus.Error(activeErr, recoverable = true)
        if (_uiState.value is VoiceUiState.Thinking || _uiState.value is VoiceUiState.Streaming) {
            return AssistantStatus.Processing
        }
        return AriyaWakeWordService.toAssistantStatus(container.appContext)
    }

    fun clearActiveErrorType() {
        _activeErrorType.value = null
        speechManager.clearError()
    }

    override fun onCleared() {
        speechManager.setOnSpeechCycleComplete(null)
        super.onCleared()
    }

    fun setVoiceScreenActive(active: Boolean) {
        _isVoiceScreenActive.value = active
        if (active) {
            AriyaWakeWordService.pauseForSession(container.appContext)
        } else {
            userInterrupted = true
            speechManager.stopListening()
            AriyaWakeWordService.resumeAfterSession(container.appContext)
        }
    }

    fun setContinuousVoiceMode(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setContinuousVoiceMode(enabled)
        }
    }

    fun setAiResponseLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferencesRepository.setAiResponseLanguage(language)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setWakeWordEnabled(enabled)
            if (enabled) {
                container.privacyLogUseCase.record("MIC", "Hello ARIYA wake word listening enabled")
                AriyaWakeWordService.start(container.appContext)
            } else {
                AriyaWakeWordService.stop(container.appContext)
            }
        }
    }

    fun markBatteryOptPromptShown() {
        viewModelScope.launch {
            container.preferencesRepository.setBatteryOptPromptShown(true)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        _autoSpeakReplies.value = enabled
        if (!enabled) speechManager.stopSpeaking()
    }

    fun setVoiceCommandMode(enabled: Boolean) {
        _voiceCommandModeEnabled.value = enabled
    }

    fun selectPersona(persona: VoicePersona) {
        viewModelScope.launch {
            container.preferencesRepository.setVoicePersona(persona)
        }
    }

    fun updateVoiceTuning(speed: Float, pitch: Float) {
        viewModelScope.launch {
            container.preferencesRepository.setVoiceTuning(speed, pitch)
        }
    }

    fun consumePendingRoute() {
        _pendingRoute.value = null
    }

    fun interruptResponse() {
        userInterrupted = true
        activeVoiceJob?.cancel()
        activeVoiceJob = null
        speechManager.interruptAll()
        if (_uiState.value is VoiceUiState.Thinking || _uiState.value is VoiceUiState.Streaming) {
            _uiState.value = VoiceUiState.Idle
        }
    }

    fun submitVoiceQuery(queryText: String) {
        val prompt = queryText.trim()
        if (prompt.isEmpty()) return

        userInterrupted = false
        _activeErrorType.value = null
        activeVoiceJob?.cancel()
        speechManager.stopSpeaking()
        AriyaWakeWordService.pauseForSession(container.appContext)

        activeVoiceJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            container.privacyLogUseCase.record("MIC", "Voice query", prompt.take(60))

            // Voice confirmation decision handler when a HIGH-risk action is waiting
            val pending = _pendingConfirmation.value
            if (pending != null) {
                when (container.voiceConfirmationUseCase.parseDecision(prompt)) {
                    VoiceConfirmationDecision.CONFIRMED -> {
                        voiceConfirmTimeoutJob?.cancel()
                        confirmPendingAction(useDirectCall = true)
                        return@launch
                    }
                    VoiceConfirmationDecision.CANCELLED -> {
                        voiceConfirmTimeoutJob?.cancel()
                        dismissPendingConfirmation()
                        val cancelMsg = when (prefs.language) {
                            AppLanguage.BENGALI -> "অনুরোধটি বাতিল করা হয়েছে।"
                            AppLanguage.ENGLISH -> "Action cancelled safely."
                            AppLanguage.ARABIC -> "تم إلغاء الإجراء بأمان."
                        }
                        _uiState.value = VoiceUiState.Ready(prompt, cancelMsg)
                        speakIfEnabled(cancelMsg, prefs)
                        return@launch
                    }
                    VoiceConfirmationDecision.UNCLEAR -> {
                        voiceConfirmTimeoutJob?.cancel()
                        dismissPendingConfirmation()
                    }
                }
            }

            if (!prefs.micFeatureEnabled) {
                _activeErrorType.value = ErrorType.MIC_PERMISSION_DENIED
                val (title, msg) = when (prefs.language) {
                    AppLanguage.BENGALI -> "ভয়েস ফিচার বন্ধ আছে" to "পারমিশন ড্যাশবোর্ডে মাইক্রোফোন ফিচারটি বন্ধ করা আছে। চালু করে আবার চেষ্টা করুন।"
                    AppLanguage.ENGLISH -> "Voice Feature Disabled" to "Microphone feature is turned off in Permission Dashboard. Enable it to continue."
                    AppLanguage.ARABIC -> "ميزة الصوت معطلة" to "ميزة الميكروفون متوقفة في لوحة الأذونات. قم بتفعيلها للمتابعة."
                }
                _uiState.value = VoiceUiState.BlockedNotice(
                    titleBn = title,
                    messageBn = msg,
                    suggestedAction = SuggestedActionType.OPEN_PERMISSION_DASHBOARD
                )
                return@launch
            }

            _uiState.value = VoiceUiState.Thinking
            try {
                // Check Room routines + Offline fallback via V6 CommandOrchestrator first
                val routineMatch = container.routineRepository.findMatchingRoutine(prompt)
                if (routineMatch != null) {
                    val resultMsg = container.manageRoutinesUseCase.runRoutine(routineMatch, prefs)
                    _uiState.value = VoiceUiState.Ready(prompt, resultMsg)
                    speakIfEnabled(resultMsg, prefs)
                    return@launch
                }

                val isOnline = CommandOrchestrator.isDeviceOnline(container.appContext)
                if (!isOnline) {
                    when (val offlineOutcome = container.executeBrainCommandUseCase(prompt, prefs)) {
                        is AriyaResult.Success -> {
                            val env = offlineOutcome.data
                            if (container.commandOrchestrator.isLocalOfflineSupportedAction(env)) {
                                val legacyIntent = container.moduleRouter.toLegacyIntent(env, prompt)
                                val routed = container.commandCoordinator.routeIntent(legacyIntent, prefs)
                                if (routed is CommandExecutionOutcome.Executed) {
                                    _uiState.value = VoiceUiState.Ready(prompt, routed.messageBn.ifBlank { env.spokenReply })
                                    speakIfEnabled(routed.messageBn.ifBlank { env.spokenReply }, prefs)
                                    routed.routeToNavigate?.let { _pendingRoute.value = it }
                                    return@launch
                                }
                            }
                            _activeErrorType.value = ErrorType.NETWORK_OFFLINE
                            val offlineMsg = com.example.domain.model.ErrorCatalog.resolve(ErrorType.NETWORK_OFFLINE, prefs.language).message
                            _uiState.value = VoiceUiState.Error(offlineMsg, prompt)
                            speakIfEnabled(offlineMsg, prefs)
                            return@launch
                        }
                        is AriyaResult.Error -> {
                            _activeErrorType.value = offlineOutcome.errorType
                            val offlineMsg = com.example.domain.model.ErrorCatalog.resolve(offlineOutcome.errorType, prefs.language).message
                            _uiState.value = VoiceUiState.Error(offlineMsg, prompt)
                            speakIfEnabled(offlineMsg, prefs)
                            return@launch
                        }
                        is AriyaResult.Loading -> Unit
                    }
                }

                if (_voiceCommandModeEnabled.value) {
                    when (val outcome = container.commandCoordinator.processCommand(prompt, prefs)) {
                        is CommandExecutionOutcome.Executed -> {
                            _uiState.value = VoiceUiState.Ready(prompt, outcome.messageBn)
                            speakIfEnabled(outcome.messageBn, prefs)
                            if (outcome.routeToNavigate != null) {
                                _pendingRoute.value = outcome.routeToNavigate
                            }
                            return@launch
                        }
                        is CommandExecutionOutcome.NeedsConfirmation -> {
                            _pendingConfirmation.value = outcome.confirmation
                            val baseNotice = confirmationVoicePrompt(outcome.confirmation, prefs.language)
                            val voiceConfirmNotice = container.voiceConfirmationUseCase.promptForAction(baseNotice, prefs.language)
                            _uiState.value = VoiceUiState.Ready(prompt, voiceConfirmNotice)
                            speakIfEnabled(voiceConfirmNotice, prefs)
                            startVoiceConfirmationAutoCancel(prefs.language)
                            return@launch
                        }
                        is CommandExecutionOutcome.BlockedByModeOrPermission -> {
                            _uiState.value = VoiceUiState.BlockedNotice(
                                titleBn = outcome.titleBn,
                                messageBn = outcome.messageBn,
                                suggestedAction = outcome.suggestedAction
                            )
                            speakIfEnabled(outcome.messageBn, prefs)
                            return@launch
                        }
                        is CommandExecutionOutcome.ScreenVisionReady -> {
                            val bitmap = AriyaScreenCaptureService.latestScreenshot.value
                            if (bitmap != null) {
                                streamVisionReply(prompt, bitmap, outcome.prompt, prefs)
                                return@launch
                            }
                        }
                        is CommandExecutionOutcome.ChatRequired -> Unit
                    }
                }

                streamConversationalReply(prompt, prefs)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice AI timed out", e)
                _activeErrorType.value = ErrorType.GEMINI_TIMEOUT
                val msg = when (prefs.language) {
                    AppLanguage.BENGALI -> "উত্তর আসতে সময় বেশি লাগছে। আবার বলুন।"
                    AppLanguage.ARABIC -> "انتهت مهلة الطلب. حاول مرة أخرى."
                    AppLanguage.ENGLISH -> "Voice request timed out. Please try again."
                }
                container.securityLogRepository.log("ERROR", "Voice AI Timeout", msg)
                _uiState.value = VoiceUiState.Error(message = msg, lastPrompt = prompt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice AI failed", e)
                val friendly = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
                container.securityLogRepository.log("ERROR", "Voice AI Error", friendly)
                _uiState.value = VoiceUiState.Error(friendly, prompt)
            }
        }
    }

    private suspend fun streamConversationalReply(prompt: String, prefs: UserPreferences) {
        val memories = if (prefs.memoryEnabled) {
            container.memoryRepository.getMemoriesOnce()
        } else {
            emptyList()
        }
        val replyLang = prefs.aiResponseLanguage
        var fullReply = ""
        var spokenUpTo = 0
        var firstChunkSpoken = false

        container.ariyaBrain.streamChatReply(
            userMessage = prompt,
            historyMessages = _voiceHistory.value,
            moduleId = AriyaModuleId.VOICE_AI,
            language = replyLang,
            voicePersona = prefs.voicePersona,
            memories = memories,
            userName = prefs.displayUserName(replyLang),
            modelProfile = prefs.aiModelProfile,
            uiLanguage = prefs.language
        ).collect { event ->
            when (event) {
                is StreamChunkEvent.Delta -> {
                    _uiState.value = VoiceUiState.Streaming(event.accumulatedText)
                    if (_autoSpeakReplies.value) {
                        val (newSpokenUpTo, flushedFirst) = enqueueCompletedSentenceIfReady(
                            accumulated = event.accumulatedText,
                            spokenUpTo = spokenUpTo,
                            alreadyStarted = firstChunkSpoken,
                            prefs = prefs
                        )
                        spokenUpTo = newSpokenUpTo
                        if (flushedFirst) firstChunkSpoken = true
                    }
                }
                is StreamChunkEvent.Completed -> {
                    fullReply = event.fullText
                }
            }
        }

        if (fullReply.isNotBlank()) {
            _voiceHistory.value = _voiceHistory.value +
                ChatMessageEntity(sessionId = 0, role = "user", text = prompt, moduleTag = "voice_ai") +
                ChatMessageEntity(sessionId = 0, role = "model", text = fullReply, moduleTag = "voice_ai")
            _uiState.value = VoiceUiState.Ready(prompt, fullReply)
            if (_autoSpeakReplies.value && spokenUpTo < fullReply.length) {
                val remaining = fullReply.substring(spokenUpTo).trim()
                if (remaining.isNotEmpty()) {
                    speechManager.speakStreamingChunk(
                        sentence = remaining,
                        language = replyLang,
                        persona = prefs.voicePersona,
                        speedMultiplier = prefs.voiceSpeedMultiplier,
                        pitchMultiplier = prefs.voicePitchMultiplier,
                        flushFirst = !firstChunkSpoken
                    )
                }
            }
        } else {
            _uiState.value = VoiceUiState.Error("Empty response from AI.", prompt)
        }
    }

    private suspend fun streamVisionReply(
        userPrompt: String,
        bitmap: android.graphics.Bitmap,
        visionPrompt: String,
        prefs: UserPreferences
    ) {
        val replyLang = prefs.aiResponseLanguage
        var fullReply = ""
        container.ariyaBrain.explainImageStream(
            bitmap = bitmap,
            userQuestion = visionPrompt,
            language = replyLang,
            moduleId = AriyaModuleId.SCREEN_INTELLIGENCE,
            uiLanguage = prefs.language
        ).collect { event ->
            when (event) {
                is StreamChunkEvent.Delta -> _uiState.value = VoiceUiState.Streaming(event.accumulatedText)
                is StreamChunkEvent.Completed -> fullReply = event.fullText
            }
        }
        if (fullReply.isNotBlank()) {
            _uiState.value = VoiceUiState.Ready(userPrompt, fullReply)
            speakIfEnabled(fullReply, prefs)
        }
    }

    private fun enqueueCompletedSentenceIfReady(
        accumulated: String,
        spokenUpTo: Int,
        alreadyStarted: Boolean,
        prefs: UserPreferences
    ): Pair<Int, Boolean> {
        if (accumulated.length - spokenUpTo < 20) return spokenUpTo to false
        val slice = accumulated.substring(spokenUpTo)
        val endIdx = slice.indexOfLast { it == '।' || it == '.' || it == '!' || it == '?' || it == '\n' }
        if (endIdx < 12) return spokenUpTo to false
        val sentence = slice.substring(0, endIdx + 1).trim()
        if (sentence.isEmpty()) return spokenUpTo to false
        speechManager.speakStreamingChunk(
            sentence = sentence,
            language = prefs.aiResponseLanguage,
            persona = prefs.voicePersona,
            speedMultiplier = prefs.voiceSpeedMultiplier,
            pitchMultiplier = prefs.voicePitchMultiplier,
            flushFirst = !alreadyStarted
        )
        return (spokenUpTo + endIdx + 1) to true
    }

    fun confirmPendingAction(useDirectCall: Boolean = true) {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val (_, msg) = container.commandCoordinator.executeConfirmedAction(pending, useDirectCall, prefs.language)
            val label = when (prefs.language) {
                AppLanguage.BENGALI -> "নিশ্চিতকৃত কমান্ড"
                AppLanguage.ENGLISH -> "Confirmed command"
                AppLanguage.ARABIC -> "أمر مؤكد"
            }
            _uiState.value = VoiceUiState.Ready(label, msg)
            speakIfEnabled(msg, prefs)
        }
    }

    fun updateCallConfirmationFromPickedContact(contactUri: Uri) {
        val picked = actionEngine.readPickedContact(contactUri) ?: return
        val current = _pendingConfirmation.value
        _pendingConfirmation.value = when (current) {
            is PendingActionConfirmation.CallConfirmation -> current.copy(
                candidate = picked,
                summaryBn = "${picked.name} (${picked.phoneNumber})"
            )
            is PendingActionConfirmation.WhatsAppConfirmation -> current.copy(
                candidate = picked
            )
            else -> current
        }
    }

    fun dismissPendingConfirmation() {
        voiceConfirmTimeoutJob?.cancel()
        _pendingConfirmation.value = null
    }

    private fun startVoiceConfirmationAutoCancel(language: AppLanguage) {
        voiceConfirmTimeoutJob?.cancel()
        voiceConfirmTimeoutJob = viewModelScope.launch {
            delay(AriyaConstants.VOICE_CONFIRM_TIMEOUT_MS)
            if (_pendingConfirmation.value != null) {
                _pendingConfirmation.value = null
                val msg = when (language) {
                    AppLanguage.BENGALI -> "নিরাপত্তার জন্য নীরবতায় নিশ্চিতকরণ বাতিল করা হয়েছে।"
                    AppLanguage.ENGLISH -> "No confirmation heard — action cancelled safely."
                    AppLanguage.ARABIC -> "لم يُسمع تأكيد — تم إلغاء الإجراء بأمان."
                }
                _uiState.value = VoiceUiState.Ready("Timeout", msg)
            }
        }
    }

    fun switchToAdvancedMode() {
        viewModelScope.launch {
            container.preferencesRepository.setControlMode(ControlMode.ADVANCED)
            val prefs = container.preferencesRepository.preferences.first()
            val (title, body) = when (prefs.language) {
                AppLanguage.BENGALI -> "মোড আপগ্রেড" to "অ্যাডভান্সড মোড চালু করা হয়েছে। এখন স্ক্রিন বিশ্লেষণ ও অনুমোদিত অ্যাকশন ব্যবহার করতে পারবেন।"
                AppLanguage.ENGLISH -> "Mode Upgraded" to "Advanced Mode is now active. You can use Screen Vision and assistive controls."
                AppLanguage.ARABIC -> "تمت ترقية الوضع" to "تم تفعيل الوضع المتقدم. يمكنك الآن استخدام رؤية الشاشة والإجراءات المساعدة."
            }
            _uiState.value = VoiceUiState.Ready(title, body)
        }
    }

    fun speakText(text: String) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            speechManager.speak(
                text = text,
                language = prefs.aiResponseLanguage,
                persona = prefs.voicePersona,
                speedMultiplier = prefs.voiceSpeedMultiplier,
                pitchMultiplier = prefs.voicePitchMultiplier
            )
        }
    }

    private fun speakIfEnabled(text: String, prefs: UserPreferences) {
        if (_autoSpeakReplies.value) {
            speechManager.speak(
                text = text,
                language = prefs.aiResponseLanguage,
                persona = prefs.voicePersona,
                speedMultiplier = prefs.voiceSpeedMultiplier,
                pitchMultiplier = prefs.voicePitchMultiplier
            )
        }
    }

    private fun confirmationVoicePrompt(confirmation: PendingActionConfirmation, language: AppLanguage): String =
        when (confirmation) {
            is PendingActionConfirmation.CallConfirmation -> confirmation.summaryBn
            is PendingActionConfirmation.WhatsAppConfirmation -> when (language) {
                AppLanguage.BENGALI -> "${confirmation.targetQuery.ifBlank { "নির্বাচিত প্রাপক" }}-এর জন্য হোয়াটসঅ্যাপ মেসেজ প্রস্তুত করেছি। পাঠানোর আগে নিশ্চিত করুন।"
                AppLanguage.ENGLISH -> "Prepared a WhatsApp message for ${confirmation.targetQuery.ifBlank { "selected contact" }}. Please confirm before opening."
                AppLanguage.ARABIC -> "تم تجهيز رسالة واتساب لـ ${confirmation.targetQuery.ifBlank { "جهة الاتصال المحددة" }}. يرجى التأكيد قبل الفتح."
            }
            is PendingActionConfirmation.AccessibilityClickConfirmation -> confirmation.explanationBn
            is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> confirmation.explanationBn
        }

    fun clearVoiceConversation() {
        interruptResponse()
        _voiceHistory.value = emptyList()
        _uiState.value = VoiceUiState.Idle
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VoiceViewModel(container) as T
        }
    }
}
