package com.example.domain.brain

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.ai.AriyaBrain
import com.example.core.AriyaResult
import com.example.core.DispatcherProvider
import com.example.data.preferences.UserPreferences
import com.example.data.repository.RoutineRepository
import com.example.domain.LocalizedStrings
import com.example.domain.model.BrainCommandEnvelope
import com.example.domain.model.BrainModuleTarget
import com.example.domain.model.BrainRiskLevel
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import com.example.model.AriyaCommandIntent
import com.example.model.AriyaModuleId
import com.example.model.CommandIntentType
import com.example.model.GameVoiceAction
import com.example.ui.navigation.AriyaRoutes
import kotlinx.coroutines.withContext
import java.util.Calendar

class IntentClassifier(
    private val ariyaBrain: AriyaBrain,
    private val dispatchers: DispatcherProvider
) {
    private val bengaliRange = Regex("[\\u0980-\\u09FF]")
    private val arabicRange = Regex("[\\u0600-\\u06FF]")

    fun detectCommandLanguage(rawText: String, fallback: AppLanguage = AppLanguage.BENGALI): AppLanguage {
        val text = rawText.trim()
        if (text.isEmpty()) return fallback
        return when {
            bengaliRange.containsMatchIn(text) -> AppLanguage.BENGALI
            arabicRange.containsMatchIn(text) -> AppLanguage.ARABIC
            text.any { it in 'a'..'z' || it in 'A'..'Z' } -> AppLanguage.ENGLISH
            else -> fallback
        }
    }

    fun quickLocalEnvelopeMatch(
        rawText: String,
        replyLanguage: AppLanguage
    ): BrainCommandEnvelope? {
        val text = rawText.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()
        val detectedLang = detectCommandLanguage(text, replyLanguage)

        fun loc(bn: String, en: String, ar: String): String = when (replyLanguage) {
            AppLanguage.BENGALI -> bn
            AppLanguage.ENGLISH -> en
            AppLanguage.ARABIC -> ar
        }

        // Exact V6 example mappings + routine + local offline commands
        if (("game mode" in lower || "গেম মোড" in text || "وضع الألعاب" in text) &&
            ("বন্ধ" in text || "stop" in lower || "off" in lower || "disable" in lower || "أوقف" in text)
        ) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.GAME,
                action = "STOP_GAME_MODE",
                risk = BrainRiskLevel.LOW,
                requiresConfirmation = false,
                spokenReply = loc("Game Mode বন্ধ করা হয়েছে।", "Game Mode turned off.", "تم إيقاف وضع الألعاب.")
            )
        }

        if (("game mode" in lower || "গেম মোড" in text || "وضع الألعاب" in text) &&
            ("চালু" in text || "শুরু" in text || "start" in lower || "on" in lower || "enable" in lower || "شغل" in text)
        ) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.GAME,
                action = "START_GAME_MODE",
                risk = BrainRiskLevel.LOW,
                requiresConfirmation = false,
                spokenReply = loc("Game Mode চালু করছি।", "Starting Game Mode.", "جارٍ تشغيل وضع الألعاب.")
            )
        }

        if ("স্ক্রিনটা বুঝিয়ে বলো" in text || "স্ক্রিন বুঝিয়ে বলো" in text ||
            "explain screen" in lower || "explain the screen" in lower || "اشرح الشاشة" in text
        ) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.SCREEN_VISION,
                action = "EXPLAIN_SCREEN",
                risk = BrainRiskLevel.LOW,
                requiresConfirmation = false,
                spokenReply = loc("স্ক্রিন বিশ্লেষণ করছি।", "Explaining the screen.", "جارٍ شرح الشاشة.")
            )
        }

        if ("পোস্ট করে দাও" in text || "পাবলিশ" in text || "publish post" in lower || "post now" in lower || "انشر الآن" in text) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.APP_AUTOMATION,
                action = "PUBLISH",
                params = mapOf("text" to text),
                risk = BrainRiskLevel.HIGH,
                requiresConfirmation = true,
                spokenReply = loc("পোস্ট করব? হ্যাঁ বা না বলুন।", "Publish this post? Say yes or no.", "هل أنشر المنشور؟ قل نعم أو لا.")
            ).enforceRiskAndConfirmation()
        }

        if (("ফেসবুক" in text || "facebook" in lower) &&
            ("প্রস্তুত" in text || "তৈরি" in text || "বানা" in text || "prepare" in lower || "draft" in lower)
        ) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.APP_AUTOMATION,
                action = "PREPARE_POST",
                params = mapOf("app" to "facebook", "text" to text),
                risk = BrainRiskLevel.MEDIUM,
                requiresConfirmation = true,
                spokenReply = loc("ফেসবুক পোস্ট প্রস্তুত করছি।", "Preparing your Facebook post.", "جارٍ تجهيز منشور فيسبوك.")
            )
        }

        if (("আরবিতে অনুবাদ" in text || "translate to arabic" in lower || "ترجم للعربية" in text) ||
            ("অনুবাদ" in text || "translate" in lower)
        ) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.CONTENT,
                action = "TRANSLATE",
                params = mapOf("text" to text),
                risk = BrainRiskLevel.LOW,
                requiresConfirmation = false,
                spokenReply = loc("অনুবাদক খুলছি।", "Opening Translator.", "جارٍ فتح المترجم.")
            )
        }

        if ("রুটিন" in text || "routine" in lower || "روتين" in text) {
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.CONTENT,
                action = "RUN_ROUTINE",
                params = mapOf("text" to text),
                risk = BrainRiskLevel.LOW,
                requiresConfirmation = false,
                spokenReply = loc("আপনার রুটিন চালাচ্ছি।", "Running your routine.", "جارٍ تشغيل الروتين.")
            )
        }

        if ("কয়টা বাজে" in text || "সময়" in text || "আজ কত তারিখ" in text ||
            "what time" in lower || "current time" in lower || "today's date" in lower || "كم الساعة" in text
        ) {
            val cal = Calendar.getInstance()
            val dateLine = LocalizedStrings.formatCurrentDateLine(replyLanguage, cal)
            val timeStr = String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            return BrainCommandEnvelope(
                language = detectedLang,
                module = BrainModuleTarget.VOICE,
                action = "TIME_DATE",
                risk = BrainRiskLevel.LOW,
                requiresConfirmation = false,
                spokenReply = "$dateLine — $timeStr"
            )
        }

        // Offline local app/settings launcher (e.g. "open whatsapp", "হোয়াটসঅ্যাপ খোলো", "افتح واتساب")
        val hasOpenVerb = "open " in lower || "launch " in lower || "খোলো" in text || "খুলো" in text ||
            "ওপেন" in text || "চালু করো" in text || "افتح" in text
        if (hasOpenVerb) {
            val settingsKeywords = listOf("setting", "সেটিংস", "إعدادات", "wifi", "ওয়াইফাই", "bluetooth", "ব্লুটুথ")
            if (settingsKeywords.any { it in lower || it in text }) {
                val targetSetting = when {
                    "wifi" in lower || "ওয়াইফাই" in text -> "wifi"
                    "bluetooth" in lower || "ব্লুটুথ" in text -> "bluetooth"
                    else -> "settings"
                }
                return BrainCommandEnvelope(
                    language = detectedLang,
                    module = BrainModuleTarget.PHONE_CONTROL,
                    action = "OPEN_SETTINGS",
                    params = mapOf("app" to targetSetting),
                    risk = BrainRiskLevel.LOW,
                    requiresConfirmation = false,
                    spokenReply = loc("সেটিংস খুলছি।", "Opening settings.", "جارٍ فتح الإعدادات.")
                )
            }
            val knownApps = listOf(
                "whatsapp" to listOf("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ", "واتساب"),
                "youtube" to listOf("youtube", "ইউটিউব", "يوتيوب"),
                "camera" to listOf("camera", "ক্যামেরা", "الكاميرا"),
                "gallery" to listOf("gallery", "গ্যালারি", "المعرض"),
                "facebook" to listOf("facebook", "ফেসবুক", "فيسبوك"),
                "instagram" to listOf("instagram", "ইনস্টাগ্রাম", "إنستغرام", "انستقرام"),
                "chrome" to listOf("chrome", "ক্রোম", "browser", "ব্রাউজার"),
                "maps" to listOf("maps", "ম্যাপ", "خرائط"),
                "calculator" to listOf("calculator", "ক্যালকুলেটর", "حاسبة"),
                "clock" to listOf("clock", "ঘড়ি", "alarm", "অ্যালার্ম"),
                "contacts" to listOf("contacts", "কন্টাক্ট", "جهات الاتصال")
            )
            val matchedApp = knownApps.firstOrNull { (_, keywords) ->
                keywords.any { kw -> kw in lower || kw in text }
            }?.first
            if (matchedApp != null) {
                return BrainCommandEnvelope(
                    language = detectedLang,
                    module = BrainModuleTarget.PHONE_CONTROL,
                    action = "OPEN_APP",
                    params = mapOf("app" to matchedApp),
                    risk = BrainRiskLevel.LOW,
                    requiresConfirmation = false,
                    spokenReply = loc("$matchedApp খুলছি।", "Opening $matchedApp.", "جارٍ فتح $matchedApp.")
                )
            }
        }

        // Delegate to existing quick local intent matcher for apps, settings, scrolls, etc.
        val legacy = ariyaBrain.quickLocalIntentMatch(text, replyLanguage) ?: return null
        val (targetModule, actionName, risk) = when (legacy.intentType) {
            CommandIntentType.OPEN_APP -> Triple(BrainModuleTarget.PHONE_CONTROL, "OPEN_APP", BrainRiskLevel.LOW)
            CommandIntentType.OPEN_SETTINGS -> Triple(BrainModuleTarget.PHONE_CONTROL, "OPEN_SETTINGS", BrainRiskLevel.LOW)
            CommandIntentType.MAKE_CALL -> Triple(BrainModuleTarget.PHONE_CONTROL, "MAKE_CALL", BrainRiskLevel.HIGH)
            CommandIntentType.PREPARE_MESSAGE -> Triple(BrainModuleTarget.APP_AUTOMATION, "SEND_MESSAGE", BrainRiskLevel.HIGH)
            CommandIntentType.CREATE_FACEBOOK_POST -> Triple(BrainModuleTarget.APP_AUTOMATION, "PREPARE_POST", BrainRiskLevel.MEDIUM)
            CommandIntentType.CREATE_INSTAGRAM_REEL -> Triple(BrainModuleTarget.APP_AUTOMATION, "PREPARE_REEL", BrainRiskLevel.MEDIUM)
            CommandIntentType.SCREEN_ANALYSIS -> Triple(BrainModuleTarget.SCREEN_VISION, "EXPLAIN_SCREEN", BrainRiskLevel.LOW)
            CommandIntentType.SCREEN_SCROLL -> Triple(BrainModuleTarget.SCREEN_VISION, "SCREEN_SCROLL", BrainRiskLevel.LOW)
            CommandIntentType.CAMERA_ACTION -> Triple(BrainModuleTarget.CAMERA, "OPEN_CAMERA", BrainRiskLevel.LOW)
            CommandIntentType.TRANSLATION -> Triple(BrainModuleTarget.CONTENT, "TRANSLATE", BrainRiskLevel.LOW)
            CommandIntentType.GAME_ASSISTANT -> Triple(BrainModuleTarget.GAME, legacy.targetName.ifBlank { "OPEN_HUB" }, BrainRiskLevel.LOW)
            else -> Triple(BrainModuleTarget.CHAT, "GENERAL_CHAT", BrainRiskLevel.LOW)
        }
        val params = buildMap {
            if (legacy.targetName.isNotBlank()) put("app", legacy.targetName)
            if (legacy.messageBody.isNotBlank()) put("text", legacy.messageBody)
            if (legacy.direction.isNotBlank()) put("direction", legacy.direction)
        }
        return BrainCommandEnvelope(
            language = detectedLang,
            module = targetModule,
            action = actionName,
            params = params,
            risk = risk,
            requiresConfirmation = legacy.requiresConfirmation || risk == BrainRiskLevel.HIGH,
            spokenReply = legacy.summaryBn
        ).enforceRiskAndConfirmation()
    }

    suspend fun classify(
        commandText: String,
        replyLanguage: AppLanguage,
        isOnline: Boolean
    ): AriyaResult<BrainCommandEnvelope> = withContext(dispatchers.io) {
        val clean = commandText.trim()
        if (clean.isEmpty()) {
            return@withContext AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, "Empty command")
        }
        quickLocalEnvelopeMatch(clean, replyLanguage)?.let {
            return@withContext AriyaResult.Success(it.enforceRiskAndConfirmation())
        }
        if (!isOnline) {
            return@withContext AriyaResult.Error(ErrorType.NETWORK_OFFLINE, "Device is offline")
        }
        when (val result = ariyaBrain.requestStructuredBrainJson(clean, detectCommandLanguage(clean, replyLanguage), replyLanguage)) {
            is AriyaResult.Success -> AriyaResult.Success(result.data.enforceRiskAndConfirmation())
            is AriyaResult.Error -> result
            is AriyaResult.Loading -> result
        }
    }
}

