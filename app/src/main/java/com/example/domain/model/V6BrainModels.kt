package com.example.domain.model

import com.example.core.AriyaConstants
import com.example.core.AriyaResult
import com.example.model.AppLanguage
import org.json.JSONObject

enum class ErrorType {
    MIC_PERMISSION_DENIED,
    MIC_BUSY,
    MIC_INIT_FAILED,
    WAKE_ENGINE_MISSING,
    WAKE_ENGINE_DISCONNECTED,
    NETWORK_OFFLINE,
    GEMINI_AUTH,
    GEMINI_QUOTA,
    GEMINI_TIMEOUT,
    GEMINI_BAD_RESPONSE,
    FIREBASE_INIT_FAILED,
    PROJECTION_DENIED,
    PROJECTION_STOPPED,
    SECURE_SCREEN_BLOCKED,
    ACCESSIBILITY_DISABLED,
    ACCESSIBILITY_ACTION_FAILED,
    OVERLAY_PERMISSION_MISSING,
    FOREGROUND_SERVICE_BLOCKED,
    TTS_NOT_AVAILABLE,
    STT_LANGUAGE_UNAVAILABLE
}

enum class ErrorActionTarget {
    OPEN_APP_SETTINGS,
    OPEN_PERMISSION_DASHBOARD,
    OPEN_ACCESSIBILITY_SETTINGS,
    OPEN_OVERLAY_SETTINGS,
    OPEN_BATTERY_SETTINGS,
    OPEN_LANGUAGE_INPUT_SETTINGS,
    OPEN_NETWORK_SETTINGS,
    RETRY_ACTION,
    START_SCREEN_SHARE
}

data class ErrorPresentation(
    val type: ErrorType,
    val message: String,
    val actionLabel: String,
    val actionTarget: ErrorActionTarget
)

sealed interface AssistantStatus {
    data object Idle : AssistantStatus
    data object WakeEngineNotInstalled : AssistantStatus
    data object WakeEngineStarting : AssistantStatus
    data object WakeListening : AssistantStatus
    data object Recording : AssistantStatus
    data object Processing : AssistantStatus
    data object Speaking : AssistantStatus
    data class Error(
        val type: ErrorType,
        val recoverable: Boolean = true
    ) : AssistantStatus
}

enum class BrainRiskLevel {
    LOW,
    MEDIUM,
    HIGH;

    companion object {
        fun fromRaw(raw: String): BrainRiskLevel =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class BrainModuleTarget {
    CHAT,
    VOICE,
    WAKEWORD,
    SCREEN_VISION,
    PHONE_CONTROL,
    APP_AUTOMATION,
    GAME,
    CONTENT,
    MEMORY,
    CAMERA,
    SECURITY;

    companion object {
        fun fromRaw(raw: String): BrainModuleTarget? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

data class BrainCommandEnvelope(
    val language: AppLanguage,
    val module: BrainModuleTarget,
    val action: String,
    val params: Map<String, String> = emptyMap(),
    val risk: BrainRiskLevel,
    val requiresConfirmation: Boolean,
    val spokenReply: String
) {
    /**
     * Enforces security policy in code: HIGH-risk actions NEVER run without user confirmation,
     * regardless of what the LLM JSON claimed.
     */
    fun enforceRiskAndConfirmation(): BrainCommandEnvelope {
        val normalizedAction = action.trim().uppercase()
        val isHighRiskAction = risk == BrainRiskLevel.HIGH ||
            AriyaConstants.HIGH_RISK_ACTIONS.any { key ->
                normalizedAction == key || normalizedAction.contains(key)
            }
        return if (isHighRiskAction) {
            copy(risk = BrainRiskLevel.HIGH, requiresConfirmation = true)
        } else {
            this
        }
    }

    companion object {
        fun parseStrict(rawJson: String): AriyaResult<BrainCommandEnvelope> {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            if (cleaned.isEmpty()) {
                return AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, "Empty JSON")
            }
            return try {
                val obj = JSONObject(cleaned)
                val langCode = obj.optString("language", "").trim()
                val moduleRaw = obj.optString("module", "").trim()
                val action = obj.optString("action", "").trim()
                val riskRaw = obj.optString("risk", "").trim()
                val spokenReply = obj.optString("spoken_reply", "").trim()

                if (moduleRaw.isEmpty() || action.isEmpty() || !obj.has("requires_confirmation")) {
                    return AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, "Missing required schema fields")
                }
                val module = BrainModuleTarget.fromRaw(moduleRaw)
                    ?: return AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, "Unknown module: $moduleRaw")
                val risk = BrainRiskLevel.entries.firstOrNull {
                    it.name.equals(riskRaw, ignoreCase = true)
                } ?: return AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, "Unknown risk: $riskRaw")

                val paramsMap = mutableMapOf<String, String>()
                val paramsObj = obj.optJSONObject("params")
                if (paramsObj != null) {
                    val keys = paramsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        paramsMap[k] = paramsObj.optString(k, "")
                    }
                }

                val envelope = BrainCommandEnvelope(
                    language = AppLanguage.fromCode(langCode.ifEmpty { "bn" }),
                    module = module,
                    action = action,
                    params = paramsMap,
                    risk = risk,
                    requiresConfirmation = obj.getBoolean("requires_confirmation"),
                    spokenReply = spokenReply
                ).enforceRiskAndConfirmation()
                AriyaResult.Success(envelope)
            } catch (e: Exception) {
                AriyaResult.Error(ErrorType.GEMINI_BAD_RESPONSE, e.localizedMessage ?: "Invalid JSON")
            }
        }
    }
}

