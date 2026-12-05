package com.example.model

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val bcp47Tag: String
) {
    BENGALI("bn", "বাংলা", "Bengali", "bn-BD"),
    ENGLISH("en", "English", "English", "en-US"),
    ARABIC("ar", "العربية", "Arabic", "ar-SA");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BENGALI
    }
}

enum class VoicePersona(
    val id: String,
    val englishName: String,
    val bengaliName: String,
    val subtitleBn: String,
    val subtitleEn: String,
    val pitch: Float,
    val speechRate: Float,
    val stylePrompt: String
) {
    MAYA(
        id = "maya",
        englishName = "Maya",
        bengaliName = "মায়া",
        subtitleBn = "আন্তরিক ও শান্ত কণ্ঠ",
        subtitleEn = "Warm & Calm Companion",
        pitch = 1.06f,
        speechRate = 0.95f,
        stylePrompt = "Speak warmly, gently, and reassuringly like a trusted friend."
    ),
    TISHA(
        id = "tisha",
        englishName = "Tisha",
        bengaliName = "তিশা",
        subtitleBn = "প্রাণবন্ত ও দ্রুত সহায়ক",
        subtitleEn = "Bright & Energetic Helper",
        pitch = 1.14f,
        speechRate = 1.04f,
        stylePrompt = "Be upbeat, clear, concise, and encouraging."
    ),
    AYESHA(
        id = "ayesha",
        englishName = "Ayesha",
        bengaliName = "আয়েশা",
        subtitleBn = "মার্জিত ও প্রজ্ঞাময়ী",
        subtitleEn = "Thoughtful & Polite Guide",
        pitch = 0.96f,
        speechRate = 0.92f,
        stylePrompt = "Be respectful, measured, articulate, and calm."
    ),
    TANIA(
        id = "tania",
        englishName = "Tania",
        bengaliName = "তানিয়া",
        subtitleBn = "স্মার্ট ও পেশাদার",
        subtitleEn = "Crisp & Professional",
        pitch = 1.02f,
        speechRate = 1.0f,
        stylePrompt = "Be focused, structured, practical, and respectful."
    );

    companion object {
        fun fromId(id: String): VoicePersona =
            entries.firstOrNull { it.id == id } ?: MAYA
    }
}

enum class AppThemeMode(val id: String, val labelEn: String, val labelBn: String) {
    FUTURISTIC_NAVY("navy", "Futuristic Navy", "ফিউচারিস্টিক নেভি"),
    CYBER_CYAN("cyan", "Midnight Cyan", "মিডনাইট সায়ান"),
    DAYLIGHT_CLEAN("light", "Clean Daylight", "পরিচ্ছন্ন লাইট");

    companion object {
        fun fromId(id: String): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: FUTURISTIC_NAVY
    }
}

enum class ControlMode(val id: String, val labelBn: String, val labelEn: String) {
    BASIC("basic", "বেসিক মোড (নিরাপদ লঞ্চার)", "Basic Mode (Safe Intents)"),
    ADVANCED("advanced", "অ্যাডভান্সড মোড (স্ক্রিন ও অ্যাসিস্টিভ)", "Advanced Mode (Screen & Assistive)");

    companion object {
        fun fromId(id: String): ControlMode =
            entries.firstOrNull { it.id == id } ?: BASIC
    }
}

