package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.di.AppContainer
import com.example.domain.PendingActionConfirmation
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

    fun startScreenSharing(context: Context, resultCode: Int, data: Intent) {
        AriyaScreenCaptureService.startSharing(context, resultCode, data)
        _actionFeedback.value = "আপনার অনুমতিক্রমে স্ক্রিন ভিউ চালু হয়েছে।"
    }

    fun stopScreenSharing(context: Context) {
        stopLiveGuide()
        AriyaScreenCaptureService.stopSharing(context)
        _actionFeedback.value = "স্ক্রিন শেয়ারিং বন্ধ করা হয়েছে।"
    }

    fun toggleLiveGuide(enabled: Boolean) {
        if (!enabled) {
            stopLiveGuide()
            return
        }
        if (!isSharing.value) {
            _analysisError.value = "লাইভ গাইড চালু করার আগে অনুগ্রহ করে 'স্ক্রিন শেয়ার শুরু' চাপুন।"
            return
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
                        customQuestion = "বর্তমান স্ক্রিনে নতুন কী দেখা যাচ্ছে তা ২-৩ বাক্যে সহজ বাংলায় ব্যাখ্যা করো এবং কোনো আরবি থাকলে অর্থ বলো।",
                        translateArabicOnly = false
                    )
                }
            }
            stopLiveGuide()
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
            container.preferencesRepository.setControlMode(ControlMode.ADVANCED)
            _actionFeedback.value = "অ্যাডভান্সড মোড চালু করা হয়েছে।"
        }
    }

    fun analyzeCurrentScreen(customQuestion: String, translateArabicOnly: Boolean = false) {
        val frame = latestScreenshot.value
        if (frame == null) {
            _analysisError.value = "প্রথমে 'স্ক্রিন শেয়ার শুরু করুন' চাপুন এবং স্ক্রিনের একটি ফ্রেম আসতে দিন।"
            return
        }
        lastAnalyzedBitmapId = System.identityHashCode(frame)
        viewModelScope.launch {
            analyzeCurrentScreenInternal(customQuestion, translateArabicOnly)
        }
    }

    private suspend fun analyzeCurrentScreenInternal(customQuestion: String, translateArabicOnly: Boolean) {
        val frame = latestScreenshot.value ?: return
        val prefs = container.preferencesRepository.preferences.first()
        if (!prefs.screenShareFeatureEnabled) {
            _analysisError.value = "পারমিশন ড্যাশবোর্ডে স্ক্রিন শেয়ারিং ফিচার বন্ধ করা আছে।"
            return
        }
        _isAnalyzing.value = true
        _analysisError.value = null
        _analysisOutput.value = ""

        val effectivePrompt = when {
            customQuestion.isNotBlank() -> customQuestion.trim()
            translateArabicOnly -> "এই স্ক্রিনের ছবিতে থাকা সমস্ত আরবি লেখা শনাক্ত করো এবং প্রতিটি লেখার সহজ বাংলা অনুবাদ ও উচ্চারণ দাও।"
            else -> "এই স্ক্রিনে এখন কী দেখা যাচ্ছে তা সহজ ও পরিষ্কার বাংলায় ব্যাখ্যা করো। কোনো আরবি বা ইংরেজি লেখা থাকলে তার অর্থ ও প্রয়োজনীয় পরবর্তী করণীয় বলো।"
        }

        try {
            var finalResult = ""
            container.ariyaBrain.explainImageStream(
                bitmap = frame,
                userQuestion = effectivePrompt,
                language = prefs.language,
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
            val msg = "স্ক্রিন বিশ্লেষণে সময় বেশি লাগছে। আবার চেষ্টা করুন।"
            _analysisError.value = msg
            container.securityLogRepository.log("ERROR", "স্ক্রিন বিশ্লেষণ টাইমআউট", msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
            _analysisError.value = msg
            container.securityLogRepository.log("ERROR", "স্ক্রিন বিশ্লেষণ ত্রুটি", msg)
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
                language = prefs.language,
                persona = prefs.voicePersona,
                speedMultiplier = prefs.voiceSpeedMultiplier,
                pitchMultiplier = prefs.voicePitchMultiplier
            )
        }
    }

    fun inspectUiNodes() {
        val service = AriyaAccessibilityService.instance
        if (service == null) {
            _actionFeedback.value = "অ্যাক্সেসিবিলিটি সার্ভিস চালু নেই। Android Settings থেকে ARIYA AI চালু করুন।"
            return
        }
        val nodes = service.inspectVisibleNodes()
        _actionFeedback.value = if (nodes.isEmpty()) {
            "সক্রিয় উইন্ডোতে দৃশ্যমান কোনো বাটন বা ইনপুট পাওয়া যায়নি।"
        } else {
            "${nodes.size}টি অ্যাক্সেসযোগ্য UI উপাদান পড়া হয়েছে।"
        }
    }

    fun scrollScreen(scrollDown: Boolean) {
        val service = AriyaAccessibilityService.instance
        if (service == null) {
            _actionFeedback.value = "অ্যাক্সেসিবিলিটি সার্ভিস সংযুক্ত নেই।"
            return
        }
        val (_, msg) = service.scrollScreen(scrollDown)
        _actionFeedback.value = msg
    }

    fun requestClickConfirmation(label: String) {
        if (label.isBlank()) return
        _pendingConfirmation.value = PendingActionConfirmation.AccessibilityClickConfirmation(
            targetLabel = label.trim(),
            explanationBn = "'${label.trim()}' বাটনে ক্লিক করার আগে আপনার অনুমতি নিশ্চিত করুন।"
        )
    }

    fun requestTextEntryConfirmation(targetLabel: String, textToEnter: String) {
        if (textToEnter.isBlank()) {
            _actionFeedback.value = "বসানোর জন্য টেক্সট লিখুন।"
            return
        }
        _pendingConfirmation.value = PendingActionConfirmation.AccessibilityTextEntryConfirmation(
            targetLabel = targetLabel.trim(),
            textToEnter = textToEnter,
            explanationBn = "ইনপুট ফিল্ডে '$textToEnter' লিখে দেওয়ার আগে নিশ্চিত করুন।"
        )
    }

    fun confirmPendingNodeAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        val (_, msg) = container.commandCoordinator.executeConfirmedAction(pending, useDirectCall = false)
        _actionFeedback.value = msg
    }

    fun dismissPendingConfirmation() {
        _pendingConfirmation.value = null
    }

    fun triggerEmergencyStop(context: Context) {
        stopLiveGuide()
        AriyaScreenCaptureService.stopSharing(context)
        AriyaAccessibilityService.triggerEmergencyStop()
        speechManager.interruptAll()
        _actionFeedback.value = "ইমার্জেন্সি স্টপ: স্ক্রিন শেয়ারিং, ভয়েস এবং সব অ্যাক্সেসিবিলিটি অ্যাকশন বন্ধ করা হয়েছে।"
    }

    fun resetEmergencyStop() {
        AriyaAccessibilityService.clearEmergencyStop()
        _actionFeedback.value = "ইমার্জেন্সি স্টপ রিসেট করা হয়েছে।"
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
