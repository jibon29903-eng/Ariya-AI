package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.data.local.CustomShortcutEntity
import com.example.di.AppContainer
import com.example.domain.CommandExecutionOutcome
import com.example.domain.PendingActionConfirmation
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.ContentLengthOption
import com.example.model.ContentToneOption
import com.example.model.ContentTypeOption
import com.example.ui.navigation.AriyaRoutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WorkflowPreset(val titleBn: String, val subtitleBn: String) {
    MEDIA_CAPTION_SHARE(
        titleBn = "ভিডিও / ছবি ক্যাপশন ওয়ার্কফ্লো",
        subtitleBn = "গ্যালারি বা ফাইল বাছাই → AI ক্যাপশন ও হ্যাশট্যাগ → অ্যাপে শেয়ার"
    ),
    ARABIC_TO_WHATSAPP(
        titleBn = "আরবি বার্তা অনুবাদ → হোয়াটসঅ্যাপ",
        subtitleBn = "আরবি লেখা বাছাই → বাংলা ব্যাখ্যা ও উত্তর → হোয়াটসঅ্যাপে প্রস্তুত"
    ),
    DAILY_ROUTINE_REPORT(
        titleBn = "দৈনিক কাজের সারসংক্ষেপ শেয়ার",
        subtitleBn = "আজকের কাজের তালিকা → সুন্দর রিপোর্ট → শেয়ার শিট"
    )
}

class AutomationViewModel(private val container: AppContainer) : ViewModel() {

    val shortcuts: StateFlow<List<CustomShortcutEntity>> = container.shortcutRepository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeWorkflow = MutableStateFlow(WorkflowPreset.MEDIA_CAPTION_SHARE)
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

    private val _selectedTargetApp = MutableStateFlow("Share Sheet")
    val selectedTargetApp: StateFlow<String> = _selectedTargetApp.asStateFlow()

    private val _workflowStatus = MutableStateFlow<String?>(null)
    val workflowStatus: StateFlow<String?> = _workflowStatus.asStateFlow()

    private val _workflowError = MutableStateFlow<String?>(null)
    val workflowError: StateFlow<String?> = _workflowError.asStateFlow()

    // Shortcuts Execution State
    private val _shortcutFeedback = MutableStateFlow<String?>(null)
    val shortcutFeedback: StateFlow<String?> = _shortcutFeedback.asStateFlow()

    private val _pendingShortcutConfirm = MutableStateFlow<CustomShortcutEntity?>(null)
    val pendingShortcutConfirm: StateFlow<CustomShortcutEntity?> = _pendingShortcutConfirm.asStateFlow()

    private val _pendingActionConfirm = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingActionConfirm: StateFlow<PendingActionConfirmation?> = _pendingActionConfirm.asStateFlow()

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    fun selectWorkflow(preset: WorkflowPreset) {
        _activeWorkflow.value = preset
        _workflowError.value = null
        _workflowStatus.value = null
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

        var displayName = "নির্বাচিত ফাইল"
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
        _workflowStatus.value = "ফাইল সংযুক্ত হয়েছে: $displayName"
    }

    fun clearPickedMedia() {
        _pickedMediaUri.value = null
        _pickedMediaLabel.value = ""
        _pickedMediaMime.value = "text/plain"
    }

    fun runWorkflowStepGenerate() {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            _isGeneratingWorkflow.value = true
            _workflowError.value = null
            _generatedDraft.value = ""

            val preset = _activeWorkflow.value
            val userTopic = _workflowTopic.value.trim()
            val mediaInfo = _pickedMediaLabel.value

            val (contentType, promptText) = when (preset) {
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
                        "Explain this Arabic message in simple Bengali and then write a short polite reply ready for WhatsApp:\n$source"
                }
                WorkflowPreset.DAILY_ROUTINE_REPORT -> {
                    val tasks = container.plannerRepository.tasks.first()
                    val taskList = if (tasks.isEmpty()) {
                        userTopic.ifBlank { "আজকের নিয়মিত কাজ ও নামাজ" }
                    } else {
                        tasks.joinToString("\n") {
                            "- ${it.title} (${it.scheduledTime}) [${if (it.isCompleted) "সম্পন্ন" else "বাকি"}]"
                        }
                    }
                    ContentTypeOption.SUMMARY to "Prepare a neat Bengali daily summary message from:\n$taskList"
                }
            }

