package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.data.local.CustomShortcutEntity
import com.example.di.AppContainer
import com.example.domain.AppTargetId
import com.example.domain.CommandExecutionOutcome
import com.example.domain.PendingActionConfirmation
import com.example.domain.UniversalAppAutomationEngine
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.ContentLengthOption
import com.example.model.ContentToneOption
import com.example.model.ContentTypeOption
import com.example.model.WorkflowStepState
import com.example.model.WorkflowStepStatus
import com.example.ui.navigation.AriyaRoutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WorkflowPreset(
    val titleBn: String,
    val titleEn: String,
    val titleAr: String,
    val subtitleBn: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val defaultTarget: String
) {
    FACEBOOK_POST_FLOW(
        titleBn = "Facebook পোস্ট অটোমেশন",
        titleEn = "Facebook Post Automation",
        titleAr = "أتمتة منشور فيسبوك",
        subtitleBn = "ছবি/বিষয় বাছাই → AI ফেসবুক পোস্ট ও হ্যাশট্যাগ → নিশ্চিত করে Facebook-এ খোলা",
        subtitleEn = "Pick media/topic → AI Facebook post & hashtags → Review & open Facebook",
        subtitleAr = "اختر وسائط/موضوع ← منشور فيسبوك ووسوم ← مراجعة وفتح فيسبوك",
        defaultTarget = "Facebook"
    ),
    INSTAGRAM_REEL_FLOW(
        titleBn = "Gallery Video → Instagram Reel",
        titleEn = "Gallery Video → Instagram Reel",
        titleAr = "فيديو المعرض ← ريل إنستغرام",
        subtitleBn = "গ্যালারি ভিডিও বাছাই → AI রিলস ক্যাপশন ও হুক → নিশ্চিত করে Instagram-এ খোলা",
        subtitleEn = "Pick gallery video → AI Reel hook & caption → Review & open Instagram",
        subtitleAr = "اختر فيديو المعرض ← خطاف ووصف ريلز ← مراجعة وفتح إنستغرام",
        defaultTarget = "Instagram"
    ),
    MEDIA_CAPTION_SHARE(
        titleBn = "ভিডিও / ছবি ক্যাপশন ওয়ার্কফ্লো",
        titleEn = "Media → Caption → Share",
        titleAr = "وسائط ← وصف ← مشاركة",
        subtitleBn = "গ্যালারি বা ফাইল বাছাই → AI ক্যাপশন ও হ্যাশট্যাগ → অ্যাপে শেয়ার",
        subtitleEn = "Pick photo/video → AI caption & hashtags → Share safely",
        subtitleAr = "اختر صورة/فيديو ← وصف ووسوم بالذكاء الاصطناعي ← مشاركة آمنة",
        defaultTarget = "Share Sheet"
    ),
    ARABIC_TO_WHATSAPP(
        titleBn = "আরবি বার্তা অনুবাদ → WhatsApp",
        titleEn = "Arabic Translate → WhatsApp",
        titleAr = "ترجمة عربية ← واتساب",
        subtitleBn = "আরবি লেখা বাছাই → ব্যাখ্যা ও উত্তর → WhatsApp-এ প্রস্তুত",
        subtitleEn = "Paste Arabic → Simple explanation & reply → Prepare in WhatsApp",
        subtitleAr = "ألصق النص العربي ← شرح ورد مهذب ← تجهيز في واتساب",
        defaultTarget = "WhatsApp"
    ),
    DAILY_ROUTINE_REPORT(
        titleBn = "দৈনিক কাজের সারসংক্ষেপ শেয়ার",
        titleEn = "Daily Summary → Share",
        titleAr = "ملخص يومي ← مشاركة",
        subtitleBn = "আজকের কাজের তালিকা → সুন্দর রিপোর্ট → শেয়ার শিট",
        subtitleEn = "Today's tasks → Clean report → Share Sheet",
        subtitleAr = "مهام اليوم ← تقرير مرتب ← مشاركة",
        defaultTarget = "Share Sheet"
    );

    fun title(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> titleBn
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.ARABIC -> titleAr
    }

    fun subtitle(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> subtitleBn
        AppLanguage.ENGLISH -> subtitleEn
        AppLanguage.ARABIC -> subtitleAr
    }
}

class AutomationViewModel(private val container: AppContainer) : ViewModel() {

    val shortcuts: StateFlow<List<CustomShortcutEntity>> = container.shortcutRepository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeWorkflow = MutableStateFlow(WorkflowPreset.FACEBOOK_POST_FLOW)
    val activeWorkflow: StateFlow<WorkflowPreset> = _activeWorkflow.asStateFlow()

