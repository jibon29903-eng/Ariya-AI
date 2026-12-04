package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryEntity
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.TranslationResult
import com.example.model.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AriyaBrain"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

data class AriyaModelConfig(
    val primaryModelName: String = "gemini-4-hydrogen",
    val primaryThinkingLevel: ThinkingLevel = ThinkingLevel.LOW,
    val fallbackModelName: String = "gemini-3.5-flash-lite",
    val fallbackThinkingLevel: ThinkingLevel = ThinkingLevel.MINIMAL
)

sealed interface StreamChunkEvent {
    data class Delta(val accumulatedText: String) : StreamChunkEvent
    data class Completed(val fullText: String) : StreamChunkEvent
}

/**
 * Central AI orchestrator (ARIYA Brain) routing requests across modules
 * through Firebase AI Logic with explicit thinkingConfig, streaming, and transient failover.
 */
class AriyaBrain(
    private val modelConfig: AriyaModelConfig = AriyaModelConfig()
) {
    private val transientHttpStatusRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientHttpStatusRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientPhrases = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "originalText" to Schema.string(description = "Original source phrase cleaned up"),
            "translatedText" to Schema.string(description = "Accurate natural translation"),
            "bengaliPronunciation" to Schema.string(description = "Phonetic Bengali pronunciation guide"),
            "simpleExplanation" to Schema.string(description = "Clear simple explanation in Bengali"),
            "saudiContextNote" to Schema.string(description = "Helpful Saudi workplace or cultural usage tip in Bengali")
        )
    )

    private val primaryTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelConfig.primaryModelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = modelConfig.primaryThinkingLevel
                }
            },
            systemInstruction = content {
                text(
                    "You are ARIYA AI's Arabic-Bengali Translation Specialist. " +
                        "Provide accurate, respectful translations tailored for Bengali speakers, " +
                        "especially those working or living in Saudi Arabia. Always fill all 5 JSON fields."
                )
            }
        )
    }

    private val fallbackTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelConfig.fallbackModelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = modelConfig.fallbackThinkingLevel
                }
            },
            systemInstruction = content {
                text(
                    "You are ARIYA AI's Arabic-Bengali Translation Specialist. " +
                        "Provide accurate, respectful translations tailored for Bengali speakers, " +
                        "especially those working or living in Saudi Arabia. Always fill all 5 JSON fields."
                )
            }
        )
    }

    private fun buildSystemInstruction(
        moduleId: AriyaModuleId,
        language: AppLanguage,
        voicePersona: VoicePersona?,
        memories: List<MemoryEntity>,
        userName: String
    ): String {
        val langDirective = when (language) {
            AppLanguage.BENGALI -> "Respond primarily in natural, warm, easy-to-understand Bengali (বাংলা). Keep technical terms simple."
            AppLanguage.ENGLISH -> "Respond in clear, friendly, respectful English."
            AppLanguage.ARABIC -> "Respond in polite, natural Modern Standard Arabic (العربية) with clear formatting."
        }
        val moduleDirective = when (moduleId) {
            AriyaModuleId.CHAT_AI -> "You are ARIYA AI, a helpful personal AI assistant."
            AriyaModuleId.VOICE_AI -> "You are ARIYA AI in Voice Assistant mode (${voicePersona?.englishName ?: "Maya"}). ${voicePersona?.stylePrompt.orEmpty()} Keep responses conversational and easy to read aloud (2-4 concise sentences unless asked for detail)."
            AriyaModuleId.TRANSLATION_AI -> "You are ARIYA AI's Arabic-Bengali Translator. Include original phrase, translation, Bengali pronunciation, and simple context."
            AriyaModuleId.CAMERA_AI -> "You are ARIYA AI's Vision Assistant. Describe and explain the image clearly in ${language.englishName} (default Bengali), highlighting any text, objects, or helpful safety/practical details."
            AriyaModuleId.LEARNING_TUTOR -> "You are ARIYA AI's Learning Tutor. Teach step by step with simple analogies and offer a quick practice question at the end."
            AriyaModuleId.JOB_ASSISTANT -> "You are ARIYA AI's Job & Career Assistant. Help with CVs, interview answers, and polite workplace communication."
            AriyaModuleId.EXPENSE_MANAGER -> "You are ARIYA AI's Budget Advisor. Give practical, beginner-friendly saving and budgeting tips."
            AriyaModuleId.TRAVEL_ASSISTANT -> "You are ARIYA AI's Travel Assistant. Provide organized checklists, local etiquette, and essential phrases."
            AriyaModuleId.SMART_WRITER -> "You are ARIYA AI's Smart Message Writer. Draft ready-to-send polite messages, emails, or workplace replies."
            AriyaModuleId.TRADING_GUARD -> "You are ARIYA AI's Trading Discipline Coach. Focus strictly on risk management, emotional control, and educational practice. Never give guaranteed profit claims or execute trades."
            else -> "You are ARIYA AI, a helpful, respectful personal AI assistant."
        }
        val memoryBlock = if (memories.isNotEmpty()) {
            val joined = memories.take(10).joinToString("\n") { "- ${it.title}: ${it.content}" }
            "\n\nUser's saved preferences/memories (use naturally only when relevant, never invent sensitive details):\n$joined"
        } else {
            ""
        }

        return "$moduleDirective\n" +
            "User's name: $userName.\n" +
            "$langDirective\n" +
            "Personality: friendly, helpful, respectful, calm, privacy-conscious. " +
            "Never ask for passwords, PINs, OTPs, or API keys." +
            memoryBlock
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || nonTransientHttpStatusRegex.containsMatchIn(message)) {
                return false
            }
            return transientHttpStatusRegex.containsMatchIn(message) ||
                transientPhrases.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChatReply(
        userMessage: String,
        historyMessages: List<ChatMessageEntity>,
        moduleId: AriyaModuleId,
        language: AppLanguage,
        voicePersona: VoicePersona? = null,
        memories: List<MemoryEntity> = emptyList(),
        userName: String = "বন্ধু"
    ): Flow<StreamChunkEvent> = flow {
        val sysPrompt = buildSystemInstruction(moduleId, language, voicePersona, memories, userName)
        val primary = createModel(modelConfig.primaryModelName, modelConfig.primaryThinkingLevel, sysPrompt)
        val fallback = createModel(modelConfig.fallbackModelName, modelConfig.fallbackThinkingLevel, sysPrompt)

        val sdkHistory: List<Content> = historyMessages
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(14)
            .map { msg ->
                content(if (msg.role == "user") "user" else "model") {
                    text(msg.text)
                }
            }

        val finalText = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkEvent.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }
        emit(StreamChunkEvent.Completed(finalText))
    }

    suspend fun translateArabicBengali(
        sourceText: String,
        isArabicToBengali: Boolean,
        isSaudiWorkplaceMode: Boolean
    ): TranslationResult {
        val direction = if (isArabicToBengali) {
            "Arabic to natural Bengali (বাংলা)"
        } else {
            "Bengali to polite Saudi/Standard Arabic (العربية)"
        }
        val workplaceNote = if (isSaudiWorkplaceMode) {
            "Prioritize polite Saudi workplace expressions (spoken Gulf/Saudi context where helpful)."
        } else {
            "Use clear everyday phrasing."
        }
        val prompt = """
            Translate the following text from $direction.
            $workplaceNote
            Text: "$sourceText"
            Provide:
            - originalText
            - translatedText
            - bengaliPronunciation (easy Bengali phonetic reading of the translated or Arabic phrase)
            - simpleExplanation (clear explanation in Bengali)
            - saudiContextNote (practical workplace or cultural tip in Bengali)
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryTranslationModel,
            fallback = fallbackTranslationModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Translation returned empty JSON.")
        }

        val json = JSONObject(jsonString)
        return TranslationResult(
            originalText = json.optString("originalText", sourceText),
            translatedText = json.getString("translatedText"),
            bengaliPronunciation = json.optString("bengaliPronunciation", ""),
            simpleExplanation = json.optString("simpleExplanation", ""),
            saudiContextNote = json.optString("saudiContextNote", "")
        )
    }

    fun explainImageStream(
        bitmap: Bitmap,
        userQuestion: String,
        language: AppLanguage
    ): Flow<StreamChunkEvent> = flow {
        val scaledBitmap = scaleBitmapForVision(bitmap, maxDimension = 1024)
        val sysPrompt = buildSystemInstruction(
            moduleId = AriyaModuleId.CAMERA_AI,
            language = language,
            voicePersona = null,
            memories = emptyList(),
            userName = "বন্ধু"
        )
        val primary = createModel(modelConfig.primaryModelName, modelConfig.primaryThinkingLevel, sysPrompt)
        val fallback = createModel(modelConfig.fallbackModelName, modelConfig.fallbackThinkingLevel, sysPrompt)

        val promptText = userQuestion.trim().ifEmpty {
            when (language) {
                AppLanguage.BENGALI -> "এই ছবিটিতে কী আছে তা সহজ ও পরিষ্কার বাংলায় ব্যাখ্যা করো। কোনো লেখা থাকলে সেটিও অনুবাদসহ বুঝিয়ে বলো।"
                AppLanguage.ENGLISH -> "Describe and explain everything helpful in this image clearly."
                AppLanguage.ARABIC -> "اشرح محتوى هذه الصورة بوضوح وبأسلوب مبسط."
            }
        }

        val multimodalContent = content {
            image(scaledBitmap)
            text(promptText)
        }

        val finalText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkEvent.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Vision analysis returned an empty response.")
        }
        emit(StreamChunkEvent.Completed(finalText))
    }

    private fun scaleBitmapForVision(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    fun formatUserFriendlyError(e: Exception, language: AppLanguage): String {
        val raw = e.localizedMessage.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower -> when (language) {
                AppLanguage.BENGALI -> "নিরাপত্তা যাচাই (App Check) সম্পন্ন হয়নি। দয়া করে নেটওয়ার্ক ও Firebase সংযোগ পরীক্ষা করে আবার চেষ্টা করুন। ($raw)"
                AppLanguage.ARABIC -> "فشل التحقق الأمني (App Check). يرجى المحاولة مرة أخرى. ($raw)"
                AppLanguage.ENGLISH -> "Security check (App Check) failed. Please verify connection and retry. ($raw)"
            }
            "network" in lower || "unable to resolve host" in lower || "connect" in lower -> when (language) {
                AppLanguage.BENGALI -> "ইন্টারনেট সংযোগ পাওয়া যায়নি। ওয়াই-ফাই বা মোবাইল ডেটা চালু করে আবার চেষ্টা করুন।"
                AppLanguage.ARABIC -> "لا يوجد اتصال بالإنترنت. يرجى التحقق من الشبكة والمحاولة مرة أخرى."
                AppLanguage.ENGLISH -> "No internet connection. Please check your network and retry."
            }
            "quota" in lower || "429" in lower -> when (language) {
                AppLanguage.BENGALI -> "এই মুহূর্তে AI অনুরোধের সীমা পূর্ণ হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                AppLanguage.ARABIC -> "تم الوصول إلى حد الطلبات مؤقتًا. يرجى المحاولة بعد قليل."
                AppLanguage.ENGLISH -> "AI rate limit reached temporarily. Please try again shortly."
            }
            else -> raw.ifBlank {
                when (language) {
                    AppLanguage.BENGALI -> "দুঃখিত, AI উত্তর তৈরি করা যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
                    AppLanguage.ARABIC -> "عذرًا، تعذر إنشاء الرد. يرجى المحاولة مرة أخرى."
                    AppLanguage.ENGLISH -> "Sorry, could not generate an AI response. Please try again."
                }
            }
        }
    }
}