class ModuleRouter {
    fun toRoute(module: BrainModuleTarget): String = when (module) {
        BrainModuleTarget.CHAT -> AriyaRoutes.CHAT
        BrainModuleTarget.VOICE -> AriyaRoutes.VOICE
        BrainModuleTarget.WAKEWORD -> AriyaRoutes.VOICE
        BrainModuleTarget.SCREEN_VISION -> AriyaRoutes.SCREEN_INTELLIGENCE
        BrainModuleTarget.PHONE_CONTROL -> AriyaRoutes.MOBILE_CONTROL
        BrainModuleTarget.APP_AUTOMATION -> AriyaRoutes.MULTI_APP_WORKFLOW
        BrainModuleTarget.GAME -> AriyaRoutes.GAME_ASSISTANT
        BrainModuleTarget.CONTENT -> AriyaRoutes.CONTENT_GENERATOR
        BrainModuleTarget.MEMORY -> AriyaRoutes.MEMORY
        BrainModuleTarget.CAMERA -> AriyaRoutes.CAMERA_AI
        BrainModuleTarget.SECURITY -> AriyaRoutes.SECURITY
    }

    fun toLegacyIntent(envelope: BrainCommandEnvelope, rawCommand: String): AriyaCommandIntent {
        val safe = envelope.enforceRiskAndConfirmation()
        val actionUpper = safe.action.uppercase()
        val intentType = when (safe.module) {
            BrainModuleTarget.PHONE_CONTROL -> when {
                "SETTINGS" in actionUpper -> CommandIntentType.OPEN_SETTINGS
                "CALL" in actionUpper -> CommandIntentType.MAKE_CALL
                else -> CommandIntentType.OPEN_APP
            }
            BrainModuleTarget.APP_AUTOMATION -> when {
                "REEL" in actionUpper || "INSTAGRAM" in safe.params["app"].orEmpty().lowercase() -> CommandIntentType.CREATE_INSTAGRAM_REEL
                "POST" in actionUpper || "PUBLISH" in actionUpper -> CommandIntentType.CREATE_FACEBOOK_POST
                "SEND" in actionUpper || "MESSAGE" in actionUpper -> CommandIntentType.PREPARE_MESSAGE
                else -> CommandIntentType.MULTI_APP_WORKFLOW
            }
            BrainModuleTarget.SCREEN_VISION -> when {
                "SCROLL" in actionUpper -> CommandIntentType.SCREEN_SCROLL
                "CLICK" in actionUpper -> CommandIntentType.SCREEN_CLICK
                else -> CommandIntentType.SCREEN_ANALYSIS
            }
            BrainModuleTarget.GAME -> CommandIntentType.GAME_ASSISTANT
            BrainModuleTarget.CAMERA -> CommandIntentType.CAMERA_ACTION
            BrainModuleTarget.CONTENT -> if ("TRANSLATE" in actionUpper) CommandIntentType.TRANSLATION else CommandIntentType.GENERAL_CHAT
            else -> CommandIntentType.GENERAL_CHAT
        }
        val target = when (safe.module) {
            BrainModuleTarget.GAME -> GameVoiceAction.entries.firstOrNull { it.name.equals(actionUpper, ignoreCase = true) }?.name
                ?: safe.params["target"].orEmpty()
            else -> safe.params["app"] ?: safe.params["target"].orEmpty()
        }
        return AriyaCommandIntent(
            intentType = intentType,
            targetName = target,
            messageBody = safe.params["text"].orEmpty(),
            direction = safe.params["direction"].orEmpty(),
            rawCommand = rawCommand,
            requiresConfirmation = safe.requiresConfirmation,
            summaryBn = safe.spokenReply
        )
    }