    private val _pickedMediaUri = MutableStateFlow<Uri?>(null)
    val pickedMediaUri: StateFlow<Uri?> = _pickedMediaUri.asStateFlow()

    private val _pickedMediaLabel = MutableStateFlow("")
    val pickedMediaLabel: StateFlow<String> = _pickedMediaLabel.asStateFlow()

    private val _pickedMediaMime = MutableStateFlow("text/plain")
    val pickedMediaMime: StateFlow<String> = _pickedMediaMime.asStateFlow()

    private val _workflowTopic = MutableStateFlow("")
    val workflowTopic: StateFlow<String> = _workflowTopic.asStateFlow()

    private val _generatedDraft = MutableStateFlow("")
    val generatedDraft: StateFlow<String> = _generatedDraft.asStateFlow()

    private val _isGeneratingWorkflow = MutableStateFlow(false)
    val isGeneratingWorkflow: StateFlow<Boolean> = _isGeneratingWorkflow.asStateFlow()

    private val _selectedTargetApp = MutableStateFlow("Facebook")
    val selectedTargetApp: StateFlow<String> = _selectedTargetApp.asStateFlow()

    private val _workflowSteps = MutableStateFlow<List<WorkflowStepState>>(emptyList())
    val workflowSteps: StateFlow<List<WorkflowStepState>> = _workflowSteps.asStateFlow()

    private val _workflowStatus = MutableStateFlow<String?>(null)
    val workflowStatus: StateFlow<String?> = _workflowStatus.asStateFlow()

    private val _workflowError = MutableStateFlow<String?>(null)
    val workflowError: StateFlow<String?> = _workflowError.asStateFlow()

    private val _shortcutFeedback = MutableStateFlow<String?>(null)
    val shortcutFeedback: StateFlow<String?> = _shortcutFeedback.asStateFlow()

    private val _pendingShortcutConfirm = MutableStateFlow<CustomShortcutEntity?>(null)
    val pendingShortcutConfirm: StateFlow<CustomShortcutEntity?> = _pendingShortcutConfirm.asStateFlow()

    private val _pendingActionConfirm = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingActionConfirm: StateFlow<PendingActionConfirmation?> = _pendingActionConfirm.asStateFlow()

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    private var activeWorkflowJob: Job? = null

