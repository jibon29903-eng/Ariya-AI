package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationSessionEntity
import com.example.di.AppContainer
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val partialText: String) : ChatStreamState
    data class Error(val message: String, val failedPrompt: String) : ChatStreamState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val _activeModule = MutableStateFlow(AriyaModuleId.CHAT_AI)
    val activeModule: StateFlow<AriyaModuleId> = _activeModule.asStateFlow()

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    private val _streamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val streamState: StateFlow<ChatStreamState> = _streamState.asStateFlow()

    val sessions: StateFlow<List<ConversationSessionEntity>> = container.chatRepository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val messages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId == null) flowOf(emptyList())
            else container.chatRepository.observeMessages(sessionId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var activeGenerationJob: Job? = null

    init {
        viewModelScope.launch {
            val existing = container.chatRepository.sessions.first()
            if (existing.isNotEmpty() && _activeSessionId.value == null) {
                _activeSessionId.value = existing.first().id
            }
        }
    }

    fun selectModule(moduleId: AriyaModuleId) {
        _activeModule.value = moduleId
    }

    fun selectSession(sessionId: Long, moduleId: AriyaModuleId? = null) {
        activeGenerationJob?.cancel()
        _streamState.value = ChatStreamState.Idle
        _activeSessionId.value = sessionId
        if (moduleId != null) {
            _activeModule.value = moduleId
        }
    }

    fun startNewSession(moduleId: AriyaModuleId = _activeModule.value) {
        activeGenerationJob?.cancel()
        _streamState.value = ChatStreamState.Idle
        _activeModule.value = moduleId
        _activeSessionId.value = null
    }

    fun sendMessage(rawPrompt: String, overrideLanguage: AppLanguage? = null) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val uiLanguage = prefs.language
            val aiLanguage = overrideLanguage ?: prefs.aiResponseLanguage
            val module = _activeModule.value

            val sessionId = _activeSessionId.value ?: run {
                val createdId = container.chatRepository.createSession(
                    title = prompt.take(40),
                    moduleId = module.id,
                    languageCode = aiLanguage.code
                )
                _activeSessionId.value = createdId
                createdId
            }

            val previousHistory = container.chatRepository.getMessagesOnce(sessionId)
            container.chatRepository.addMessage(
                sessionId = sessionId,
                role = "user",
                text = prompt,
                moduleTag = module.id
            )
            if (previousHistory.isEmpty()) {
                container.chatRepository.updateSessionTitle(sessionId, prompt.take(40))
            }

            _streamState.value = ChatStreamState.Loading
            try {
                val memories = if (prefs.memoryEnabled) {
                    container.memoryRepository.getMemoriesOnce()
                } else {
                    emptyList()
                }
                var finalResponse = ""
                container.ariyaBrain.streamChatReply(
                    userMessage = prompt,
                    historyMessages = previousHistory,
                    moduleId = module,
                    language = aiLanguage,
                    memories = memories,
                    userName = prefs.displayUserName(aiLanguage),
                    modelProfile = prefs.aiModelProfile,
                    uiLanguage = uiLanguage
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _streamState.value = ChatStreamState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            finalResponse = event.fullText
                        }
                    }
                }
                if (finalResponse.isNotBlank()) {
                    container.chatRepository.addMessage(
                        sessionId = sessionId,
                        role = "model",
                        text = finalResponse,
                        moduleTag = module.id
                    )
                    _streamState.value = ChatStreamState.Idle
                } else {
                    _streamState.value = ChatStreamState.Error(
                        message = when (uiLanguage) {
                            AppLanguage.BENGALI -> "মডেল থেকে কোনো উত্তর পাওয়া যায়নি। আবার চেষ্টা করুন।"
                            AppLanguage.ENGLISH -> "Model returned an empty response. Please try again."
                            AppLanguage.ARABIC -> "لم يرسل النموذج ردًا. يرجى المحاولة مرة أخرى."
                        },
                        failedPrompt = prompt
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat generation timed out", e)
                _streamState.value = ChatStreamState.Error(
                    message = when (uiLanguage) {
                        AppLanguage.BENGALI -> "উত্তর আসতে সময় বেশি লাগছে। আবার চেষ্টা করুন।"
                        AppLanguage.ARABIC -> "انتهت مهلة الاتصال. يرجى المحاولة مرة أخرى."
                        AppLanguage.ENGLISH -> "Response timed out. Please try again."
                    },
                    failedPrompt = prompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                val friendly = container.ariyaBrain.formatUserFriendlyError(e, uiLanguage)
                _streamState.value = ChatStreamState.Error(
                    message = friendly,
                    failedPrompt = prompt
                )
            }
        }
    }

    fun retryLastFailed() {
        val current = _streamState.value as? ChatStreamState.Error ?: return
        sendMessage(current.failedPrompt)
    }

    fun clearActiveConversation() {
        val sessionId = _activeSessionId.value ?: return
        activeGenerationJob?.cancel()
        _streamState.value = ChatStreamState.Idle
        viewModelScope.launch {
            container.chatRepository.clearSessionMessages(sessionId)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            container.chatRepository.deleteSession(sessionId)
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(container) as T
        }
    }
}
