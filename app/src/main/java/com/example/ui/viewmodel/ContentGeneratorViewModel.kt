package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.di.AppContainer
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

    private val _contentType = MutableStateFlow(ContentTypeOption.SOCIAL_CAPTION)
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

    private var activeJob: Job? = null

    fun selectContentType(type: ContentTypeOption) {
        _contentType.value = type
    }

    fun selectTargetLanguage(language: AppLanguage) {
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
    }

    fun generateContent() {
        val topic = _topicInput.value.trim()
        if (topic.isEmpty()) {
            _errorMessage.value = "অনুগ্রহ করে বিষয় বা মূল লেখা দিন।"
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            _isGenerating.value = true
            _errorMessage.value = null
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
                    userName = prefs.userName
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
                val msg = "কনটেন্ট তৈরিতে সময় বেশি লাগছে। আবার চেষ্টা করুন।"
                _errorMessage.value = msg
                container.securityLogRepository.log("ERROR", "কনটেন্ট স্টুডিও টাইমআউট", msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
                _errorMessage.value = msg
                container.securityLogRepository.log("ERROR", "কনটেন্ট স্টুডিও ত্রুটি", msg)
            } finally {
                _isGenerating.value = false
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
