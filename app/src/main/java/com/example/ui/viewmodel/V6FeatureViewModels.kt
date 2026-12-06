package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PrivacyUsageLogEntity
import com.example.data.local.RoutineEntity
import com.example.di.AppContainer
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoutinesViewModel(private val container: AppContainer) : ViewModel() {

    val routines: StateFlow<List<RoutineEntity>> = container.manageRoutinesUseCase.routines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _executionMessage = MutableStateFlow<String?>(null)
    val executionMessage: StateFlow<String?> = _executionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            container.manageRoutinesUseCase.ensureSeeded()
        }
    }

    fun addRoutine(
        title: String,
        triggerPhrase: String,
        targetLanguageCode: String,
        readTimeAndWeatherInfo: Boolean,
        appNamesCsv: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            container.manageRoutinesUseCase.addRoutine(
                title = title,
                triggerPhrase = triggerPhrase,
                targetLanguageCode = targetLanguageCode,
                readTimeAndWeatherInfo = readTimeAndWeatherInfo,
                appNamesCsv = appNamesCsv
            )
        }
    }

    fun toggleRoutine(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            container.manageRoutinesUseCase.toggleRoutine(id, enabled)
        }
    }

    fun updateRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            container.manageRoutinesUseCase.updateRoutine(routine)
        }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch {
            container.manageRoutinesUseCase.deleteRoutine(id)
        }
    }

    fun runRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val summary = container.manageRoutinesUseCase.runRoutine(routine, prefs)
            _executionMessage.value = summary
            val targetLang = AppLanguage.fromCode(routine.targetLanguageCode)
            container.speechManager.speak(
                text = summary,
                language = targetLang,
                persona = prefs.voicePersona,
                speedMultiplier = prefs.voiceSpeedMultiplier,
                pitchMultiplier = prefs.voicePitchMultiplier
            )
        }
    }

    fun dismissMessage() {
        _executionMessage.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = RoutinesViewModel(container) as T
    }
}

class PrivacyLogViewModel(private val container: AppContainer) : ViewModel() {

    val logs: StateFlow<List<PrivacyUsageLogEntity>> = container.privacyLogUseCase.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun deleteLog(id: Long) {
        viewModelScope.launch {
            container.privacyLogUseCase.deleteEntry(id)
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            container.privacyLogUseCase.clearAll()
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PrivacyLogViewModel(container) as T
    }
}