    private fun loc(lang: AppLanguage, bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    fun selectWorkflow(preset: WorkflowPreset) {
        _activeWorkflow.value = preset
        _selectedTargetApp.value = preset.defaultTarget
        _workflowError.value = null
        _workflowStatus.value = null
        _workflowSteps.value = emptyList()
    }

    fun updateWorkflowTopic(topic: String) {
        _workflowTopic.value = topic
    }

    fun updateGeneratedDraft(draft: String) {
        _generatedDraft.value = draft
    }

    fun selectTargetApp(app: String) {
        _selectedTargetApp.value = app
    }

    fun onMediaPicked(context: Context, uri: Uri?) {
        if (uri == null) return
        _pickedMediaUri.value = uri
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        _pickedMediaMime.value = mime

        var displayName = "Selected Media"
        var sizeLabel = ""
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx) ?: displayName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            val bytes = cursor.getLong(sizeIdx)
                            val mb = bytes / (1024.0 * 1024.0)
                            sizeLabel = if (mb >= 1.0) String.format(" (%.1f MB)", mb) else " (${bytes / 1024} KB)"
                        }
                    }
                }
        }
        _pickedMediaLabel.value = "$displayName$sizeLabel • $mime"
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            _workflowStatus.value = loc(
                lang,
                "ফাইল সংযুক্ত হয়েছে: $displayName",
                "Media attached: $displayName",
                "تم إرفاق الملف: $displayName"
            )
        }
    }

    fun clearPickedMedia() {
        _pickedMediaUri.value = null
        _pickedMediaLabel.value = ""
        _pickedMediaMime.value = "text/plain"
    }

    fun cancelWorkflow() {
        activeWorkflowJob?.cancel()
        activeWorkflowJob = null
        _isGeneratingWorkflow.value = false
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            _workflowSteps.value = _workflowSteps.value.map { step ->
                if (step.status == WorkflowStepStatus.RUNNING || step.status == WorkflowStepStatus.WAITING_FOR_USER) {
                    step.copy(status = WorkflowStepStatus.FAILED, detail = loc(lang, "বাতিল করা হয়েছে", "Cancelled", "تم الإلغاء"))
                } else {
                    step
                }
            }
            _workflowStatus.value = loc(lang, "ওয়ার্কফ্লো বাতিল করা হয়েছে।", "Workflow cancelled.", "تم إلغاء سير العمل.")
        }
    }

    fun runWorkflowStepGenerate() {
        activeWorkflowJob?.cancel()
        activeWorkflowJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val uiLang = prefs.language
            val aiLang = prefs.aiResponseLanguage

            _isGeneratingWorkflow.value = true
            _workflowError.value = null
            _generatedDraft.value = ""

            val preset = _activeWorkflow.value
            val userTopic = _workflowTopic.value.trim()
            val mediaInfo = _pickedMediaLabel.value
            val targetId = AppTargetId.fromLabel(_selectedTargetApp.value)

            _workflowSteps.value = listOf(
                WorkflowStepState(
                    1,
                    loc(uiLang, "মিডিয়া ও বিষয় যাচাই", "Validate Media & Input", "التحقق من الوسائط والمدخلات"),
                    mediaInfo.ifBlank { userTopic.ifBlank { preset.title(uiLang) } },
                    WorkflowStepStatus.COMPLETED
                ),
                WorkflowStepState(
                    2,
                    loc(uiLang, "AI ক্যাপশন ও হ্যাশট্যাগ তৈরি", "Generate AI Caption & Hashtags", "إنشاء الوصف والوسوم بالذكاء الاصطناعي"),
                    loc(uiLang, "AI লিখছে...", "Generating...", "جارٍ الإنشاء..."),
                    WorkflowStepStatus.RUNNING
                ),
                WorkflowStepState(
                    3,
                    loc(uiLang, "খসড়া পর্যালোচনা ও ${targetId.displayName} প্রস্তুতি", "Review & Prepare ${targetId.displayName}", "مراجعة وتجهيز ${targetId.displayName}"),
                    "",
                    WorkflowStepStatus.PENDING
                )
            )

            val (contentType, promptText) = when (preset) {
                WorkflowPreset.FACEBOOK_POST_FLOW -> {
                    val contextDesc = buildString {
                        if (mediaInfo.isNotBlank()) appendLine("Attached media: $mediaInfo")
                        appendLine(
                            if (userTopic.isNotBlank()) "Topic: $userTopic"
                            else "Write a warm, engaging Facebook post with clean spacing and 5-7 relevant hashtags."
                        )
                    }
                    ContentTypeOption.FACEBOOK_POST to contextDesc
                }
                WorkflowPreset.INSTAGRAM_REEL_FLOW -> {
                    val contextDesc = buildString {
                        if (mediaInfo.isNotBlank()) appendLine("Attached Reel video/media: $mediaInfo")
                        appendLine(
                            if (userTopic.isNotBlank()) "Reel topic: $userTopic"
                            else "Write a punchy 1-line Instagram Reel hook, short engaging caption, and 8 trending hashtags."
                        )
                    }
                    ContentTypeOption.REEL_CAPTION to contextDesc
                }
                WorkflowPreset.MEDIA_CAPTION_SHARE -> {
                    val contextDesc = buildString {
                        if (mediaInfo.isNotBlank()) appendLine("Selected media file: $mediaInfo")
                        appendLine(
                            if (userTopic.isNotBlank()) "Topic / Video description: $userTopic"
                            else "Create an engaging, respectful caption + hashtags suitable for sharing this video or photo."
                        )
                    }
                    ContentTypeOption.SOCIAL_CAPTION to contextDesc
                }
                WorkflowPreset.ARABIC_TO_WHATSAPP -> {
                    val source = userTopic.ifBlank { "السلام عليكم، سأصل إلى العمل بعد قليل إن شاء الله" }
                    ContentTypeOption.ARABIC_EXPLANATION to
                        "Explain this Arabic message clearly in ${aiLang.englishName} and write a short polite reply ready for WhatsApp:\n$source"
                }
                WorkflowPreset.DAILY_ROUTINE_REPORT -> {
                    val tasks = container.plannerRepository.tasks.first()
                    val taskList = if (tasks.isEmpty()) {
                        userTopic.ifBlank { "Daily tasks & prayer schedule" }
                    } else {
                        tasks.joinToString("\n") {
                            "- ${it.title} (${it.scheduledTime}) [${if (it.isCompleted) "Done" else "Pending"}]"
                        }
                    }
                    ContentTypeOption.SUMMARY to "Prepare a clean daily summary report in ${aiLang.englishName} from:\n$taskList"
                }
            }

            try {
                var finalOutput = ""
                container.ariyaBrain.streamContentGeneration(
                    contentType = contentType,
                    topicOrInput = promptText,
                    targetLanguage = aiLang,
                    tone = ContentToneOption.FRIENDLY,
                    length = ContentLengthOption.MEDIUM,
                    styleNote = "Ready to review, copy, and share cleanly",
                    modelProfile = prefs.aiModelProfile,
                    userName = prefs.displayUserName(aiLang)
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> _generatedDraft.value = event.accumulatedText
                        is StreamChunkEvent.Completed -> finalOutput = event.fullText
                    }
                }
                if (finalOutput.isNotBlank()) {
                    _generatedDraft.value = finalOutput
                    val plan = UniversalAppAutomationEngine.createPlan(
                        context = container.appContext,
                        target = targetId,
                        captionText = finalOutput,
                        mediaUri = _pickedMediaUri.value,
                        mimeType = _pickedMediaMime.value,
                        language = uiLang
                    )
                    _workflowSteps.value = plan.steps
                    _workflowStatus.value = loc(
                        uiLang,
                        "খসড়া তৈরি হয়েছে! প্রয়োজনে সম্পাদনা করে ${targetId.displayName}-এ পাঠান।",
                        "Draft ready! Edit if needed, then confirm handoff to ${targetId.displayName}.",
                        "المسودة جاهزة! يمكنك تعديلها ثم الإرسال إلى ${targetId.displayName}."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = container.ariyaBrain.formatUserFriendlyError(e, uiLang)
                _workflowError.value = msg
                _workflowSteps.value = _workflowSteps.value.map {
                    if (it.status == WorkflowStepStatus.RUNNING) it.copy(status = WorkflowStepStatus.FAILED, detail = msg) else it
                }
                container.securityLogRepository.log("ERROR", "Workflow Error", msg)
            } finally {
                _isGeneratingWorkflow.value = false
            }
        }
    }

    fun executeConfirmedShare(context: Context) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val uiLang = prefs.language
            val text = _generatedDraft.value.trim()
            val mediaUri = _pickedMediaUri.value
            val targetId = AppTargetId.fromLabel(_selectedTargetApp.value)

            if (text.isEmpty() && mediaUri == null) {
                _workflowError.value = loc(
                    uiLang,
                    "শেয়ার করার আগে ক্যাপশন তৈরি করুন বা ফাইল বাছুন।",
                    "Generate a caption or pick media before sharing.",
                    "أنشئ نصًا أو اختر ملفًا قبل المشاركة."
                )
                return@launch
            }

            val (launched, message) = UniversalAppAutomationEngine.handoffWithClipboardCopy(
                context = context,
                target = targetId,
                captionText = text,
                mediaUri = mediaUri,
                mimeType = _pickedMediaMime.value,
                language = uiLang
            )

            _workflowSteps.value = _workflowSteps.value.mapIndexed { index, step ->
                if (launched) {
                    step.copy(status = WorkflowStepStatus.COMPLETED)
                } else if (index == _workflowSteps.value.lastIndex) {
                    step.copy(status = WorkflowStepStatus.FAILED, detail = message)
                } else {
                    step
                }
            }

            container.securityLogRepository.log(
                category = "ACTION",
                titleBn = "Workflow Handoff",
                detailBn = "Prepared draft handed off to ${targetId.displayName} with user confirmation."
            )
            _workflowStatus.value = message
        }
    }

    // --- CUSTOM SHORTCUTS CRUD & EXECUTION ---

    fun addShortcut(title: String, commandText: String, moduleId: String, requiresConfirmation: Boolean) {
        if (title.isBlank() || commandText.isBlank()) return
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            container.shortcutRepository.addShortcut(title, commandText, moduleId, requiresConfirmation)
            _shortcutFeedback.value = loc(
                lang,
                "নতুন শর্টকাট '$title' সংরক্ষিত হয়েছে।",
                "Saved shortcut '$title'.",
                "تم حفظ الاختصار '$title'."
            )
        }
    }

    fun updateShortcut(
        shortcut: CustomShortcutEntity,
        title: String,
        commandText: String,
        requiresConfirmation: Boolean
    ) {
        if (title.isBlank() || commandText.isBlank()) return
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            container.shortcutRepository.updateShortcut(shortcut, title, commandText, requiresConfirmation)
            _shortcutFeedback.value = loc(lang, "শর্টকাট আপডেট হয়েছে।", "Shortcut updated.", "تم تحديث الاختصار.")
        }
    }

    fun toggleShortcutEnabled(shortcut: CustomShortcutEntity, enabled: Boolean) {
        viewModelScope.launch {
            container.shortcutRepository.setEnabled(shortcut.id, enabled)
        }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            container.shortcutRepository.deleteShortcut(id)
            _shortcutFeedback.value = loc(lang, "শর্টকাট মুছে ফেলা হয়েছে।", "Shortcut deleted.", "تم حذف الاختصار.")
        }
    }

    fun requestRunShortcut(shortcut: CustomShortcutEntity) {
        if (!shortcut.isEnabled) {
            viewModelScope.launch {
                val lang = container.preferencesRepository.preferences.first().language
                _shortcutFeedback.value = loc(
                    lang,
                    "এই শর্টকাটটি বর্তমানে বন্ধ আছে।",
                    "This shortcut is currently disabled.",
                    "هذا الاختصار معطل حاليًا."
                )
            }
            return
        }
        if (shortcut.requiresConfirmation) {
            _pendingShortcutConfirm.value = shortcut
        } else {
            runShortcutConfirmed(shortcut)
        }
    }

    fun dismissShortcutConfirmation() {
        _pendingShortcutConfirm.value = null
    }

    fun confirmAndRunPendingShortcut() {
        val target = _pendingShortcutConfirm.value ?: return
        _pendingShortcutConfirm.value = null
        runShortcutConfirmed(target)
    }

    private fun runShortcutConfirmed(shortcut: CustomShortcutEntity) {
        viewModelScope.launch {
            container.shortcutRepository.recordUsage(shortcut.id)
            container.securityLogRepository.log(
                category = "ACTION",
                titleBn = "Shortcut Executed",
                detailBn = "${shortcut.title} → ${shortcut.commandText}"
            )
            when (shortcut.moduleId) {
                AriyaModuleId.DAILY_PLANNER.id -> {
                    _pendingRoute.value = AriyaRoutes.PLANNER
                    return@launch
                }
                AriyaModuleId.VOICE_AI.id -> {
                    _pendingRoute.value = AriyaRoutes.VOICE
                    return@launch
                }
                AriyaModuleId.TRANSLATION_AI.id -> {
                    _pendingRoute.value = AriyaRoutes.TRANSLATOR
                    return@launch
                }
                AriyaModuleId.CONTENT_GENERATOR.id -> {
                    _pendingRoute.value = AriyaRoutes.CONTENT_GENERATOR
                    return@launch
                }
            }

            val prefs = container.preferencesRepository.preferences.first()
            when (val outcome = container.commandCoordinator.processCommand(shortcut.commandText, prefs)) {
                is CommandExecutionOutcome.Executed -> {
                    _shortcutFeedback.value = outcome.messageBn
                    if (outcome.routeToNavigate != null) {
                        _pendingRoute.value = outcome.routeToNavigate
                    }
                }
                is CommandExecutionOutcome.NeedsConfirmation -> {
                    _pendingActionConfirm.value = outcome.confirmation
                }
                is CommandExecutionOutcome.BlockedByModeOrPermission -> {
                    _shortcutFeedback.value = "${outcome.titleBn}: ${outcome.messageBn}"
                }
                is CommandExecutionOutcome.ScreenVisionReady -> {
                    _pendingRoute.value = AriyaRoutes.SCREEN_INTELLIGENCE
                }
                is CommandExecutionOutcome.ChatRequired -> {
                    _shortcutFeedback.value = loc(
                        prefs.language,
                        "শর্টকাট কমান্ড প্রস্তুত: ${shortcut.commandText}",
                        "Shortcut command ready: ${shortcut.commandText}",
                        "أمر الاختصار جاهز: ${shortcut.commandText}"
                    )
                }
            }
        }
    }

    fun confirmPendingAction(useDirectCall: Boolean = true) {
        val pending = _pendingActionConfirm.value ?: return
        _pendingActionConfirm.value = null
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val (_, msg) = container.commandCoordinator.executeConfirmedAction(pending, useDirectCall, lang)
            _shortcutFeedback.value = msg
        }
    }

    fun dismissPendingAction() {
        _pendingActionConfirm.value = null
    }

    fun consumePendingRoute() {
        _pendingRoute.value = null
    }

    fun dismissFeedback() {
        _shortcutFeedback.value = null
        _workflowStatus.value = null
        _workflowError.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AutomationViewModel(container) as T
    }
}
