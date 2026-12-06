package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AriyaLogger
import com.example.core.AriyaResult
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryEntity
import com.example.domain.LocalizedStrings
import com.example.domain.model.BrainCommandEnvelope
import com.example.domain.model.BrainModuleTarget
import com.example.domain.model.BrainRiskLevel
import com.example.domain.model.ErrorType
import com.example.model.AiModelProfile
import com.example.model.AppLanguage
import com.example.model.AriyaCommandIntent
import com.example.model.AriyaModuleId
import com.example.model.CommandIntentType
import com.example.model.ContentLengthOption
import com.example.model.ContentToneOption
import com.example.model.ContentTypeOption
import com.example.model.GameVoiceAction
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
import java.util.Calendar
import java.util.Locale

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
 * Central AI orchestrator (ARIYA Brain V4.0) routing requests across modules,
 * intent recognition (BN/EN/AR), social workflow copy, screen vision, and chat via Firebase AI Logic.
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

    private val intentRouterSchema = Schema.obj(
        properties = mapOf(
            "intentType" to Schema.enumeration(
                values = CommandIntentType.entries.map { it.name },
                description = "Exact intent category for the user command"
            ),
            "targetName" to Schema.string(
                description = "Target app name, settings name, contact name/number, UI button label, or source phrase"
            ),
            "messageBody" to Schema.string(
                description = "Message body or text to enter if intent is PREPARE_MESSAGE, TEXT_ENTRY, or social post topic"
            ),
            "direction" to Schema.string(
                description = "Scroll direction UP or DOWN, or translation direction"
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True for sensitive actions such as MAKE_CALL, PREPARE_MESSAGE, CREATE_FACEBOOK_POST, CREATE_INSTAGRAM_REEL, SCREEN_CLICK, TEXT_ENTRY"
            ),
            "summaryBn" to Schema.string(
                description = "Short polite confirmation or explanation in the user's language"
            )
        )
    )

    private val brainEnvelopeSchema = Schema.obj(
        properties = mapOf(
            "language" to Schema.enumeration(
                values = listOf("bn", "en", "ar"),
                description = "Detected user command language code"
            ),
            "module" to Schema.enumeration(
                values = BrainModuleTarget.entries.map { it.name },
                description = "Target module name"
            ),
            "action" to Schema.string(
                description = "Action identifier such as OPEN_APP, EXPLAIN_SCREEN, START_GAME_MODE, PREPARE_POST, PUBLISH, TRANSLATE"
            ),
            "params" to Schema.obj(
                properties = mapOf(
                    "app" to Schema.string(description = "Optional app name"),
                    "text" to Schema.string(description = "Optional message or text payload"),
                    "target" to Schema.string(description = "Optional target contact, setting, or screen element")
                ),
                optionalProperties = listOf("app", "text", "target")
            ),
            "risk" to Schema.enumeration(
                values = BrainRiskLevel.entries.map { it.name },
                description = "Risk classification: LOW, MEDIUM, or HIGH"
            ),
            "requires_confirmation" to Schema.boolean(
                description = "Always true for HIGH risk actions (send, post, delete, payment, sharing personal data)"
            ),
            "spoken_reply" to Schema.string(
                description = "Polite reply in the user's configured response language"
            )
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

    private val fastIntentModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelConfig.fallbackModelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentRouterSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = modelConfig.fallbackThinkingLevel
                }
            },
            systemInstruction = content {
                text(
                    "You are ARIYA AI's Intent Router. Classify the user's Bengali, English, or Arabic command " +
                        "into one of these intents: OPEN_APP, OPEN_SETTINGS, MAKE_CALL, PREPARE_MESSAGE, " +
                        "CREATE_FACEBOOK_POST, CREATE_INSTAGRAM_REEL, MULTI_APP_WORKFLOW, " +
                        "SCREEN_ANALYSIS, SCREEN_CLICK, SCREEN_SCROLL, TEXT_ENTRY, CAMERA_ACTION, " +
                        "TRANSLATION, GAME_ASSISTANT, GENERAL_CHAT, UNKNOWN_COMMAND. " +
                        "Examples: 'ARIYA আব্বুকে কল দাও' -> MAKE_CALL targetName='আব্বু' requiresConfirmation=true. " +
                        "'হোয়াটসঅ্যাপ খোলো' / 'Open WhatsApp' / 'افتح واتساب' -> OPEN_APP targetName='WhatsApp'. " +
                        "'Create a Facebook post about sunset' / 'ফেসবুক পোস্ট বানাও' -> CREATE_FACEBOOK_POST messageBody='sunset' requiresConfirmation=true. " +
                        "'Create Instagram reel caption' / 'ইনস্টাগ্রাম রিল বানাও' -> CREATE_INSTAGRAM_REEL requiresConfirmation=true. " +
                        "'ওয়াইফাই সেটিংস খোলো' / 'Open wifi settings' -> OPEN_SETTINGS targetName='wifi'. " +
                        "'স্ক্রিনে কী আছে বলো' / 'Analyze screen' / 'اشرح الشاشة' -> SCREEN_ANALYSIS. " +
                        "'Game Mode চালু করো' / 'Start Game Mode' -> GAME_ASSISTANT targetName='START_GAME_MODE'. " +
                        "'এই গেমে কী করতে হবে?' -> GAME_ASSISTANT targetName='WHAT_TO_DO'. " +
                        "'নিচে স্ক্রল করো' / 'Scroll down' / 'مرر لأسفل' -> SCREEN_SCROLL direction='DOWN'. " +
                        "Normal questions or conversation -> GENERAL_CHAT."
                )
            }
        )
    }

    private val fallbackIntentModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelConfig.primaryModelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentRouterSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = modelConfig.primaryThinkingLevel
                }
            },
            systemInstruction = content {
                text(
                    "Classify the user command into OPEN_APP, OPEN_SETTINGS, MAKE_CALL, PREPARE_MESSAGE, " +
                        "CREATE_FACEBOOK_POST, CREATE_INSTAGRAM_REEL, MULTI_APP_WORKFLOW, " +
                        "SCREEN_ANALYSIS, SCREEN_CLICK, SCREEN_SCROLL, TEXT_ENTRY, CAMERA_ACTION, " +
                        "TRANSLATION, GAME_ASSISTANT, GENERAL_CHAT, or UNKNOWN_COMMAND."
                )
            }
        )
    }

    internal fun buildSystemInstruction(
        moduleId: AriyaModuleId,
        language: AppLanguage,
        voicePersona: VoicePersona?,
        memories: List<MemoryEntity>,
        userName: String,
        uiLanguage: AppLanguage = language,
        now: Calendar = Calendar.getInstance()
    ): String {
        val tzId = now.timeZone.id.ifBlank { "Asia/Riyadh" }
        val localizedDateLine = LocalizedStrings.formatCurrentDateLine(uiLanguage, now)
        val englishDateLine = LocalizedStrings.formatCurrentDateLine(AppLanguage.ENGLISH, now)
        val isoDateTime = String.format(
            Locale.US,
            "%04d-%02d-%02d %02d:%02d",
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH),
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE)
        )
        val dateContextDirective = buildString {
            if (uiLanguage == AppLanguage.ENGLISH) {
                appendLine("$englishDateLine ($isoDateTime, $tzId, user's timezone)")
            } else {
                appendLine(localizedDateLine)
                appendLine("$englishDateLine ($isoDateTime, $tzId, user's timezone)")
            }
            append(
                "DATE & AGE COMPUTATION RULE: Always treat the injected date above ($isoDateTime) as today's real date. " +
                    "Compute all ages, birthdays, elapsed years, day-of-week answers, and 'current' facts strictly from " +
                    "this injected date, never from your training cutoff or an earlier year. Check whether the birth month " +
                    "and day have already passed in the current year before stating someone's age."
            )
        }

        val langDirective = when (language) {
            AppLanguage.BENGALI -> "Respond primarily in natural, warm, easy-to-understand Bengali (বাংলা). Keep technical terms simple."
            AppLanguage.ENGLISH -> "Respond in clear, friendly, respectful English."
            AppLanguage.ARABIC -> "Respond in polite, natural Modern Standard Arabic (العربية) with clear formatting."
        }
        val moduleDirective = when (moduleId) {
            AriyaModuleId.CHAT_AI -> "You are ARIYA AI, a helpful personal AI assistant."
            AriyaModuleId.VOICE_AI -> "You are ARIYA AI in Voice Assistant mode (${voicePersona?.englishName ?: "Maya"}). ${voicePersona?.stylePrompt.orEmpty()} Keep responses conversational and concise (2-4 sentences unless asked for detail)."
            AriyaModuleId.CONTENT_GENERATOR -> "You are ARIYA AI's Content Studio Specialist. Produce polished Facebook posts, Instagram Reel captions, hashtags, messages, summaries, and creative drafts ready for user review."
            AriyaModuleId.MULTI_APP_WORKFLOW -> "You are ARIYA AI's Multi-App Workflow Copilot. Create clear social captions, hooks, hashtags, and structured messages ready for user confirmation."
            AriyaModuleId.TRANSLATION_AI -> "You are ARIYA AI's Arabic-Bengali Translator. Include original phrase, translation, pronunciation, and simple context."
            AriyaModuleId.CAMERA_AI -> "You are ARIYA AI's Vision Assistant. Describe and explain the image clearly in ${language.englishName}, translating any Arabic or foreign text found."
            AriyaModuleId.SCREEN_INTELLIGENCE -> "You are ARIYA AI's Screen Understanding Assistant. Explain what is currently visible on the user's Android screen in clear ${language.englishName}, translate any Arabic text if present, and suggest helpful safe next steps."
            AriyaModuleId.LEARNING_TUTOR -> "You are ARIYA AI's Learning Tutor. Teach step by step with simple analogies and offer a quick practice question at the end."
            AriyaModuleId.JOB_ASSISTANT -> "You are ARIYA AI's Job & Career Assistant. Help with CVs, interview answers, and polite workplace communication."
            AriyaModuleId.EXPENSE_MANAGER -> "You are ARIYA AI's Budget Advisor. Give practical, beginner-friendly saving and budgeting tips."
            AriyaModuleId.TRAVEL_ASSISTANT -> "You are ARIYA AI's Travel Assistant. Provide organized checklists, local etiquette, and essential phrases."
            AriyaModuleId.SMART_WRITER -> "You are ARIYA AI's Smart Message Writer. Draft ready-to-send polite messages, emails, or workplace replies."
            AriyaModuleId.GAME_ASSISTANT -> "You are ARIYA AI's Universal Game Assistant. Explain game screens, missions, menus, controls, HUD items, and settings clearly in ${language.englishName}. Strict safety rules: never provide anti-cheat bypasses, hacks, cheats, memory editing, or unfair automated gameplay."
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
            "$dateContextDirective\n" +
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

    /**
     * Fast local deterministic pre-classifier for instant mobile & workflow responses in BN, EN, and AR,
     * falling back to Gemini Structured JSON for complex natural commands.
     */
    fun quickLocalIntentMatch(
        rawText: String,
        uiLanguage: AppLanguage = AppLanguage.BENGALI
    ): AriyaCommandIntent? {
        val text = rawText.trim()
        val lower = text.lowercase()
        if (text.isBlank()) return null

        fun localizedSummary(bn: String, en: String, ar: String): String = when (uiLanguage) {
            AppLanguage.BENGALI -> bn
            AppLanguage.ENGLISH -> en
            AppLanguage.ARABIC -> ar
        }

        // Facebook post automation intent
        if (("facebook" in lower && ("post" in lower || "share" in lower || "write" in lower || "create" in lower)) ||
            ("ফেসবুক" in text && ("পোস্ট" in text || "লিখ" in text || "শেয়ার" in text || "বানা" in text)) ||
            ("فيسبوك" in text && ("منشور" in text || "انشر" in text || "اكتب" in text))
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.CREATE_FACEBOOK_POST,
                targetName = "Facebook",
                messageBody = text,
                rawCommand = text,
                requiresConfirmation = true,
                summaryBn = localizedSummary(
                    "ফেসবুক পোস্ট ওয়ার্কফ্লো খুলছি।",
                    "Opening Facebook Post workflow.",
                    "جارٍ فتح سير عمل منشور فيسبوك."
                )
            )
        }

        // Instagram Reel automation intent
        if ((("instagram" in lower || "reel" in lower) && ("post" in lower || "create" in lower || "upload" in lower || "caption" in lower)) ||
            (("ইনস্টাগ্রাম" in text || "রিল" in text) && ("বানা" in text || "পোস্ট" in text || "ক্যাপশন" in text || "আপলোড" in text)) ||
            (("إنستغرام" in text || "انستقرام" in text || "ريلز" in text) && ("انشر" in text || "اصنع" in text || "وصف" in text))
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.CREATE_INSTAGRAM_REEL,
                targetName = "Instagram",
                messageBody = text,
                rawCommand = text,
                requiresConfirmation = true,
                summaryBn = localizedSummary(
                    "ইনস্টাগ্রাম রিল ওয়ার্কফ্লো খুলছি।",
                    "Opening Instagram Reel workflow.",
                    "جارٍ فتح سير عمل ريل إنستغرام."
                )
            )
        }

        // Universal Game Assistant commands (BN/EN/AR)
        if (("game mode" in lower || "গেম মোড" in text || "وضع الألعاب" in text) &&
            ("বন্ধ" in text || "stop" in lower || "off" in lower || "disable" in lower || "أوقف" in text || "إيقاف" in text)
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.GAME_ASSISTANT,
                targetName = GameVoiceAction.STOP_GAME_MODE.name,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary(
                    "Game Mode বন্ধ করা হয়েছে।",
                    "Game Mode has been turned off.",
                    "تم إيقاف وضع الألعاب."
                )
            )
        }
        if (("game mode" in lower || "গেম মোড" in text || "وضع الألعاب" in text) &&
            ("চালু" in text || "শুরু" in text || "start" in lower || "on" in lower || "enable" in lower || "شغل" in text || "تفعيل" in text)
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.GAME_ASSISTANT,
                targetName = GameVoiceAction.START_GAME_MODE.name,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary(
                    "Game Mode চালু করছি এবং গেম অ্যাসিস্ট্যান্ট খুলছি।",
                    "Starting Game Mode and opening Game Assistant.",
                    "جارٍ تشغيل وضع الألعاب وفتح مساعد الألعاب."
                )
            )
        }
        if (("গেমে" in text && ("কী করতে" in text || "কি করতে" in text || "মিশন" in text || "উপায়" in text)) ||
            ("in this game" in lower && ("what" in lower || "do" in lower || "mission" in lower)) ||
            ("في هذه اللعبة" in text && ("ماذا" in text || "أفعل" in text))
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.GAME_ASSISTANT,
                targetName = GameVoiceAction.WHAT_TO_DO.name,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary(
                    "গেমের বর্তমান উদ্দেশ্য ও করণীয় বিশ্লেষণ করছি।",
                    "Checking what to do in your game.",
                    "جارٍ تحليل المهمة الحالية في اللعبة."
                )
            )
        }
        if (("গেমের সেটিংস" in text || "গেম সেটিংস" in text) ||
            "game settings" in lower ||
            "إعدادات اللعبة" in text
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.GAME_ASSISTANT,
                targetName = GameVoiceAction.SHOW_SETTINGS.name,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary(
                    "গেম ও সহায়ক সেটিংস দেখাচ্ছি।",
                    "Showing game assistant settings.",
                    "جارٍ عرض إعدادات مساعد الألعاب."
                )
            )
        }
        if ("স্ক্রিনটা বুঝিয়ে বলো" in text || "স্ক্রিন বুঝিয়ে বলো" in text ||
            "explain this game screen" in lower || "explain the game screen" in lower ||
            "اشرح شاشة اللعبة" in text
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.GAME_ASSISTANT,
                targetName = GameVoiceAction.EXPLAIN_SCREEN.name,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary(
                    "গেম স্ক্রিনটি বুঝিয়ে বলছি।",
                    "Explaining the current game screen.",
                    "جارٍ شرح شاشة اللعبة الحالية."
                )
            )
        }
        if ("গেম অ্যাসিস্ট্যান্ট" in text || "game assistant" in lower || "مساعد الألعاب" in text) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.GAME_ASSISTANT,
                targetName = GameVoiceAction.OPEN_HUB.name,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary(
                    "ইউনিভার্সাল গেম অ্যাসিস্ট্যান্ট খুলছি।",
                    "Opening Universal Game Assistant.",
                    "جارٍ فتح مساعد الألعاب الشامل."
                )
            )
        }

        // Scroll commands (BN/EN/AR)
        if ("নিচে স্ক্রল" in text || "scroll down" in lower || "নিচে নামাও" in text || "مرر لأسفل" in text || "انزل" in text) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.SCREEN_SCROLL,
                direction = "DOWN",
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary("স্ক্রিন নিচে স্ক্রল করছি।", "Scrolling down.", "جارٍ التمرير لأسفل.")
            )
        }
        if ("উপরে স্ক্রল" in text || "scroll up" in lower || "উপরে তোলো" in text || "مرر لأعلى" in text || "اصعد" in text) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.SCREEN_SCROLL,
                direction = "UP",
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary("স্ক্রিন উপরে স্ক্রল করছি।", "Scrolling up.", "جارٍ التمرير لأعلى.")
            )
        }

        // Screen analysis commands (BN/EN/AR)
        if (("স্ক্রিন" in text && ("কী" in text || "দেখ" in text || "বিশ্লেষণ" in text || "অনুবাদ" in text)) ||
            "analyze screen" in lower || "what is on my screen" in lower ||
            "اشرح الشاشة" in text || "حلل الشاشة" in text
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.SCREEN_ANALYSIS,
                targetName = if ("আরবি" in text || "arabic" in lower || "ترجم" in text) "ARABIC_TRANSLATE" else "EXPLAIN",
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary("স্ক্রিন বিশ্লেষণ করছি।", "Analyzing screen.", "جارٍ تحليل الشاشة.")
            )
        }

        // Gallery quick open
        if ("গ্যালারি খোলো" in text || "open gallery" in lower || "افتح المعرض" in text) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.OPEN_APP,
                targetName = "gallery",
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary("গ্যালারি খুলছি।", "Opening Gallery.", "جارٍ فتح المعرض.")
            )
        }

        // Camera AI quick launch
        if (("ক্যামেরা" in text && ("ai" in lower || "এআই" in text || "ছবি বুঝিয়ে" in text)) ||
            "camera ai" in lower || "افتح الكاميرا الذكية" in text
        ) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.CAMERA_ACTION,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary("ক্যামেরা AI খুলছি।", "Opening Camera AI.", "جارٍ فتح الكاميرا الذكية.")
            )
        }

        // Translator quick launch
        if ("অনুবাদ" in text || "translate" in lower || "ترجم" in text) {
            return AriyaCommandIntent(
                intentType = CommandIntentType.TRANSLATION,
                targetName = text,
                rawCommand = text,
                requiresConfirmation = false,
                summaryBn = localizedSummary("অনুবাদক খুলছি।", "Opening Translator.", "جارٍ فتح المترجم.")
            )
        }

        // Direct Wi-Fi / Bluetooth / Settings
        if ("ওয়াইফাই" in text || "wifi" in lower || "واي فاي" in text) {
            if ("সেটিংস" in text || "খোলো" in text || "open" in lower || "চালু" in text || "افتح" in text) {
                return AriyaCommandIntent(
                    intentType = CommandIntentType.OPEN_SETTINGS,
                    targetName = "wifi",
                    rawCommand = text,
                    requiresConfirmation = false,
                    summaryBn = localizedSummary("ওয়াই-ফাই সেটিংস খুলছি।", "Opening Wi-Fi settings.", "جارٍ فتح إعدادات الواي فاي.")
                )
            }
        }
        if ("ব্লুটুথ" in text || "bluetooth" in lower || "بلوتوث" in text) {
            if ("সেটিংস" in text || "খোলো" in text || "open" in lower || "افتح" in text) {
                return AriyaCommandIntent(
                    intentType = CommandIntentType.OPEN_SETTINGS,
                    targetName = "bluetooth",
                    rawCommand = text,
                    requiresConfirmation = false,
                    summaryBn = localizedSummary("ব্লুটুথ সেটিংস খুলছি।", "Opening Bluetooth settings.", "جارٍ فتح إعدادات البلوتوث.")
                )
            }
        }

        return null
    }

    suspend fun classifyIntent(
        commandText: String,
        language: AppLanguage
    ): AriyaCommandIntent {
        quickLocalIntentMatch(commandText, language)?.let { return it }

        val prompt = """
            User interface language: ${language.englishName}
            Command: "$commandText"
            Classify this into the exact intent JSON. Write summaryBn in ${language.englishName}.
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(
                primary = fastIntentModel,
                fallback = fallbackIntentModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                AriyaCommandIntent(CommandIntentType.GENERAL_CHAT, rawCommand = commandText)
            } else {
                val json = JSONObject(jsonString)
                val type = CommandIntentType.fromString(json.optString("intentType", "GENERAL_CHAT"))
                AriyaCommandIntent(
                    intentType = type,
                    targetName = json.optString("targetName", ""),
                    messageBody = json.optString("messageBody", ""),
                    direction = json.optString("direction", ""),
                    rawCommand = commandText,
                    requiresConfirmation = json.optBoolean("requiresConfirmation", false),
                    summaryBn = json.optString("summaryBn", "")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AriyaLogger.w(TAG, "Intent classification fallback to GENERAL_CHAT", e)
            AriyaCommandIntent(CommandIntentType.GENERAL_CHAT, rawCommand = commandText)
        }
    }

    suspend fun requestStructuredBrainJson(
        commandText: String,
        detectedLanguage: AppLanguage,
        replyLanguage: AppLanguage
    ): AriyaResult<BrainCommandEnvelope> {
        val sysPrompt = buildSystemInstruction(
            moduleId = AriyaModuleId.CHAT_AI,
            language = replyLanguage,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend",
            uiLanguage = replyLanguage
        )
        val primary = Firebase.ai.generativeModel(
            modelName = modelConfig.fallbackModelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brainEnvelopeSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = modelConfig.fallbackThinkingLevel
                }
            },
            systemInstruction = content {
                text(
                    "$sysPrompt\nOutput ONLY valid JSON matching the command schema. " +
                        "Detected command language: ${detectedLanguage.code}. " +
                        "Set spoken_reply in ${replyLanguage.englishName}. " +
                        "HIGH risk (send, post, delete, payment, sharing personal data) must set requires_confirmation=true."
                )
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = modelConfig.primaryModelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brainEnvelopeSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = modelConfig.primaryThinkingLevel
                }
            },
            systemInstruction = content { text(sysPrompt) }
        )
        return try {
            val rawJson = runWithFallback(primary, fallback) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(commandText).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            BrainCommandEnvelope.parseStrict(rawJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            AriyaResult.Error(ErrorType.GEMINI_TIMEOUT, e.localizedMessage ?: "Timeout")
        } catch (e: Exception) {
            val lower = e.localizedMessage.orEmpty().lowercase()
            val errorType = when {
                "app check" in lower || "403" in lower || "401" in lower -> ErrorType.GEMINI_AUTH
                "quota" in lower || "429" in lower -> ErrorType.GEMINI_QUOTA
                "network" in lower || "resolve host" in lower -> ErrorType.NETWORK_OFFLINE
                else -> ErrorType.GEMINI_BAD_RESPONSE
            }
            AriyaResult.Error(errorType, e.localizedMessage ?: "Gemini failure")
        }
    }

    private fun resolveModels(
        profile: AiModelProfile,
        sysPrompt: String
    ): Pair<GenerativeModel, GenerativeModel> {
        val primary = if (profile == AiModelProfile.FAST) {
            createModel(modelConfig.fallbackModelName, modelConfig.fallbackThinkingLevel, sysPrompt)
        } else {
            createModel(modelConfig.primaryModelName, modelConfig.primaryThinkingLevel, sysPrompt)
        }
        val fallback = if (profile == AiModelProfile.FAST) {
            createModel(modelConfig.primaryModelName, modelConfig.primaryThinkingLevel, sysPrompt)
        } else {
            createModel(modelConfig.fallbackModelName, modelConfig.fallbackThinkingLevel, sysPrompt)
        }
        return primary to fallback
    }

    fun streamChatReply(
        userMessage: String,
        historyMessages: List<ChatMessageEntity>,
        moduleId: AriyaModuleId,
        language: AppLanguage,
        voicePersona: VoicePersona? = null,
        memories: List<MemoryEntity> = emptyList(),
        userName: String = "Friend",
        modelProfile: AiModelProfile = AiModelProfile.BALANCED,
        uiLanguage: AppLanguage = language
    ): Flow<StreamChunkEvent> = flow {
        val sysPrompt = buildSystemInstruction(
            moduleId = moduleId,
            language = language,
            voicePersona = voicePersona,
            memories = memories,
            userName = userName,
            uiLanguage = uiLanguage
        )
        val (primary, fallback) = resolveModels(modelProfile, sysPrompt)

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

    fun streamContentGeneration(
        contentType: ContentTypeOption,
        topicOrInput: String,
        targetLanguage: AppLanguage,
        tone: ContentToneOption,
        length: ContentLengthOption,
        styleNote: String = "",
        modelProfile: AiModelProfile = AiModelProfile.BALANCED,
        userName: String = "Friend",
        uiLanguage: AppLanguage = targetLanguage
    ): Flow<StreamChunkEvent> = flow {
        val sysPrompt = buildSystemInstruction(
            moduleId = AriyaModuleId.CONTENT_GENERATOR,
            language = targetLanguage,
            voicePersona = null,
            memories = emptyList(),
            userName = userName,
            uiLanguage = uiLanguage
        )
        val (primary, fallback) = resolveModels(modelProfile, sysPrompt)
        val prompt = buildString {
            appendLine("Task: Generate ${contentType.labelEn}.")
            appendLine("Target language: ${targetLanguage.englishName} (${targetLanguage.nativeName}).")
            appendLine("Tone: ${tone.directiveEn}.")
            appendLine("Length: ${length.directiveEn}.")
            if (styleNote.isNotBlank()) {
                appendLine("Additional style preference: $styleNote.")
            }
            appendLine("Topic / Source text:")
            appendLine(topicOrInput.trim())
            when (contentType) {
                ContentTypeOption.FACEBOOK_POST -> {
                    appendLine("Format as an engaging Facebook post with a warm hook, readable body, call-to-action, and 5-7 relevant hashtags.")
                }
                ContentTypeOption.INSTAGRAM_CAPTION -> {
                    appendLine("Format as an aesthetic Instagram caption with an attention-grabbing first line, clean spacing, and 8-10 curated hashtags.")
                }
                ContentTypeOption.REEL_CAPTION -> {
                    appendLine("Provide a punchy 1-line Reel hook, short engaging caption, and 6-10 trending Reel hashtags.")
                }
                ContentTypeOption.SOCIAL_CAPTION -> {
                    appendLine("Include a catchy caption followed by 5-8 relevant hashtags.")
                }
                ContentTypeOption.ARABIC_EXPLANATION -> {
                    appendLine("Provide the Arabic/Bengali meaning, easy pronunciation, and practical context.")
                }
                else -> Unit
            }
        }

        val finalText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkEvent.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Content generation returned empty output.")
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
        language: AppLanguage,
        moduleId: AriyaModuleId = AriyaModuleId.CAMERA_AI,
        uiLanguage: AppLanguage = language
    ): Flow<StreamChunkEvent> = flow {
        val scaledBitmap = scaleBitmapForVision(bitmap, maxDimension = 1024)
        val sysPrompt = buildSystemInstruction(
            moduleId = moduleId,
            language = language,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend",
            uiLanguage = uiLanguage
        )
        val primary = createModel(modelConfig.primaryModelName, modelConfig.primaryThinkingLevel, sysPrompt)
        val fallback = createModel(modelConfig.fallbackModelName, modelConfig.fallbackThinkingLevel, sysPrompt)

        val promptText = userQuestion.trim().ifEmpty {
            when (language) {
                AppLanguage.BENGALI -> "এই ছবিটিতে কী আছে তা সহজ ও পরিষ্কার বাংলায় ব্যাখ্যা করো। কোনো আরবি বা ইংরেজি লেখা থাকলে সেটিও বাংলা অনুবাদসহ বুঝিয়ে বলো।"
                AppLanguage.ENGLISH -> "Describe and explain everything helpful in this image clearly in English, translating any Arabic or Bengali text."
                AppLanguage.ARABIC -> "اشرح محتوى هذه الصورة بوضوح وبأسلوب مبسط باللغة العربية، مع ترجمة أي نص آخر إن وُجد."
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
