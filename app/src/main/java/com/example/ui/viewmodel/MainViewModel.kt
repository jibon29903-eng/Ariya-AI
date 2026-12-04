package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PluginStateEntity
import com.example.data.preferences.UserPreferences
import com.example.di.AppContainer
import com.example.domain.PrayerTimeCalculator
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.AriyaModuleId
import com.example.model.ControlMode
import com.example.model.PrayerTimesSummary
import com.example.model.VoicePersona
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaScreenCaptureService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeDashboardSummary(
    val memoryCount: Int = 0,
    val pendingTasksCount: Int = 0,
    val prayerSummary: PrayerTimesSummary = PrayerTimeCalculator.calculateToday(PrayerTimeCalculator.cityById("dhaka")),
    val enabledModules: Map<String, Boolean> = emptyMap()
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
        pluginStates
    ) { memories, tasks, prefs, plugins ->
        val city = PrayerTimeCalculator.cityById(prefs.prayerCityId)
        val enabledMap = plugins.associate { it.pluginId to it.isEnabled }
        HomeDashboardSummary(
            memoryCount = memories.size,
            pendingTasksCount = tasks.count { !it.isCompleted },
            prayerSummary = PrayerTimeCalculator.calculateToday(city),
            enabledModules = enabledMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeDashboardSummary()
    )

    init {
        viewModelScope.launch {
            container.pluginRepository.ensureSeeded()
        }
    }

    fun isModuleEnabled(moduleId: AriyaModuleId): Boolean {
        val state = pluginStates.value.firstOrNull { it.pluginId == moduleId.id }
        return state?.isEnabled ?: true
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { container.preferencesRepository.setLanguage(language) }
    }

    fun setVoicePersona(persona: VoicePersona) {
        viewModelScope.launch { container.preferencesRepository.setVoicePersona(persona) }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch { container.preferencesRepository.setThemeMode(themeMode) }
    }

    fun setControlMode(mode: ControlMode) {
        viewModelScope.launch { container.preferencesRepository.setControlMode(mode) }
    }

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
        viewModelScope.launch { container.preferencesRepository.setFeatureToggle(featureKey, enabled) }
    }

    fun emergencyStopAll() {
        AriyaScreenCaptureService.stopSharing(container.appContext)
        AriyaAccessibilityService.triggerEmergencyStop()
        container.speechManager.interruptAll()
        viewModelScope.launch {
            container.preferencesRepository.setFeatureToggle("accessibility", false)
            container.preferencesRepository.setControlMode(ControlMode.BASIC)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
