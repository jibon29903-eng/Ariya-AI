package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.data.local.ChatMessageEntity
import com.example.di.AppContainer
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.VoicePersona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "VoiceViewModel"

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data object Thinking : VoiceUiState
    data class Streaming(val reply: String) : VoiceUiState
    data class Ready(val userText: String, val reply: String) : VoiceUiState
    data class Error(val message: String, val lastPrompt: String) : VoiceUiState
}

class VoiceViewModel(private val container: AppContainer) : ViewModel() {
    val speechManager = container.speechManager

    private val _uiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private val _autoSpeakReplies = MutableStateFlow(true)
    val autoSpeakReplies: StateFlow<Boolean> = _autoSpeakReplies.asStateFlow()

    private val _voiceHistory = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    val voiceHistory: StateFlow<List<ChatMessageEntity>> = _voiceHistory.asStateFlow()

    fun setAutoSpeak(enabled: Boolean) {
        _autoSpeakReplies.value = enabled
        if (!enabled) speechManager.stopSpeaking()
    }

    fun selectPersona(persona: VoicePersona) {
        viewModelScope.launch {
            container.preferencesRepository.setVoicePersona(persona)
        }
    }

    fun submitVoiceQuery(queryText: String) {
        val prompt = queryText.trim()
        if (prompt.isEmpty()) return

        speechManager.stopSpeaking()
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            _uiState.value = VoiceUiState.Thinking
            try {
                val memories = if (prefs.memoryEnabled) {
                    container.memoryRepository.getMemoriesOnce()
                } else {
                    emptyList()
                }
                var fullReply = ""
                container.ariyaBrain.streamChatReply(
                    userMessage = prompt,
                    historyMessages = _voiceHistory.value,
                    moduleId = AriyaModuleId.VOICE_AI,
                    language = prefs.language,
                    voicePersona = prefs.voicePersona,
                    memories = memories,
                    userName = prefs.userName
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _uiState.value = VoiceUiState.Streaming(event.accumulatedText)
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
                    if (_autoSpeakReplies.value) {
                        speechManager.speak(fullReply, prefs.language, prefs.voicePersona)
                    }
                } else {
                    _uiState.value = VoiceUiState.Error("Empty response from AI.", prompt)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice AI timed out", e)
                _uiState.value = VoiceUiState.Error(
                    message = when (prefs.language) {
                        AppLanguage.BENGALI -> "উত্তর আসতে সময় বেশি লাগছে। আবার বলুন।"
                        AppLanguage.ARABIC -> "انتهت مهلة الطلب. حاول مرة أخرى."
                        AppLanguage.ENGLISH -> "Voice request timed out. Please try again."
                    },
                    lastPrompt = prompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice AI failed", e)
                _uiState.value = VoiceUiState.Error(
                    container.ariyaBrain.formatUserFriendlyError(e, prefs.language),
                    prompt
                )
            }
        }
    }

    fun speakText(text: String) {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            speechManager.speak(text, prefs.language, prefs.voicePersona)
        }
    }

    fun clearVoiceConversation() {
        speechManager.stopSpeaking()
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