            try {
                var finalOutput = ""
                container.ariyaBrain.streamContentGeneration(
                    contentType = contentType,
                    topicOrInput = promptText,
                    targetLanguage = prefs.language,
                    tone = ContentToneOption.FRIENDLY,
                    length = ContentLengthOption.MEDIUM,
                    styleNote = "Ready to review and share cleanly",
                    modelProfile = prefs.aiModelProfile,
                    userName = prefs.userName
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> _generatedDraft.value = event.accumulatedText
                        is StreamChunkEvent.Completed -> finalOutput = event.fullText
                    }
                }
                if (finalOutput.isNotBlank()) {
                    _generatedDraft.value = finalOutput
                    _workflowStatus.value = "খসড়া তৈরি হয়েছে! প্রয়োজনে সম্পাদনা করে শেয়ার নিশ্চিত করুন।"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
                _workflowError.value = msg
                container.securityLogRepository.log("ERROR", "ওয়ার্কফ্লো ত্রুটি", msg)
            } finally {
                _isGeneratingWorkflow.value = false
            }
        }
    }

    fun executeConfirmedShare(context: Context) {
        val text = _generatedDraft.value.trim()
        val mediaUri = _pickedMediaUri.value
        val target = _selectedTargetApp.value
        if (text.isEmpty() && mediaUri == null) {
            _workflowError.value = "শেয়ার করার আগে ক্যাপশন তৈরি করুন বা ফাইল বাছুন।"
            return
        }

        val mimeType = if (mediaUri != null) _pickedMediaMime.value else "text/plain"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            if (text.isNotEmpty()) {
                putExtra(Intent.EXTRA_TEXT, text)
            }
            if (mediaUri != null) {
                putExtra(Intent.EXTRA_STREAM, mediaUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            when (target) {
                "WhatsApp" -> setPackage("com.whatsapp")
                "YouTube" -> setPackage("com.google.android.youtube")
            }
        }

        val pm = context.packageManager
        val finalIntent = if (target != "Share Sheet" && sendIntent.resolveActivity(pm) == null) {
            // Package not installed -> fall back cleanly to system chooser
            Intent(sendIntent).apply { setPackage(null) }
        } else {
            sendIntent
        }

        val launched = runCatching {
            val chooser = if (target == "Share Sheet" || finalIntent.`package` == null) {
                Intent.createChooser(finalIntent, "ARIYA Workflow Share").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                finalIntent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)

        viewModelScope.launch {
            container.securityLogRepository.log(
                category = "ACTION",
                titleBn = "ওয়ার্কফ্লো শেয়ার",
                detailBn = "ব্যবহারকারীর অনুমোদনে $target-এ খসড়া পাঠানো হয়েছে।"
            )
        }
        _workflowStatus.value = if (launched) {
            "$target-এর জন্য শেয়ার শিট খোলা হয়েছে (স্বয়ংক্রিয়ভাবে পোস্ট করা হয়নি)।"
        } else {
            "লক্ষ্য অ্যাপটি খোলা যায়নি; সিস্টেম শেয়ার শিট ব্যবহার করুন।"
        }
    }

    // --- CUSTOM SHORTCUTS CRUD & EXECUTION ---

    fun addShortcut(title: String, commandText: String, moduleId: String, requiresConfirmation: Boolean) {
        if (title.isBlank() || commandText.isBlank()) return
        viewModelScope.launch {
            container.shortcutRepository.addShortcut(title, commandText, moduleId, requiresConfirmation)
            _shortcutFeedback.value = "নতুন শর্টকাট '$title' সংরক্ষিত হয়েছে।"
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
            container.shortcutRepository.updateShortcut(shortcut, title, commandText, requiresConfirmation)
            _shortcutFeedback.value = "শর্টকাট আপডেট হয়েছে।"
        }
    }

    fun toggleShortcutEnabled(shortcut: CustomShortcutEntity, enabled: Boolean) {
        viewModelScope.launch {
            container.shortcutRepository.setEnabled(shortcut.id, enabled)
        }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch {
            container.shortcutRepository.deleteShortcut(id)
            _shortcutFeedback.value = "শর্টকাট মুছে ফেলা হয়েছে।"
        }
    }

    fun requestRunShortcut(shortcut: CustomShortcutEntity) {
        if (!shortcut.isEnabled) {
            _shortcutFeedback.value = "এই শর্টকাটটি বর্তমানে বন্ধ আছে।"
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
                titleBn = "শর্টকাট চালানো হয়েছে",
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
                    _shortcutFeedback.value = "শর্টকাট কমান্ড প্রস্তুত: ${shortcut.commandText}"
                }
            }
        }
    }

    fun confirmPendingAction(useDirectCall: Boolean = true) {
        val pending = _pendingActionConfirm.value ?: return
        _pendingActionConfirm.value = null
        val (_, msg) = container.commandCoordinator.executeConfirmedAction(pending, useDirectCall)
        _shortcutFeedback.value = msg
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
