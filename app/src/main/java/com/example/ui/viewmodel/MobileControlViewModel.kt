package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.di.AppContainer
import com.example.domain.CommandExecutionOutcome
import com.example.domain.PendingActionConfirmation
import com.example.domain.SuggestedActionType
import com.example.model.AppLanguage
import com.example.model.AriyaCommandIntent
import com.example.model.ContactCandidate
import com.example.model.ControlMode
import com.example.model.InstalledAppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MobileControlBlockedNotice(
    val titleBn: String,
    val messageBn: String,
    val suggestedAction: SuggestedActionType
)

class MobileControlViewModel(private val container: AppContainer) : ViewModel() {
    val actionEngine = container.androidActionEngine
    val speechManager = container.speechManager

    private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _lastIntent = MutableStateFlow<AriyaCommandIntent?>(null)
    val lastIntent: StateFlow<AriyaCommandIntent?> = _lastIntent.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingActionConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _blockedNotice = MutableStateFlow<MobileControlBlockedNotice?>(null)
    val blockedNotice: StateFlow<MobileControlBlockedNotice?> = _blockedNotice.asStateFlow()

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    private val _contactSearchResults = MutableStateFlow<List<ContactCandidate>>(emptyList())
    val contactSearchResults: StateFlow<List<ContactCandidate>> = _contactSearchResults.asStateFlow()

    private val _selectedContact = MutableStateFlow<ContactCandidate?>(null)
    val selectedContact: StateFlow<ContactCandidate?> = _selectedContact.asStateFlow()

    init {
        refreshInstalledApps()
    }