data class GameVisualGuide(
    val goal: String,
    val nextSteps: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val nextStep: String = nextSteps.firstOrNull().orEmpty(),
    val warning: String = warnings.firstOrNull().orEmpty()
) {
    constructor(goal: String, nextStep: String, warning: String) : this(
        goal = goal,
        nextSteps = if (nextStep.isNotBlank()) listOf(nextStep) else emptyList(),
        warnings = if (warning.isNotBlank()) listOf(warning) else emptyList(),
        nextStep = nextStep,
        warning = warning
    )

    companion object {
        fun fromVisionResponse(rawText: String, language: AppLanguage): GameVisualGuide {
            val text = rawText.trim()
            if (text.isEmpty()) {
                return when (language) {
                    AppLanguage.BENGALI -> GameVisualGuide(
                        goal = "তথ্য নেই",
                        nextSteps = listOf("আবার বিশ্লেষণ করুন"),
                        warnings = listOf("কোনো ঝুঁকি চিহ্নিত হয়নি"),
                        nextStep = "আবার বিশ্লেষণ করুন",
                        warning = "কোনো ঝুঁকি চিহ্নিত হয়নি"
                    )
                    AppLanguage.ENGLISH -> GameVisualGuide(
                        goal = "No data",
                        nextSteps = listOf("Analyze screen again"),
                        warnings = listOf("No warning detected"),
                        nextStep = "Analyze screen again",
                        warning = "No warning detected"
                    )
                    AppLanguage.ARABIC -> GameVisualGuide(
                        goal = "لا توجد بيانات",
                        nextSteps = listOf("أعد تحليل الشاشة"),
                        warnings = listOf("لا توجد تحذيرات"),
                        nextStep = "أعد تحليل الشاشة",
                        warning = "لا توجد تحذيرات"
                    )
                }
            }
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
            fun extractAfter(prefixes: List<String>): String? {
                for (line in lines) {
                    val cleanLine = line.removePrefix("-").removePrefix("*").replace("**", "").trim()
                    for (prefix in prefixes) {
                        if (cleanLine.startsWith(prefix, ignoreCase = true)) {
                            return cleanLine.substring(prefix.length).trim().trimStart(':', '：', '-', ' ')
                        }
                    }
                }
                return null
            }

            val goal = extractAfter(listOf("লক্ষ্য", "Goal", "Objective", "الهدف"))
                ?: lines.firstOrNull().orEmpty()
            val nextStep = extractAfter(listOf("পরের ধাপ", "করণীয়", "Next Step", "Next", "الخطوة التالية"))
                ?: lines.getOrNull(1) ?: lines.firstOrNull().orEmpty()
            val warning = extractAfter(listOf("সতর্কতা", "Warning", "Caution", "تحذير", "تنبيه"))
                ?: lines.getOrNull(2)
                ?: when (language) {
                    AppLanguage.BENGALI -> "ন্যায্য খেলার নিয়ম মেনে খেলুন; কোনো চিট ব্যবহার করবেন না।"
                    AppLanguage.ENGLISH -> "Play fairly; never use cheats or bypasses."
                    AppLanguage.ARABIC -> "العب بنزاهة وتجنب أي غش."
                }
            return GameVisualGuide(
                goal = goal,
                nextSteps = if (nextStep.isNotBlank()) listOf(nextStep) else emptyList(),
                warnings = if (warning.isNotBlank()) listOf(warning) else emptyList(),
                nextStep = nextStep,
                warning = warning
            )
        }
    }
}

