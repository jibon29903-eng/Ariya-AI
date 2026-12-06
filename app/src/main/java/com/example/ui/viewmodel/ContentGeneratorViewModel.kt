package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.data.repository.MemorySaveResult
import com.example.di.AppContainer
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.ContentLengthOption
import com.example.model.ContentToneOption
import com.example.model.ContentTypeOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ContentGeneratorViewModel(private val container: AppContainer) : ViewModel() {

    private val _contentType = MutableStateFlow(ContentTypeOption.FACEBOOK_POST)
    val contentType: StateFlow<ContentTypeOption> = _contentType.asStateFlow()

    private val _targetLanguage = MutableStateFlow(AppLanguage.BENGALI)
    val targetLanguage: StateFlow<AppLanguage> = _targetLanguage.asStateFlow()

    private val _tone = MutableStateFlow(ContentToneOption.FRIENDLY)
    val tone: StateFlow<ContentToneOption> = _tone.asStateFlow()

    private val _length = MutableStateFlow(ContentLengthOption.MEDIUM)
    val length: StateFlow<ContentLengthOption> = _length.asStateFlow()

    private val _styleNote = MutableStateFlow("")
    val styleNote: StateFlow<String> = _styleNote.asStateFlow()

    private val _topicInput = MutableStateFlow("")
    val topicInput: StateFlow<String> = _topicInput.asStateFlow()

    private val _generatedText = MutableStateFlow("")
    val generatedText: StateFlow<String> = _generatedText.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _saveFeedback = MutableStateFlow<String?>(null)
    val saveFeedback: StateFlow<String?> = _saveFeedback.asStateFlow()

    private var userOverrodeTargetLanguage = false
    private var activeJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            if (!userOverrodeTargetLanguage) {
                _targetLanguage.value = prefs.aiResponseLanguage
            }
        }
    }

    fun selectContentType(type: ContentTypeOption) {
        _contentType.value = type
    }

    fun selectTargetLanguage(language: AppLanguage) {
        userOverrodeTargetLanguage = true
        _targetLanguage.value = language
    }

    fun selectTone(tone: ContentToneOption) {
        _tone.value = tone
    }

    fun selectLength(length: ContentLengthOption) {
        _length.value = length
    }

    fun updateStyleNote(note: String) {
        _styleNote.value = note
    }

    fun updateTopicInput(input: String) {
        _topicInput.value = input
    }

    fun updateGeneratedText(edited: String) {
        _generatedText.value = edited
    }

    fun clearOutput() {
        activeJob?.cancel()
        _isGenerating.value = false
        _generatedText.value = ""
        _errorMessage.value = null
        _saveFeedback.value = null
    }

    fun dismissSaveFeedback() {
        _saveFeedback.value = null
    }

    fun generateContent() {
        val topic = _topicInput.value.trim()
        if (topic.isEmpty()) {
            viewModelScope.launch {
                val lang = container.preferencesRepository.preferences.first().language
                _errorMessage.value = ExtendedLocalizedStrings.forLanguage(lang).studioEmptyError
            }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            _isGenerating.value = true
            _errorMessage.value = null
            _saveFeedback.value = null
            _generatedText.value = ""

            try {
                var finalOutput = ""
                container.ariyaBrain.streamContentGeneration(
                    contentType = _contentType.value,
                    topicOrInput = topic,
                    targetLanguage = _targetLanguage.value,
                    tone = _tone.value,
                    length = _length.value,
                    styleNote = _styleNote.value.trim(),
                    modelProfile = prefs.aiModelProfile,
                    userName = prefs.displayUserName(prefs.language)
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> _generatedText.value = event.accumulatedText
                        is StreamChunkEvent.Completed -> finalOutput = event.fullText
                    }
                }
                if (finalOutput.isNotBlank()) {
                    _generatedText.value = finalOutput
                }
            } catch (e: TimeoutCancellationException) {
                val msg = when (prefs.language) {
                    AppLanguage.BENGALI -> "কনটেন্ট তৈরিতে সময় বেশি লাগছে। আবার চেষ্টা করুন।"
                    AppLanguage.ENGLISH -> "Content generation timed out. Please try again."
                    AppLanguage.ARABIC -> "استغرق إنشاء المحتوى وقتًا طويلاً. حاول مرة أخرى."
                }
                _errorMessage.value = msg
                container.securityLogRepository.log("ERROR", "Content Studio Timeout", msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
                _errorMessage.value = msg
                container.securityLogRepository.log("ERROR", "Content Studio Error", msg)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun saveDraftToMemory() {
        val content = _generatedText.value.trim()
        if (content.isBlank()) return
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val strings = LocalizedStrings.forLanguage(prefs.language)
            val title = "${_contentType.value.label(prefs.language)}: ${_topicInput.value.trim().take(30)}"
            when (val res = container.memoryRepository.addMemory(
                title = title,
                content = content,
                category = "Content Studio",
                enforceSensitiveGuard = prefs.sensitiveDataGuardEnabled
            )) {
                MemorySaveResult.Saved -> {
                    _saveFeedback.value = strings.savedToMemoryMsg
                }
                is MemorySaveResult.Blocked -> {
                    _saveFeedback.value = res.reason
                }
            }
        }
    }

    fun speakGenerated() {
        val text = _generatedText.value.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            container.speechManager.speak(
                text = text,
                language = _targetLanguage.value,
                persona = prefs.voicePersona,
                speedMultiplier = prefs.voiceSpeedMultiplier,
                pitchMultiplier = prefs.voicePitchMultiplier
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ContentGeneratorViewModel(container) as T
    }
}
