package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.di.AppContainer
import com.example.domain.model.ErrorCatalog
import com.example.domain.model.ErrorType
import com.example.domain.model.GameVisualGuide
import com.example.model.AccessibleUiNodeInfo
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.ControlMode
import com.example.model.InstalledGameApp
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaScreenCaptureService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

import com.example.domain.model.GameActionLogEntry
import com.example.domain.model.GameAssistantUiState
import com.example.domain.model.GameGuidanceIntent
import com.example.domain.model.GameModeStatus
import com.example.domain.model.GamePermittedAction
import com.example.domain.model.ScreenSummary
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val GAME_VM_TAG = "GameAssistantVM"

class GameAssistantViewModel(private val container: AppContainer) : ViewModel() {
    val gameManager = container.gameAssistantManager
    val actionEngine = container.androidActionEngine
    val guidanceEngine = container.gameGuidanceEngine

    val isGameModeActive: StateFlow<Boolean> = gameManager.isGameModeActive
    val installedGames: StateFlow<List<InstalledGameApp>> = gameManager.installedGames
    val activeGame: StateFlow<InstalledGameApp?> = gameManager.activeGame
    val detectedForegroundApp: StateFlow<InstalledGameApp?> = gameManager.detectedForegroundApp

    val isSharing: StateFlow<Boolean> = AriyaScreenCaptureService.isSharing
    val isSecureScreenBlocked: StateFlow<Boolean> = AriyaScreenCaptureService.isSecureScreenBlocked

    private val _uiState = MutableStateFlow(GameAssistantUiState())
    val uiState: StateFlow<GameAssistantUiState> = _uiState.asStateFlow()

    private val _pendingLaunchPackage = MutableStateFlow<String?>(null)
    val pendingLaunchPackage: StateFlow<String?> = _pendingLaunchPackage.asStateFlow()

    private val _guidanceText = MutableStateFlow("")
    val guidanceText: StateFlow<String> = _guidanceText.asStateFlow()

    private val _visualGuide = MutableStateFlow<GameVisualGuide?>(null)
    val visualGuide: StateFlow<GameVisualGuide?> = _visualGuide.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _statusBanner = MutableStateFlow("")
    val statusBanner: StateFlow<String> = _statusBanner.asStateFlow()

    private val _visibleNodes = MutableStateFlow<List<AccessibleUiNodeInfo>>(emptyList())
    val visibleNodes: StateFlow<List<AccessibleUiNodeInfo>> = _visibleNodes.asStateFlow()

    private var activeJob: Job? = null

    init {
        refreshGames()
        viewModelScope.launch {
            gameManager.activeGame.collect { active ->
                _uiState.update { it.copy(selectedGame = active) }
            }
        }
        viewModelScope.launch {
            gameManager.detectedForegroundApp.collect { detected ->
                _uiState.update { it.copy(detectedGame = detected) }
            }
        }
        viewModelScope.launch {
            gameManager.isGameModeActive.collect { active ->
                _uiState.update { current ->
                    val newStatus = if (active) {
                        if (current.status == GameModeStatus.IDLE || current.status == GameModeStatus.STOPPED) {
                            GameModeStatus.ACTIVE
                        } else current.status
                    } else {
                        if (current.status == GameModeStatus.ACTIVE) {
                            GameModeStatus.STOPPED
                        } else current.status
                    }
                    current.copy(status = newStatus)
                }
            }
        }
        viewModelScope.launch {
            AriyaFloatingBubbleService.isRunning.collect { running ->
                _uiState.update { it.copy(isFloatingHelperEnabled = running) }
            }
        }
    }

    fun refreshGames() {
        gameManager.refreshInstalledGames()
    }

    fun selectGame(game: InstalledGameApp) {
        gameManager.selectGame(game)
        _uiState.update { it.copy(selectedGame = game) }
    }

    fun setManualGame(title: String) {
        gameManager.setManualGame(title)
    }

    fun updateStatus(newStatus: GameModeStatus) {
        _uiState.update { it.copy(status = newStatus) }
        if (newStatus == GameModeStatus.ACTIVE) {
            gameManager.startGameMode()
        } else if (newStatus == GameModeStatus.STOPPED) {
            gameManager.stopGameMode()
        }
    }

