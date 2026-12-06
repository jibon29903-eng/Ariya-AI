package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.di.AppContainer
import com.example.domain.PendingActionConfirmation
import com.example.domain.model.ErrorCatalog
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.ControlMode
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaScreenCaptureService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ScreenIntelligenceViewModel(private val container: AppContainer) : ViewModel() {
    val actionEngine = container.androidActionEngine
    val speechManager = container.speechManager

    val isSharing: StateFlow<Boolean> = AriyaScreenCaptureService.isSharing
    val latestScreenshot = AriyaScreenCaptureService.latestScreenshot
    val captureError = AriyaScreenCaptureService.lastError
    val captureErrorType = AriyaScreenCaptureService.lastErrorType
    val isSecureScreenBlocked: StateFlow<Boolean> = AriyaScreenCaptureService.isSecureScreenBlocked

    val isAccessibilityConnected: StateFlow<Boolean> = AriyaAccessibilityService.isServiceConnected
    val isEmergencyStopped: StateFlow<Boolean> = AriyaAccessibilityService.isEmergencyStopped
    val inspectedNodes = AriyaAccessibilityService.inspectedNodes
    val lastAccessibilityStatus = AriyaAccessibilityService.lastActionStatus

    private val _analysisOutput = MutableStateFlow("")
    val analysisOutput: StateFlow<String> = _analysisOutput.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _analysisError = MutableStateFlow<String?>(null)
    val analysisError: StateFlow<String?> = _analysisError.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingActionConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _liveGuideEnabled = MutableStateFlow(false)
    val liveGuideEnabled: StateFlow<Boolean> = _liveGuideEnabled.asStateFlow()

    private val _liveCountdownSec = MutableStateFlow(0)
    val liveCountdownSec: StateFlow<Int> = _liveCountdownSec.asStateFlow()

    private var liveGuideJob: Job? = null
    private var lastAnalyzedBitmapId: Int = 0

    private fun loc(lang: AppLanguage, bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    fun startScreenSharing(context: Context, resultCode: Int, data: Intent) {
        AriyaScreenCaptureService.startSharing(context, resultCode, data)
        viewModelScope.launch {
            container.privacyLogUseCase.record("SCREEN", "MediaProjection Screen Share started", "User approved MediaProjection capture")
            val lang = container.preferencesRepository.preferences.first().language
            _actionFeedback.value = loc(
                lang,
                "আপনার অনুমতিক্রমে স্ক্রিন ভিউ চালু হয়েছে।",
                "Screen View started with your consent.",
                "تم بدء عرض الشاشة بموافقتك."
            )
        }
    }

    fun stopScreenSharing(context: Context) {
        stopLiveGuide()
        AriyaScreenCaptureService.stopSharing(context)
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            _actionFeedback.value = loc(
                lang,
                "স্ক্রিন শেয়ারিং বন্ধ করা হয়েছে।",
                "Screen sharing stopped.",
                "تم إيقاف مشاركة الشاشة."
            )
        }
    }

    fun toggleLiveGuide(enabled: Boolean) {
        if (!enabled) {
            stopLiveGuide()
            return
        }
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val lang = prefs.language
            if (!isSharing.value) {
                _analysisError.value = loc(
                    lang,
                    "লাইভ গাইড চালু করার আগে অনুগ্রহ করে 'স্ক্রিন শেয়ার শুরু' চাপুন।",
                    "Please tap 'Start Screen Share' before enabling Live Screen Guide.",
                    "يرجى الضغط على 'بدء مشاركة الشاشة' أولاً."
                )
                return@launch
            }
            _liveGuideEnabled.value = true
            liveGuideJob?.cancel()
            liveGuideJob = viewModelScope.launch {
                while (isActive && _liveGuideEnabled.value && isSharing.value) {
                    for (sec in 7 downTo 1) {
                        if (!isActive || !_liveGuideEnabled.value || !isSharing.value) break
                        _liveCountdownSec.value = sec
                        delay(1_000)
                    }
                    if (!isActive || !_liveGuideEnabled.value || !isSharing.value) break
                    _liveCountdownSec.value = 0
                    val frame = latestScreenshot.value
                    val frameId = if (frame != null) System.identityHashCode(frame) else 0
                    if (frame != null && frameId != lastAnalyzedBitmapId && !_isAnalyzing.value) {
                        lastAnalyzedBitmapId = frameId
                        analyzeCurrentScreenInternal(
                            customQuestion = loc(
                                prefs.aiResponseLanguage,
                                "বর্তমান স্ক্রিনে নতুন কী দেখা যাচ্ছে তা ২-৩ বাক্যে সহজ বাংলায় ব্যাখ্যা করো।",
                                "Summarize what is new on this screen in 2-3 clear English sentences.",
                                "لخص ما يظهر على هذه الشاشة في جملتين أو ثلاث جمل واضحة."
                            ),
                            translateArabicOnly = false
                        )
                    }
                }
                stopLiveGuide()
            }
        }
    }

    private fun stopLiveGuide() {
        _liveGuideEnabled.value = false
        _liveCountdownSec.value = 0
        liveGuideJob?.cancel()
        liveGuideJob = null
    }

    fun enableAdvancedMode() {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            container.preferencesRepository.setControlMode(ControlMode.ADVANCED)
            _actionFeedback.value = loc(
                lang,
                "অ্যাডভান্সড মোড চালু করা হয়েছে।",
                "Advanced Mode enabled.",
                "تم تفعيل الوضع المتقدم."
            )
        }
    }

    fun analyzeCurrentScreen(customQuestion: String, translateArabicOnly: Boolean = false) {
        val frame = latestScreenshot.value
        if (frame == null) {
            viewModelScope.launch {
                val lang = container.preferencesRepository.preferences.first().language
                _analysisError.value = loc(
                    lang,
                    "প্রথমে 'স্ক্রিন শেয়ার শুরু করুন' চাপুন এবং স্ক্রিনের একটি ফ্রেম আসতে দিন।",
                    "Tap 'Start Screen Share' first and wait for a frame.",
                    "اضغط على 'بدء مشاركة الشاشة' أولاً."
                )
            }
            return
        }
        lastAnalyzedBitmapId = System.identityHashCode(frame)
        viewModelScope.launch {
            analyzeCurrentScreenInternal(customQuestion, translateArabicOnly)
        }
    }

    private suspend fun analyzeCurrentScreenInternal(customQuestion: String, translateArabicOnly: Boolean) {
        val prefs = container.preferencesRepository.preferences.first()
        val uiLang = prefs.language
        val aiLang = prefs.aiResponseLanguage
        if (AriyaScreenCaptureService.isSecureScreenBlocked.value) {
            _analysisError.value = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, uiLang).message
            container.privacyLogUseCase.record("SCREEN", "FLAG_SECURE screen blocked", "Blocked capture/automation on protected screen")
            return
        }
        val frame = latestScreenshot.value ?: return
        if (!prefs.screenShareFeatureEnabled) {
            _analysisError.value = loc(
                uiLang,
                "পারমিশন ড্যাশবোর্ডে স্ক্রিন শেয়ারিং ফিচার বন্ধ করা আছে।",
                "Screen Sharing feature is turned off in Permission Dashboard.",
                "تم إيقاف ميزة مشاركة الشاشة في لوحة الأذونات."
            )
            return
        }
        container.privacyLogUseCase.record("SCREEN", "Screen AI analysis", customQuestion.ifBlank { if (translateArabicOnly) "Translate screen Arabic" else "Explain screen" })
        _isAnalyzing.value = true
        _analysisError.value = null
        _analysisOutput.value = ""

        val effectivePrompt = when {
            customQuestion.isNotBlank() -> customQuestion.trim()
            translateArabicOnly -> loc(
                aiLang,
                "এই স্ক্রিনের ছবিতে থাকা সমস্ত আরবি লেখা শনাক্ত করো এবং প্রতিটি লেখার সহজ বাংলা অনুবাদ ও উচ্চারণ দাও।",
                "Find all Arabic text on this screen and provide clear English translations with pronunciation notes.",
                "حدد النصوص الموجودة على هذه الشاشة واشرحها أو ترجمها بوضوح."
            )
            else -> loc(
                aiLang,
                "এই স্ক্রিনে এখন কী দেখা যাচ্ছে তা সহজ ও পরিষ্কার বাংলায় ব্যাখ্যা করো। কোনো আরবি বা ইংরেজি লেখা থাকলে তার অর্থ বলো।",
                "Explain clearly in English what is currently visible on this screen, translating any Arabic or Bengali text.",
                "اشرح بوضوح ما يظهر حاليًا على هذه الشاشة باللغة العربية."
            )
        }

        try {
            var finalResult = ""
            container.ariyaBrain.explainImageStream(
                bitmap = frame,
                userQuestion = effectivePrompt,
                language = aiLang,
                moduleId = AriyaModuleId.SCREEN_INTELLIGENCE
            ).collect { event ->
                when (event) {
                    is StreamChunkEvent.Delta -> _analysisOutput.value = event.accumulatedText
                    is StreamChunkEvent.Completed -> finalResult = event.fullText
                }
            }
            if (finalResult.isNotBlank()) {
                _analysisOutput.value = finalResult
            }
        } catch (e: TimeoutCancellationException) {
            val msg = loc(
                uiLang,
                "স্ক্রিন বিশ্লেষণে সময় বেশি লাগছে। আবার চেষ্টা করুন।",
                "Screen analysis timed out. Please retry.",
                "انتهت مهلة تحليل الشاشة. حاول مرة أخرى."
            )
            _analysisError.value = msg
            container.securityLogRepository.log("ERROR", "Screen Analysis Timeout", msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = container.ariyaBrain.formatUserFriendlyError(e, uiLang)
            _analysisError.value = msg
            container.securityLogRepository.log("ERROR", "Screen Analysis Error", msg)
        } finally {
            _isAnalyzing.value = false
        }
    }

    fun speakAnalysisResult() {
        val text = _analysisOutput.value
        if (text.isBlank()) return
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

    fun inspectUiNodes() {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val service = AriyaAccessibilityService.instance
            if (service == null) {
                _actionFeedback.value = ErrorCatalog.resolve(ErrorType.ACCESSIBILITY_DISABLED, lang).message
                return@launch
            }
            if (AriyaScreenCaptureService.isSecureScreenBlocked.value) {
                _actionFeedback.value = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, lang).message
                return@launch
            }
            container.privacyLogUseCase.record("ACCESSIBILITY", "Inspect screen UI nodes", "User requested accessibility inspection")
            val nodes = service.inspectVisibleNodes()
            _actionFeedback.value = if (nodes.isEmpty()) {
                loc(lang, "দৃশ্যমান কোনো বাটন বা ইনপুট পাওয়া যায়নি।", "No accessible UI elements found.", "لم يتم العثور على عناصر واجهة مستخدم.")
            } else {
                loc(lang, "${nodes.size}টি UI উপাদান পড়া হয়েছে।", "Inspected ${nodes.size} UI elements.", "تم فحص ${nodes.size} عنصر واجهة.")
            }
        }
    }

    fun scrollScreen(scrollDown: Boolean) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            if (AriyaScreenCaptureService.isSecureScreenBlocked.value) {
                _actionFeedback.value = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, lang).message
                return@launch
            }
            val service = AriyaAccessibilityService.instance
            if (service == null) {
                _actionFeedback.value = ErrorCatalog.resolve(ErrorType.ACCESSIBILITY_DISABLED, lang).message
                return@launch
            }
            container.privacyLogUseCase.record("ACCESSIBILITY", if (scrollDown) "Scroll down" else "Scroll up")
            val (_, msg) = service.scrollScreen(scrollDown)
            _actionFeedback.value = msg
        }
    }

    fun requestClickConfirmation(label: String) {
        if (label.isBlank()) return
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            _pendingConfirmation.value = PendingActionConfirmation.AccessibilityClickConfirmation(
                targetLabel = label.trim(),
                explanationBn = loc(
                    lang,
                    "'${label.trim()}' বাটনে ক্লিক করার আগে আপনার অনুমতি নিশ্চিত করুন।",
                    "Confirm before clicking '${label.trim()}'.",
                    "يرجى التأكيد قبل النقر على '${label.trim()}'."
                )
            )
        }
    }

    fun requestTextEntryConfirmation(targetLabel: String, textToEnter: String) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            if (textToEnter.isBlank()) {
                _actionFeedback.value = loc(lang, "বসানোর জন্য টেক্সট লিখুন।", "Enter text to insert.", "أدخل النص لإدراجه.")
                return@launch
            }
            _pendingConfirmation.value = PendingActionConfirmation.AccessibilityTextEntryConfirmation(
                targetLabel = targetLabel.trim(),
                textToEnter = textToEnter,
                explanationBn = loc(
                    lang,
                    "ইনপুট ফিল্ডে '$textToEnter' লিখে দেওয়ার আগে নিশ্চিত করুন।",
                    "Confirm inserting '$textToEnter' into input field.",
                    "تأكيد إدخال '$textToEnter' في حقل الإدخال."
                )
            )
        }
    }

    fun confirmPendingNodeAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val (_, msg) = container.commandCoordinator.executeConfirmedAction(pending, useDirectCall = false, language = lang)
            _actionFeedback.value = msg
        }
    }

    fun dismissPendingConfirmation() {
        _pendingConfirmation.value = null
    }

    fun triggerEmergencyStop(context: Context) {
        stopLiveGuide()
        viewModelScope.launch {
            container.emergencyStopAllUseCase()
            val lang = container.preferencesRepository.preferences.first().language
            _actionFeedback.value = loc(
                lang,
                "ইমার্জেন্সি স্টপ: স্ক্রিন শেয়ারিং, ভয়েস, বাবল এবং সব অ্যাক্সেসিবিলিটি অ্যাকশন বন্ধ করা হয়েছে।",
                "Emergency Stop: Screen sharing, voice, bubble, and accessibility actions halted.",
                "إيقاف طارئ: تم إيقاف مشاركة الشاشة والصوت والفقاعة وإجراءات إمكانية الوصول."
            )
        }
    }

    fun resetEmergencyStop() {
        AriyaAccessibilityService.clearEmergencyStop()
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            _actionFeedback.value = loc(lang, "ইমার্জেন্সি স্টপ রিসেট করা হয়েছে।", "Emergency Stop reset.", "تمت إعادة تعيين الإيقاف الطارئ.")
        }
    }

    override fun onCleared() {
        stopLiveGuide()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScreenIntelligenceViewModel(container) as T
        }
    }
}