    private fun loc(lang: AppLanguage, bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                actionEngine.listInstalledLauncherApps()
            }
            _installedApps.value = apps
        }
    }

    fun setControlMode(mode: ControlMode) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            container.preferencesRepository.setControlMode(mode)
            _blockedNotice.value = null
            _statusMessage.value = loc(
                lang,
                "মোড পরিবর্তন করা হয়েছে: ${mode.label(lang)}",
                "Control Mode switched to: ${mode.label(lang)}",
                "تم التبديل إلى: ${mode.label(lang)}"
            )
        }
    }

    fun executeNaturalCommand(commandText: String) {
        val text = commandText.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            _isProcessing.value = true
            _blockedNotice.value = null
            _statusMessage.value = null
            val prefs = container.preferencesRepository.preferences.first()
            val lang = prefs.language
            try {
                when (val outcome = container.commandCoordinator.processCommand(text, prefs)) {
                    is CommandExecutionOutcome.Executed -> {
                        _lastIntent.value = outcome.intent
                        _statusMessage.value = outcome.messageBn
                        speechManager.speak(
                            outcome.messageBn,
                            prefs.aiResponseLanguage,
                            prefs.voicePersona,
                            prefs.voiceSpeedMultiplier,
                            prefs.voicePitchMultiplier
                        )
                        if (outcome.routeToNavigate != null) {
                            _pendingRoute.value = outcome.routeToNavigate
                        }
                    }
                    is CommandExecutionOutcome.NeedsConfirmation -> {
                        _lastIntent.value = outcome.intent
                        _pendingConfirmation.value = outcome.confirmation
                    }
                    is CommandExecutionOutcome.BlockedByModeOrPermission -> {
                        _lastIntent.value = outcome.intent
                        _blockedNotice.value = MobileControlBlockedNotice(
                            outcome.titleBn,
                            outcome.messageBn,
                            outcome.suggestedAction
                        )
                    }
                    is CommandExecutionOutcome.ScreenVisionReady -> {
                        _lastIntent.value = outcome.intent
                        _statusMessage.value = loc(lang, "স্ক্রিন বিশ্লেষণ খুলছি...", "Opening Screen Control...", "جارٍ فتح تحليل الشاشة...")
                        _pendingRoute.value = com.example.ui.navigation.AriyaRoutes.SCREEN_INTELLIGENCE
                    }
                    is CommandExecutionOutcome.ChatRequired -> {
                        _lastIntent.value = outcome.intent
                        _statusMessage.value = loc(
                            lang,
                            "এটি সাধারণ প্রশ্ন — চ্যাট AI বা ভয়েস AI-তে উত্তর পাবেন।",
                            "This is a conversational question — ask it in Chat AI or Voice AI.",
                            "هذا سؤال عام — يمكنك طرحه في الدردشة أو الصوت."
                        )
                    }
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun launchInstalledApp(app: InstalledAppEntry) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val ok = actionEngine.launchPackage(app.packageName)
            _statusMessage.value = if (ok) {
                loc(lang, "${app.label} চালু করা হয়েছে।", "Opened ${app.label}.", "تم فتح ${app.label}.")
            } else {
                loc(lang, "${app.label} খোলা যায়নি।", "Could not open ${app.label}.", "تعذر فتح ${app.label}.")
            }
        }
    }

    fun openShortcutApp(query: String) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val (_, msg) = actionEngine.openAppByQuery(query, lang)
            _statusMessage.value = msg
        }
    }

    fun openSystemSetting(key: String) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val (_, msg) = actionEngine.openSystemSettings(key, lang)
            _statusMessage.value = msg
        }
    }

    fun searchContacts(query: String) {
        viewModelScope.launch {
            val matches = withContext(Dispatchers.IO) {
                actionEngine.searchContactsByName(query)
            }
            _contactSearchResults.value = matches
        }
    }

    fun selectContactFromUri(uri: Uri) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val picked = withContext(Dispatchers.IO) {
                actionEngine.readPickedContact(uri)
            }
            if (picked != null) {
                _selectedContact.value = picked
                val current = _pendingConfirmation.value
                _pendingConfirmation.value = when (current) {
                    is PendingActionConfirmation.CallConfirmation -> current.copy(
                        candidate = picked,
                        summaryBn = "${picked.name} (${picked.phoneNumber})"
                    )
                    is PendingActionConfirmation.WhatsAppConfirmation -> current.copy(candidate = picked)
                    else -> current
                }
                _statusMessage.value = "${picked.name} (${picked.phoneNumber})"
            }
        }
    }

    fun selectContact(candidate: ContactCandidate) {
        _selectedContact.value = candidate
    }

    fun requestCallConfirmation(candidate: ContactCandidate?, rawTarget: String) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val cleanTarget = rawTarget.trim()
            val chosen = candidate ?: cleanTarget.takeIf { it.isNotBlank() }?.let {
                ContactCandidate(name = it, phoneNumber = it)
            }
            _pendingConfirmation.value = PendingActionConfirmation.CallConfirmation(
                candidate = chosen,
                rawTarget = cleanTarget,
                summaryBn = if (chosen != null) {
                    loc(
                        lang,
                        "${chosen.name} (${chosen.phoneNumber})-কে কল করতে চান?",
                        "Call ${chosen.name} (${chosen.phoneNumber})?",
                        "هل تريد الاتصال بـ ${chosen.name} (${chosen.phoneNumber})؟"
                    )
                } else {
                    loc(
                        lang,
                        "কল করার জন্য একজন কন্টাক্ট বা নম্বর দিন।",
                        "Select a contact or enter a phone number.",
                        "اختر جهة اتصال أو أدخل رقم هاتف."
                    )
                }
            )
        }
    }

    fun requestWhatsAppConfirmation(candidate: ContactCandidate?, recipientLabel: String, message: String) {
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            if (message.isBlank()) {
                _statusMessage.value = loc(lang, "পাঠানোর জন্য মেসেজ লিখুন।", "Enter a message first.", "أدخل نص الرسالة أولاً.")
                return@launch
            }
            _pendingConfirmation.value = PendingActionConfirmation.WhatsAppConfirmation(
                candidate = candidate,
                targetQuery = recipientLabel.trim(),
                messageBody = message.trim()
            )
        }
    }

    fun confirmPendingAction(useDirectCall: Boolean = true) {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val lang = container.preferencesRepository.preferences.first().language
            val (_, msg) = container.commandCoordinator.executeConfirmedAction(pending, useDirectCall, lang)
            _statusMessage.value = msg
        }
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun dismissBlockedNotice() {
        _blockedNotice.value = null
    }

    fun consumePendingRoute() {
        _pendingRoute.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MobileControlViewModel(container) as T
        }
    }
}