enum class AiModelProfile(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val subtitleBn: String
) {
    BALANCED(
        id = "balanced",
        titleEn = "Gemini 4 Hydrogen (Balanced)",
        titleBn = "ব্যালেন্সড প্রো (Gemini 4 Hydrogen)",
        subtitleBn = "গভীর যুক্তি, বাংলা অনুবাদ ও নিখুঁত উত্তরের জন্য সেরা"
    ),
    FAST(
        id = "fast",
        titleEn = "Gemini 3.5 Flash Lite (Fast)",
        titleBn = "ফাস্ট লাইট (Gemini 3.5 Flash Lite)",
        subtitleBn = "দ্রুত কমান্ড, চ্যাট ও কম সময়ে উত্তরের জন্য সেরা"
    );

    companion object {
        fun fromId(id: String): AiModelProfile =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ContentTypeOption(val id: String, val labelBn: String, val labelEn: String) {
    SOCIAL_CAPTION("social_caption", "সোশ্যাল ক্যাপশন ও হ্যাশট্যাগ", "Social Caption & Hashtags"),
    WHATSAPP_MSG("whatsapp_msg", "হোয়াটসঅ্যাপ বার্তা", "WhatsApp Message"),
    PROFESSIONAL_MSG("professional_msg", "অফিশিয়াল / পেশাদার মেসেজ", "Professional Message"),
    ARABIC_EXPLANATION("arabic_explanation", "আরবি-বাংলা ব্যাখ্যা", "Arabic-Bengali Explanation"),
    SUMMARY("summary", "সংক্ষিপ্ত সারসংক্ষেপ", "Concise Summary"),
    DESCRIPTION("description", "প্রোডাক্ট বা ভিডিও বিবরণ", "Video / Item Description"),
    REWRITE("rewrite", "সুন্দর করে পুনর্লিখন", "Rewrite & Polish"),
    CREATIVE("creative", "সৃজনশীল লেখা / শুভেচ্ছা", "Creative Writing");
}

enum class ContentToneOption(val labelBn: String, val directiveEn: String) {
    FRIENDLY("বন্ধুত্বপূর্ণ ও আন্তরিক", "warm, friendly, and conversational"),
    PROFESSIONAL("মার্জিত ও পেশাদার", "polite, formal, and professional"),
    INSPIRING("আকর্ষণীয় ও অনুপ্রেরণামূলক", "engaging, inspiring, and creative"),
    CRISP("সংক্ষিপ্ত ও সরাসরি", "concise, direct, and clear");
}

enum class ContentLengthOption(val labelBn: String, val directiveEn: String) {
    SHORT("ছোট (২-৩ লাইন)", "short (2-3 crisp lines)"),
    MEDIUM("মাঝারি (১-২ অনুচ্ছেদ)", "medium (1-2 clear paragraphs)"),
    DETAILED("বিস্তারিত", "detailed and well-structured");
}

enum class CommandIntentType {
    OPEN_APP,
    OPEN_SETTINGS,
    MAKE_CALL,
    PREPARE_MESSAGE,
    SCREEN_ANALYSIS,
    SCREEN_CLICK,
    SCREEN_SCROLL,
    TEXT_ENTRY,
    CAMERA_ACTION,
    TRANSLATION,
    GENERAL_CHAT,
    UNKNOWN_COMMAND;

    companion object {
        fun fromString(raw: String): CommandIntentType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: UNKNOWN_COMMAND
    }
}

data class AriyaCommandIntent(
    val intentType: CommandIntentType,
    val targetName: String = "",
    val messageBody: String = "",
    val direction: String = "",
    val rawCommand: String = "",
    val requiresConfirmation: Boolean = false,
    val summaryBn: String = ""
)

data class ContactCandidate(
    val name: String,
    val phoneNumber: String
)

data class InstalledAppEntry(
    val label: String,
    val packageName: String
)

data class AccessibleUiNodeInfo(
    val label: String,
    val viewId: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val className: String
)

enum class AriyaModuleId(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val requiresSensitivePermission: String? = null
) {
    CHAT_AI("chat_ai", "Chat AI", "চ্যাট AI", "বাংলা, ইংরেজি ও আরবিতে স্মার্ট কথোপকথন", "Natural multi-language AI chat"),
    VOICE_AI("voice_ai", "Voice AI", "ভয়েস AI", "ভয়েসে কথা বলুন ও কমান্ড দিন (মায়া/তিশা/আয়েশা/তানিয়া)", "Hands-free speech commands & personas", "RECORD_AUDIO"),
    CONTENT_GENERATOR("content_generator", "Content Studio", "কনটেন্ট জেনারেটর", "ক্যাপশন, হ্যাশট্যাগ, মেসেজ, সারসংক্ষেপ ও পুনর্লিখন", "Captions, hashtags, messages & rewriting"),
    MULTI_APP_WORKFLOW("multi_app_workflow", "Multi-App Workflow", "মাল্টি-অ্যাপ ওয়ার্কফ্লো", "গ্যালারি/ভিডিও বাছাই → ক্যাপশন তৈরি → অ্যাপে প্রস্তুত", "Step-by-step cross-app guided workflows"),
    CUSTOM_SHORTCUTS("custom_shortcuts", "Shortcuts & Macros", "কাস্টম শর্টকাট", "নিজের শর্টকাট কমান্ড তৈরি ও এক ট্যাপে চালানো", "Create, toggle & run custom shortcuts"),
    FLOATING_BUBBLE("floating_bubble", "Floating Assistant", "ফ্লোটিং বাবল", "অন্য অ্যাপের ওপর ছোট ভাসমান শর্টকাট প্যানেল", "Optional movable assistant overlay", "SYSTEM_ALERT_WINDOW"),
    MOBILE_CONTROL("mobile_control", "Mobile Control", "মোবাইল কন্ট্রোল", "অ্যাপ, সেটিংস, কল ও হোয়াটসঅ্যাপ কমান্ড", "App launcher, Call & WhatsApp assistant"),
    SCREEN_INTELLIGENCE("screen_intelligence", "Screen Control", "স্ক্রিন ইন্টেলিজেন্স", "স্ক্রিন বিশ্লেষণ, আরবি অনুবাদ ও অনুমোদিত অ্যাকশন", "MediaProjection vision & assistive controls", "MEDIA_PROJECTION"),
    TRANSLATION_AI("translation_ai", "Translation AI", "আরবি-বাংলা অনুবাদক", "সৌদি কর্মক্ষেত্র ও দৈনন্দিন আরবি-বাংলা অনুবাদ", "Arabic ↔ Bengali + pronunciation & Saudi tips"),
    CAMERA_AI("camera_ai", "Camera AI", "ক্যামেরা AI", "ছবি তুলে বা গ্যালারি থেকে বাংলায় ব্যাখ্যা জানুন", "Capture or pick photo for Bengali explanation", "CAMERA"),
    PERMISSION_DASHBOARD("permission_dashboard", "Permission Dashboard", "পারমিশন ড্যাশবোর্ড", "মাইক, ক্যামেরা, ওভারলে, স্ক্রিন ও অ্যাক্সেসিবিলিটি নিয়ন্ত্রণ", "Manage permissions & emergency stop"),
    MEMORY("memory", "Memory", "মেমোরি সিস্টেম", "গুরুত্বপূর্ণ তথ্য ও রুটিন নিরাপদে সংরক্ষণ", "Private long-term preferences & routines"),
    DAILY_PLANNER("daily_planner", "Daily Planner", "দৈনন্দিন ও নামাজ সূচি", "কাজ, রিমাইন্ডার তালিকা ও নামাজের সময়", "Tasks, schedule & city prayer times"),
    LEARNING_TUTOR("learning_tutor", "Learning Tutor", "লার্নিং টিউটর", "সহজ ভাষায় যেকোনো বিষয় শিখুন ও কুইজ দিন", "Step-by-step tutor & practice quizzes"),
    JOB_ASSISTANT("job_assistant", "Job Assistant", "চাকরি সহায়ক", "সিভি, ইন্টারভিউ ও কর্মক্ষেত্র প্রস্তুতি", "CV, interview prep & workplace guidance"),
    EXPENSE_MANAGER("expense_manager", "Expense Manager", "খরচ ব্যবস্থাপক", "দৈনিক আয়-ব্যয় হিসাব ও AI পরামর্শ", "Track daily expenses & get AI insights"),
    TRAVEL_ASSISTANT("travel_assistant", "Travel Assistant", "ভ্রমণ সহায়ক", "ভ্রমণ পরিকল্পনা, প্যাকিং ও দরকারি বাক্য", "Itineraries, checklists & travel phrases"),
    SMART_WRITER("smart_writer", "Smart Message Writer", "স্মার্ট মেসেজ লেখক", "পেশাদার বা সৌজন্যমূলক মেসেজ লিখে নিন", "Craft polite messages in BN / EN / AR"),
    SECURITY_MANAGER("security_manager", "Security Manager", "সিকিউরিটি ও প্রাইভেসি", "অ্যাপ লক, অডিট লগ ও ডেটা নিয়ন্ত্রণ", "App lock, security logs & data wipe"),
    PLUGIN_MANAGER("plugin_manager", "Plugin Manager", "প্লাগইন স্টোর", "নিরাপদ মডিউল চালু/বন্ধ ও অনুমতি নিয়ন্ত্রণ", "Enable/disable modules & permissions"),
    TRADING_GUARD("trading_guard", "Trading Guard", "ট্রেডিং গার্ড (শিক্ষামূলক)", "Quotex Real Market রিস্ক ডিসিপ্লিন ও অনুশীলন", "Educational practice & strict risk limits");

    companion object {
        fun fromId(id: String): AriyaModuleId =
            entries.firstOrNull { it.id == id } ?: CHAT_AI
    }
}

data class TranslationResult(
    val originalText: String,
    val translatedText: String,
    val bengaliPronunciation: String,
    val simpleExplanation: String,
    val saudiContextNote: String
)

data class CityLocation(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneOffsetHours: Double
)

data class PrayerTimesSummary(
    val city: CityLocation,
    val dateLabel: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
    val nextPrayerNameBn: String,
    val nextPrayerNameEn: String,
    val nextPrayerTime: String
)

data class AriyaPluginSpec(
    val moduleId: AriyaModuleId,
    val declaredPermissions: List<String>,
    val capabilitySummaryBn: String,
    val capabilitySummaryEn: String,
    val isCoreAlwaysOn: Boolean = false
)
