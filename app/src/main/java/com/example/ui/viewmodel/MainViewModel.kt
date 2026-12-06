package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversationSessionEntity
import com.example.data.local.PluginStateEntity
import com.example.data.preferences.UserPreferences
import com.example.di.AppContainer
import com.example.domain.PrayerTimeCalculator
import com.example.model.AiModelProfile
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.AriyaModuleId
import com.example.model.ControlMode
import com.example.model.PrayerTimesSummary
import com.example.model.VoicePersona
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaScreenCaptureService
import com.example.service.AriyaWakeWordService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeDashboardSummary(
    val memoryCount: Int = 0,
    val pendingTasksCount: Int = 0,
    val prayerSummary: PrayerTimesSummary = PrayerTimeCalculator.calculateToday(PrayerTimeCalculator.cityById("dhaka")),
    val enabledModules: Map<String, Boolean> = emptyMap(),
    val recentSessions: List<ConversationSessionEntity> = emptyList()
)

class MainViewModel(private val container: AppContainer) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = container.preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    val pluginStates: StateFlow<List<PluginStateEntity>> = container.pluginRepository.pluginStates
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val dashboardSummary: StateFlow<HomeDashboardSummary> = combine(
        container.memoryRepository.memories,
        container.plannerRepository.tasks,
        preferences,
        pluginStates,
        container.chatRepository.sessions
    ) { memories, tasks, prefs, plugins, sessions ->
        val city = PrayerTimeCalculator.cityById(prefs.prayerCityId)
        val enabledMap = plugins.associate { it.pluginId to it.isEnabled }
        HomeDashboardSummary(
            memoryCount = memories.size,
            pendingTasksCount = tasks.count { !it.isCompleted },
            prayerSummary = PrayerTimeCalculator.calculateToday(city),
            enabledModules = enabledMap,
            recentSessions = sessions.take(5)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeDashboardSummary()
    )

    init {
        viewModelScope.launch {
            container.pluginRepository.ensureSeeded()
            container.shortcutRepository.ensureSeeded()
        }
    }

    fun isModuleEnabled(moduleId: AriyaModuleId): Boolean {
        val state = pluginStates.value.firstOrNull { it.pluginId == moduleId.id }
        return state?.isEnabled ?: true
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { container.preferencesRepository.setLanguage(language) }
    }

    fun setAiResponseLanguage(language: AppLanguage) {
        viewModelScope.launch { container.preferencesRepository.setAiResponseLanguage(language) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setWakeWordEnabled(enabled)
            if (enabled) {
                AriyaWakeWordService.start(container.appContext)
            } else {
                AriyaWakeWordService.stop(container.appContext)
            }
            container.securityLogRepository.log(
                category = "PERMISSION",
                titleBn = if (enabled) "Wake Word Enabled" else "Wake Word Stopped",
                detailBn = if (enabled) "Hello ARIYA foreground listener started." else "Hello ARIYA listener stopped."
            )
        }
    }

    fun setVoicePersona(persona: VoicePersona) {
        viewModelScope.launch { container.preferencesRepository.setVoicePersona(persona) }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch { container.preferencesRepository.setThemeMode(themeMode) }
    }

    fun setControlMode(mode: ControlMode) {
        viewModelScope.launch {
            container.preferencesRepository.setControlMode(mode)
            container.securityLogRepository.log(
                category = "PERMISSION",
                titleBn = "মোবাইল কন্ট্রোল মোড পরিবর্তন",
                detailBn = mode.labelBn
            )
        }
    }

    fun setAiModelProfile(profile: AiModelProfile) {
        viewModelScope.launch { container.preferencesRepository.setAiModelProfile(profile) }
    }

    fun setContinuousVoiceMode(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setContinuousVoiceMode(enabled) }
    }

    fun setFloatingBubbleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setFloatingBubbleEnabled(enabled)
            container.securityLogRepository.log(
                category = "PERMISSION",
                titleBn = if (enabled) "ফ্লোটিং বাবল চালু" else "ফ্লোটিং বাবল বন্ধ",
                detailBn = if (enabled) "ব্যবহারকারীর সম্মতিতে ফ্লোটিং অ্যাসিস্ট্যান্ট চালু হয়েছে।" else "ফ্লোটিং বাবল বন্ধ করা হয়েছে।"
            )
        }
    }

    fun verifyAppLockPin(pin: String): Boolean = container.secureVault.verifyAppLockPin(pin)

    fun hasAppLockPin(): Boolean = container.secureVault.hasAppLockPin()

    fun setVoiceTuning(speed: Float, pitch: Float) {
        viewModelScope.launch { container.preferencesRepository.setVoiceTuning(speed, pitch) }
    }

    fun setUserName(name: String) {
        viewModelScope.launch { container.preferencesRepository.setUserName(name) }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setMemoryEnabled(enabled) }
    }

    fun setSensitiveGuard(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setSensitiveDataGuardEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setNotificationsEnabled(enabled) }
    }

    fun setPrayerCity(cityId: String) {
        viewModelScope.launch { container.preferencesRepository.setPrayerCityId(cityId) }
    }

    fun setFeatureToggle(featureKey: String, enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setFeatureToggle(featureKey, enabled)
            container.securityLogRepository.log(
                category = "PERMISSION",
                titleBn = "ফিচার টগল: $featureKey",
                detailBn = if (enabled) "চালু করা হয়েছে" else "বন্ধ করা হয়েছে"
            )
        }
    }

    fun emergencyStopAll() {
        AriyaScreenCaptureService.stopSharing(container.appContext)
        AriyaFloatingBubbleService.stop(container.appContext)
        AriyaWakeWordService.stop(container.appContext)
        AriyaAccessibilityService.triggerEmergencyStop()
        container.speechManager.interruptAll()
        viewModelScope.launch {
            container.preferencesRepository.setFeatureToggle("accessibility", false)
            container.preferencesRepository.setFloatingBubbleEnabled(false)
            container.preferencesRepository.setWakeWordEnabled(false)
            container.preferencesRepository.setControlMode(ControlMode.BASIC)
            container.securityLogRepository.log(
                category = "LOCK",
                titleBn = "Emergency Stop Activated",
                detailBn = "Screen share, voice, wake word, floating bubble & accessibility stopped."
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