data class PorcupineConfigState(
    val hasAccessKey: Boolean = false,
    val ppnFilePath: String = ""
) {
    val isReadyForPicovoice: Boolean
        get() = hasAccessKey && ppnFilePath.isNotBlank()
}

object ErrorCatalog {
    fun resolve(type: ErrorType, language: AppLanguage): ErrorPresentation {
        fun p(
            bnMsg: String,
            enMsg: String,
            arMsg: String,
            bnAct: String,
            enAct: String,
            arAct: String,
            target: ErrorActionTarget
        ): ErrorPresentation = ErrorPresentation(
            type = type,
            message = when (language) {
                AppLanguage.BENGALI -> bnMsg
                AppLanguage.ENGLISH -> enMsg
                AppLanguage.ARABIC -> arMsg
            },
            actionLabel = when (language) {
                AppLanguage.BENGALI -> bnAct
                AppLanguage.ENGLISH -> enAct
                AppLanguage.ARABIC -> arAct
            },
            actionTarget = target
        )

        return when (type) {
            ErrorType.MIC_PERMISSION_DENIED -> p(
                "মাইক্রোফোন অনুমতি দেওয়া হয়নি। ভয়েস ও Wake Word চালাতে মাইক্রোফোন অনুমতি দিন।",
                "Microphone permission is denied. Grant microphone access to use voice and wake word.",
                "تم رفض إذن الميكروفون. امنح إذن الميكروفون لاستخدام الصوت وكلمة التنبيه.",
                "অনুমতি দিন", "Grant Permission", "منح الإذن",
                ErrorActionTarget.OPEN_PERMISSION_DASHBOARD
            )
            ErrorType.MIC_BUSY -> p(
                "মাইক্রোফোন অন্য অ্যাপ ব্যবহার করছে। কল বা রেকর্ডার বন্ধ করে আবার চেষ্টা করুন।",
                "Microphone is busy in another app. Close other audio apps and retry.",
                "الميكروفون مشغول في تطبيق آخر. أغلق التطبيقات الصوتية ثم أعد المحاولة.",
                "আবার চেষ্টা", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.MIC_INIT_FAILED -> p(
                "মাইক্রোফোন চালু করা যায়নি। ডিভাইসের অডিও সিস্টেম পরীক্ষা করে আবার চেষ্টা করুন।",
                "Could not initialize the microphone audio engine. Please retry.",
                "تعذر تهيئة الميكروفون. يرجى إعادة المحاولة.",
                "আবার চেষ্টা", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.WAKE_ENGINE_MISSING -> p(
                "এই ফোনে স্পিচ রিকগনিশন ইঞ্জিন ইনস্টল বা সক্রিয় নেই (Google Speech Services প্রয়োজন)।",
                "Speech recognition engine is not installed or available on this device.",
                "محرك التعرف على الكلام غير مثبت أو غير متاح على هذا الجهاز.",
                "সেটিংস দেখুন", "Go to Settings", "الانتقال للإعدادات",
                ErrorActionTarget.OPEN_LANGUAGE_INPUT_SETTINGS
            )
            ErrorType.WAKE_ENGINE_DISCONNECTED -> p(
                "\"Hello ARIYA\" ইঞ্জিন সংযোগ বিচ্ছিন্ন হয়েছে। আবার যুক্ত করতে Retry চাপুন অথবা Wake Word চালু করুন।",
                "\"Hello ARIYA\" wake engine disconnected. Tap Retry to reconnect.",
                "انقطع اتصال محرك \"Hello ARIYA\". اضغط إعادة المحاولة لإعادة الاتصال.",
                "আবার চেষ্টা (Retry)", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.NETWORK_OFFLINE -> p(
                "ইন্টারনেট সংযোগ নেই। অফলাইনে শুধু স্থানীয় কমান্ড (অ্যাপ খোলা, সময়, সেটিংস, রুটিন) কাজ করবে।",
                "You are offline. Only local commands (open app, time, settings, routines) work without internet.",
                "لا يوجد اتصال بالإنترنت. تعمل الأوامر المحلية فقط (فتح التطبيقات، الوقت، الإعدادات، الروتين).",
                "নেটওয়ার্ক সেটিংস", "Network Settings", "إعدادات الشبكة",
                ErrorActionTarget.OPEN_NETWORK_SETTINGS
            )
            ErrorType.GEMINI_AUTH -> p(
                "AI প্রমাণীকরণ বা App Check যাচাই ব্যর্থ হয়েছে। সংযোগ ও Firebase সেটিংস দেখুন।",
                "AI authentication or App Check verification failed. Check Firebase connection.",
                "فشل التحقق الأمني من الذكاء الاصطناعي أو App Check.",
                "পারমিশন দেখুন", "Check Status", "فحص الحالة",
                ErrorActionTarget.OPEN_PERMISSION_DASHBOARD
            )
            ErrorType.GEMINI_QUOTA -> p(
                "এই মুহূর্তে AI ব্যবহারের সীমা পূর্ণ হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।",
                "AI request quota reached temporarily. Please wait a moment and retry.",
                "تم بلوغ حد طلبات الذكاء الاصطناعي مؤقتًا. يرجى المحاولة بعد قليل.",
                "আবার চেষ্টা", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.GEMINI_TIMEOUT -> p(
                "AI উত্তর আসতে সময় বেশি লেগেছে। নেটওয়ার্ক দেখে আবার চেষ্টা করুন।",
                "AI request timed out. Check your connection and retry.",
                "انتهت مهلة استجابة الذكاء الاصطناعي. تحقق من الشبكة وأعد المحاولة.",
                "আবার চেষ্টা", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.GEMINI_BAD_RESPONSE -> p(
                "AI থেকে সঠিক কমান্ড কাঠামো পাওয়া যায়নি। অনুগ্রহ করে কমান্ডটি স্পষ্ট করে আবার বলুন।",
                "AI returned an invalid command format. Please rephrase your command clearly.",
                "أعاد الذكاء الاصطناعي تنسيق أمر غير صالح. يرجى إعادة صياغة الأمر بوضوح.",
                "আবার চেষ্টা", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.FIREBASE_INIT_FAILED -> p(
                "Firebase শুরু করা যায়নি। অ্যাপ পুনরায় চালু করুন বা সংযোগ পরীক্ষা করুন।",
                "Firebase initialization failed. Restart the app or check configuration.",
                "فشل تهيئة Firebase. أعد تشغيل التطبيق أو تحقق من الإعدادات.",
                "সেটিংস", "Settings", "الإعدادات",
                ErrorActionTarget.OPEN_PERMISSION_DASHBOARD
            )
            ErrorType.PROJECTION_DENIED -> p(
                "স্ক্রিন শেয়ার অনুমতি বাতিল করা হয়েছে। স্ক্রিন বুঝতে চাইলে পুনরায় অনুমতি দিন।",
                "Screen sharing permission was denied. Grant consent when you want screen analysis.",
                "تم رفض إذن مشاركة الشاشة. امنح الموافقة عندما تريد تحليل الشاشة.",
                "স্ক্রিন শেয়ার চালু করুন", "Start Screen Share", "بدء مشاركة الشاشة",
                ErrorActionTarget.START_SCREEN_SHARE
            )
            ErrorType.PROJECTION_STOPPED -> p(
                "স্ক্রিন শেয়ার বন্ধ হয়ে গেছে। স্ক্রিন বিশ্লেষণের জন্য আবার চালু করুন।",
                "Screen sharing has stopped. Start it again to analyze the screen.",
                "توقفت مشاركة الشاشة. أعد تشغيلها لتحليل الشاشة.",
                "আবার চালু করুন", "Restart Share", "إعادة التشغيل",
                ErrorActionTarget.START_SCREEN_SHARE
            )
            ErrorType.SECURE_SCREEN_BLOCKED -> p(
                "এই স্ক্রিনটি সুরক্ষিত (FLAG_SECURE / কালো ফ্রেম)। অটোমেশন ও স্ক্রিন রিডিং নিরাপত্তার জন্য বন্ধ করা হয়েছে।",
                "This screen is protected (FLAG_SECURE / black frame). Capture and automation stopped for security.",
                "هذه الشاشة محمية (FLAG_SECURE). تم إيقاف الالتقاط والأتمتة حفاظًا على الأمان.",
                "সেটিংস / গাইড", "Open Safety Info", "معلومات الأمان",
                ErrorActionTarget.OPEN_PERMISSION_DASHBOARD
            )
            ErrorType.ACCESSIBILITY_DISABLED -> p(
                "ARIYA Accessibility Service চালু নেই। অ্যাডভান্সড স্ক্রিন সহায়তার জন্য সেটিংস থেকে চালু করুন।",
                "ARIYA Accessibility Service is disabled. Enable it in Android Settings for assistive controls.",
                "خدمة إمكانية الوصول ARIYA متوقفة. فعّلها من إعدادات أندرويد.",
                "Accessibility খুলুন", "Go to Settings", "الانتقال للإعدادات",
                ErrorActionTarget.OPEN_ACCESSIBILITY_SETTINGS
            )
            ErrorType.ACCESSIBILITY_ACTION_FAILED -> p(
                "স্ক্রিনের এই বাটন বা লেখার ঘরে কাজ করা যায়নি (অ্যাপ কাস্টম ক্যানভাস হতে পারে)।",
                "Could not perform accessibility action on this element (app may use custom canvas graphics).",
                "تعذر تنفيذ إجراء إمكانية الوصول على هذا العنصر.",
                "আবার চেষ্টা", "Retry", "إعادة المحاولة",
                ErrorActionTarget.RETRY_ACTION
            )
            ErrorType.OVERLAY_PERMISSION_MISSING -> p(
                "ফ্লোটিং বাবল দেখাতে \"Display over other apps\" অনুমতি প্রয়োজন।",
                "Floating bubble requires \"Display over other apps\" permission in Settings.",
                "يتطلب المساعد العائم إذن \"الظهور فوق التطبيقات الأخرى\" في الإعدادات.",
                "ওভারলে সেটিংস", "Go to Settings", "الانتقال للإعدادات",
                ErrorActionTarget.OPEN_OVERLAY_SETTINGS
            )
            ErrorType.FOREGROUND_SERVICE_BLOCKED -> p(
                "Android সিস্টেম ব্যাকগ্রাউন্ড মাইক্রোফোন বা ফোরগ্রাউন্ড সেবা ব্লক করেছে। ব্যাটারি অপ্টিমাইজেশন বন্ধ করুন।",
                "Android blocked background foreground service. Disable battery optimization for ARIYA AI.",
                "حظر النظام خدمة المقدمة في الخلفية. عطّل تحسين البطارية لتطبيق ARIYA AI.",
                "ব্যাটারি সেটিংস", "Battery Settings", "إعدادات البطارية",
                ErrorActionTarget.OPEN_BATTERY_SETTINGS
            )
            ErrorType.TTS_NOT_AVAILABLE -> p(
                "ফোনে বাংলা বা নির্বাচিত ভাষার ভয়েস (TTS) ইঞ্জিন পাওয়া যায়নি।",
                "Text-to-Speech voice engine is not available for the selected language on this phone.",
                "محرك تحويل النص إلى كلام غير متاح للغة المحددة على هذا الهاتف.",
                "TTS সেটিংস", "Language Settings", "إعدادات اللغة",
                ErrorActionTarget.OPEN_LANGUAGE_INPUT_SETTINGS
            )
            ErrorType.STT_LANGUAGE_UNAVAILABLE -> p(
                "এই ফোনে অফলাইন বাংলা স্পিচ প্যাক নেই। Google Speech সেটিংস থেকে বাংলা ভাষা ডাউনলোড করুন।",
                "Speech recognition for the selected language is unavailable; check Google Voice/Offline language packs.",
                "التعرف على الكلام لهذه اللغة غير متاح؛ تحقق من حزم اللغة في إعدادات الإدخال.",
                "ভাষা সেটিংস", "Go to Settings", "الانتقال للإعدادات",
                ErrorActionTarget.OPEN_LANGUAGE_INPUT_SETTINGS
            )
        }
    }
}