    fun toAriyaModuleId(module: BrainModuleTarget): AriyaModuleId = when (module) {
        BrainModuleTarget.CHAT -> AriyaModuleId.CHAT_AI
        BrainModuleTarget.VOICE -> AriyaModuleId.VOICE_AI
        BrainModuleTarget.WAKEWORD -> AriyaModuleId.VOICE_AI
        BrainModuleTarget.SCREEN_VISION -> AriyaModuleId.SCREEN_INTELLIGENCE
        BrainModuleTarget.PHONE_CONTROL -> AriyaModuleId.MOBILE_CONTROL
        BrainModuleTarget.APP_AUTOMATION -> AriyaModuleId.MULTI_APP_WORKFLOW
        BrainModuleTarget.GAME -> AriyaModuleId.GAME_ASSISTANT
        BrainModuleTarget.CONTENT -> AriyaModuleId.CONTENT_GENERATOR
        BrainModuleTarget.MEMORY -> AriyaModuleId.MEMORY
        BrainModuleTarget.CAMERA -> AriyaModuleId.CAMERA_AI
        BrainModuleTarget.SECURITY -> AriyaModuleId.SECURITY_MANAGER
    }
}

class CommandOrchestrator(
    private val context: Context,
    private val classifier: IntentClassifier,
    private val moduleRouter: ModuleRouter,
    private val routineRepository: RoutineRepository,
    private val dispatchers: DispatcherProvider,
    private val onlineChecker: () -> Boolean = { isDeviceOnline(context) }
) {
    suspend fun orchestrate(
        rawCommand: String,
        preferences: UserPreferences
    ): AriyaResult<BrainCommandEnvelope> = withContext(dispatchers.io) {
        val clean = rawCommand.trim()
        if (clean.isEmpty()) {
            return@withContext AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, "Empty command")
        }

        val replyLanguage = preferences.aiResponseLanguage
        val detectedLang = classifier.detectCommandLanguage(clean, preferences.language)

        // Check user-editable Room routines first (works even offline)
        val matchedRoutine = routineRepository.findMatchingRoutine(clean)
        if (matchedRoutine != null) {
            val reply = when (replyLanguage) {
                AppLanguage.BENGALI -> "রুটিন '${matchedRoutine.title}' চালানো হচ্ছে।"
                AppLanguage.ENGLISH -> "Running routine '${matchedRoutine.title}'."
                AppLanguage.ARABIC -> "جارٍ تشغيل الروتين '${matchedRoutine.title}'."
            }
            return@withContext AriyaResult.Success(
                BrainCommandEnvelope(
                    language = detectedLang,
                    module = BrainModuleTarget.CONTENT,
                    action = "RUN_ROUTINE",
                    params = mapOf("routineId" to matchedRoutine.id.toString(), "title" to matchedRoutine.title),
                    risk = BrainRiskLevel.LOW,
                    requiresConfirmation = false,
                    spokenReply = reply
                )
            )
        }

        val online = onlineChecker()
        when (val result = classifier.classify(clean, replyLanguage, online)) {
            is AriyaResult.Success -> {
                val enforced = result.data.enforceRiskAndConfirmation()
                val isUnknownAction = enforced.action.equals("UNKNOWN", ignoreCase = true) ||
                    enforced.action.equals("UNKNOWN_COMMAND", ignoreCase = true)
                if (isUnknownAction) {
                    val unknownMsg = when (replyLanguage) {
                        AppLanguage.BENGALI -> "বুঝতে পারিনি। অনুগ্রহ করে আবার স্পষ্ট করে বলুন।"
                        AppLanguage.ENGLISH -> "I did not understand that. Please say it again clearly."
                        AppLanguage.ARABIC -> "لم أفهم ذلك. يرجى المحاولة مرة أخرى بوضوح."
                    }
                    AriyaResult.Success(enforced.copy(spokenReply = unknownMsg))
                } else {
                    AriyaResult.Success(enforced)
                }
            }
            is AriyaResult.Error -> result
            is AriyaResult.Loading -> result
        }
    }

    fun isLocalOfflineSupportedAction(envelope: BrainCommandEnvelope): Boolean {
        val actionUpper = envelope.action.uppercase()
        return actionUpper in setOf(
            "OPEN_APP", "OPEN_SETTINGS", "TIME_DATE", "RUN_ROUTINE",
            "START_GAME_MODE", "STOP_GAME_MODE"
        )
    }

    fun resolveRoute(module: BrainModuleTarget): String = moduleRouter.toRoute(module)

    companion object {
        fun isDeviceOnline(context: Context): Boolean {
            return runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return false
                val network = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(network) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }.getOrDefault(true)
        }
    }
}