    fun toggleGameMode(enable: Boolean) {
        if (enable) {
            gameManager.startGameMode()
            _uiState.update { it.copy(status = GameModeStatus.ACTIVE) }
        } else {
            gameManager.stopGameMode()
            _uiState.update { it.copy(status = GameModeStatus.STOPPED) }
        }
    }

    fun launchSelectedGame(language: AppLanguage) {
        val (_, msg) = gameManager.launchSelectedGame(language)
        _statusBanner.value = msg
        activeGame.value?.packageName?.takeIf { it.isNotBlank() }?.let {
            _pendingLaunchPackage.value = it
        }
    }

    fun consumePendingLaunchPackage(): String? {
        val pkg = _pendingLaunchPackage.value
        _pendingLaunchPackage.value = null
        return pkg
    }

    fun onCommand(command: String, screen: ScreenSummary? = null) {
        val clean = command.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val currentScreen = screen ?: ScreenSummary(
                hasSecureFlag = AriyaScreenCaptureService.isSecureScreenBlocked.value,
                hasScreenCapture = AriyaScreenCaptureService.isSharing.value && AriyaScreenCaptureService.latestScreenshot.value != null,
                hasAccessibility = AriyaAccessibilityService.instance != null,
                packageName = activeGame.value?.packageName.orEmpty(),
                activityTitle = activeGame.value?.label
            )
            val guidance = guidanceEngine.process(clean, currentScreen)

            val newStatus = when (guidance.intent) {
                GameGuidanceIntent.START_GAME_MODE -> {
                    gameManager.startGameMode()
                    GameModeStatus.ACTIVE
                }
                GameGuidanceIntent.STOP_GAME_MODE -> {
                    gameManager.stopGameMode()
                    GameModeStatus.STOPPED
                }
                else -> _uiState.value.status
            }

            val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            val logEntry = GameActionLogEntry(
                timeFormatted = timeStr,
                message = "${guidance.intent.name}: ${guidance.permittedAction.name}"
            )

            _uiState.update { current ->
                current.copy(
                    status = newStatus,
                    spokenReply = guidance.spokenReply,
                    guide = guidance.guide ?: current.guide,
                    limitationNotice = guidance.limitationNotice.orEmpty(),
                    actionLog = (listOf(logEntry) + current.actionLog).take(50),
                    errorMessage = null
                )
            }
            _guidanceText.value = guidance.spokenReply
            guidance.guide?.let { _visualGuide.value = it }

            if (guidance.spokenReply.isNotBlank()) {
                val prefs = container.preferencesRepository.preferences.first()
                container.speechManager.speak(
                    text = guidance.spokenReply,
                    language = guidance.detectedLanguage,
                    persona = prefs.voicePersona,
                    speedMultiplier = prefs.voiceSpeedMultiplier,
                    pitchMultiplier = prefs.voicePitchMultiplier
                )
            }

            if (guidance.permittedAction == GamePermittedAction.OPEN_GAME) {
                val pkg = guidance.actionParam
                    ?: activeGame.value?.packageName
                    ?: installedGames.value.firstOrNull()?.packageName
                if (!pkg.isNullOrBlank()) {
                    _pendingLaunchPackage.value = pkg
                }
            }
        }
    }

    fun showLayoutTips(language: AppLanguage? = null) {
        val prompt = when (language) {
            AppLanguage.BENGALI -> "লেআউট টিপস"
            AppLanguage.ARABIC -> "نصائح التخطيط"
            else -> "layout tips"
        }
        onCommand(prompt)
    }

    fun toggleFloatingGameHelper(enable: Boolean, language: AppLanguage) {
        if (enable) {
            val started = AriyaFloatingBubbleService.start(container.appContext)
            if (started) {
                gameManager.startGameMode()
                _statusBanner.value = when (language) {
                    AppLanguage.BENGALI -> "ফ্লোটিং গেম হেল্পার চালু হয়েছে। যেকোনো গেমের ওপর থেকে বাবলে ট্যাপ করুন।"
                    AppLanguage.ENGLISH -> "Floating Game Helper started. Tap the floating orb over any game."
                    AppLanguage.ARABIC -> "تم تشغيل المساعد العائم للألعاب. اضغط على الفقاعة فوق أي لعبة."
                }
            }
        } else {
            AriyaFloatingBubbleService.stop(container.appContext)
            _statusBanner.value = when (language) {
                AppLanguage.BENGALI -> "ফ্লোটিং গেম হেল্পার বন্ধ করা হয়েছে।"
                AppLanguage.ENGLISH -> "Floating Game Helper stopped."
                AppLanguage.ARABIC -> "تم إيقاف المساعد العائم للألعاب."
            }
        }
    }

    fun analyzeGameScreen(focusOnMission: Boolean, speakAloud: Boolean = true) {
        val bitmap = AriyaScreenCaptureService.latestScreenshot.value
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val lang = prefs.language
            val aiLang = prefs.aiResponseLanguage
            if (AriyaScreenCaptureService.isSecureScreenBlocked.value) {
                val blocked = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, lang)
                _statusBanner.value = blocked.message
                _visualGuide.value = null
                container.privacyLogUseCase.record("SCREEN", "Game FLAG_SECURE blocked", "Screen capture protected; manual Q&A fallback ready")
                return@launch
            }
            if (!prefs.screenShareFeatureEnabled || !AriyaScreenCaptureService.isSharing.value || bitmap == null) {
                val msg = when (lang) {
                    AppLanguage.BENGALI -> "গেমের স্ক্রিন পড়তে আগে নিচে অথবা 'স্ক্রিন কন্ট্রোল' থেকে Screen Share চালু করুন (অথবা নিচে আপনার প্রশ্ন লিখে জিজ্ঞাসা করুন)।"
                    AppLanguage.ENGLISH -> "Start Screen Share first so ARIYA can read your game screen, or ask a question about the game below."
                    AppLanguage.ARABIC -> "قم بتشغيل مشاركة الشاشة أولاً ليتمكن ARIYA من قراءة شاشة اللعبة، أو اكتب سؤالك بالأسفل."
                }
                _statusBanner.value = msg
                return@launch
            }

            container.privacyLogUseCase.record(
                sensorType = "SCREEN",
                reason = if (focusOnMission) "Game Mission Vision Guide" else "Game Screen Explain",
                detail = activeGame.value?.label.orEmpty()
            )
            _isAnalyzing.value = true
            _statusBanner.value = ""
            _guidanceText.value = ""
            _visualGuide.value = null
            try {
                val prompt = gameManager.buildScreenVisionPrompt(aiLang, focusOnMission)
                var finalResult = ""
                container.ariyaBrain.explainImageStream(
                    bitmap = bitmap,
                    userQuestion = prompt,
                    language = aiLang,
                    moduleId = AriyaModuleId.GAME_ASSISTANT,
                    uiLanguage = lang
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> _guidanceText.value = event.accumulatedText
                        is StreamChunkEvent.Completed -> finalResult = event.fullText
                    }
                }
                val parsed = if (finalResult.isNotBlank()) {
                    GameVisualGuide.fromVisionResponse(finalResult, aiLang)
                } else {
                    null
                }
                _visualGuide.value = parsed
                if (finalResult.isNotBlank() && speakAloud) {
                    val spokenSummary = if (parsed != null) {
                        when (aiLang) {
                            AppLanguage.BENGALI -> "লক্ষ্য: ${parsed.goal}। পরের ধাপ: ${parsed.nextStep}। সতর্কতা: ${parsed.warning}।"
                            AppLanguage.ENGLISH -> "Goal: ${parsed.goal}. Next step: ${parsed.nextStep}. Warning: ${parsed.warning}."
                            AppLanguage.ARABIC -> "الهدف: ${parsed.goal}. الخطوة التالية: ${parsed.nextStep}. تحذير: ${parsed.warning}."
                        }
                    } else {
                        finalResult
                    }
                    container.speechManager.speak(
                        text = spokenSummary,
                        language = aiLang,
                        persona = prefs.voicePersona,
                        speedMultiplier = prefs.voiceSpeedMultiplier,
                        pitchMultiplier = prefs.voicePitchMultiplier
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(GAME_VM_TAG, "Game screen analysis failed", e)
                _statusBanner.value = container.ariyaBrain.formatUserFriendlyError(e, lang)
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    fun askGameQuestion(question: String, speakAloud: Boolean = true) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val aiLang = prefs.aiResponseLanguage
            val gameName = activeGame.value?.label?.takeIf { it.isNotBlank() }
            val fullPrompt = if (gameName != null) {
                "Game: $gameName. User question: $clean"
            } else {
                clean
            }

            _isAnalyzing.value = true
            _guidanceText.value = ""
            try {
                var finalText = ""
                container.ariyaBrain.streamChatReply(
                    userMessage = fullPrompt,
                    historyMessages = emptyList(),
                    moduleId = AriyaModuleId.GAME_ASSISTANT,
                    language = aiLang,
                    voicePersona = prefs.voicePersona,
                    memories = emptyList(),
                    userName = prefs.displayUserName(aiLang),
                    modelProfile = prefs.aiModelProfile,
                    uiLanguage = prefs.language
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> _guidanceText.value = event.accumulatedText
                        is StreamChunkEvent.Completed -> finalText = event.fullText
                    }
                }
                if (finalText.isNotBlank() && speakAloud) {
                    container.speechManager.speak(
                        text = finalText,
                        language = aiLang,
                        persona = prefs.voicePersona,
                        speedMultiplier = prefs.voiceSpeedMultiplier,
                        pitchMultiplier = prefs.voicePitchMultiplier
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(GAME_VM_TAG, "Game question failed", e)
                _statusBanner.value = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    fun inspectGameAccessibilityUi(language: AppLanguage) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            if (prefs.controlMode != ControlMode.ADVANCED) {
                _statusBanner.value = when (language) {
                    AppLanguage.BENGALI -> "দৃশ্যমান মেনু স্ক্যান করতে Settings-এ Advanced Mode চালু থাকতে হবে।"
                    AppLanguage.ENGLISH -> "Enable Advanced Mode in Settings to inspect accessible game UI nodes."
                    AppLanguage.ARABIC -> "فعّل الوضع المتقدم في الإعدادات لفحص عناصر واجهة اللعبة."
                }
                return@launch
            }
            val service = AriyaAccessibilityService.instance
            if (service == null || !prefs.accessibilityFeatureEnabled) {
                _statusBanner.value = when (language) {
                    AppLanguage.BENGALI -> "গেম সাধারণত কাস্টম গ্রাফিক্স ইঞ্জিন ব্যবহার করে; বাটন পড়তে চাইলে Accessibility চালু করুন, অথবা ভিজ্যুয়াল গাইডের জন্য Screen Share ব্যবহার করুন।"
                    AppLanguage.ENGLISH -> "Accessibility is off. Note: many games draw custom canvas UI without Accessibility nodes—use Screen Share for full visual guidance."
                    AppLanguage.ARABIC -> "إمكانية الوصول غير مفعّلة. تستخدم معظم الألعاب رسومات مخصصة؛ استخدم مشاركة الشاشة للشرح البصري الكامل."
                }
                return@launch
            }
            val nodes = service.inspectVisibleNodes()
            _visibleNodes.value = nodes
            gameManager.refreshForegroundDetection()
            if (nodes.isEmpty()) {
                _statusBanner.value = when (language) {
                    AppLanguage.BENGALI -> "এই মুহূর্তে কোনো ক্লিকযোগ্য অ্যান্ড্রয়েড UI নোড পাওয়া যায়নি (গেম স্ক্রিনে থাকলে Screen Share ব্যবহার করে ভিজ্যুয়াল গাইড নিন)।"
                    AppLanguage.ENGLISH -> "No standard clickable Android nodes exposed right now. Use Screen Share for visual game menu guidance."
                    AppLanguage.ARABIC -> "لا توجد عناصر أندرويد قياسية ظاهرة حاليًا. استخدم مشاركة الشاشة للتوجيه البصري."
                }
            }
        }
    }

    fun performSafeNodeClick(label: String) {
        val service = AriyaAccessibilityService.instance ?: return
        val (_, msg) = service.clickNodeByLabel(label)
        _statusBanner.value = msg
    }

    fun stopSpeaking() {
        container.speechManager.stopSpeaking()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameAssistantViewModel(container) as T
        }
    }
}
