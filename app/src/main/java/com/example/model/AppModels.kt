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

    fun labelFor(uiLanguage: AppLanguage): String = when (uiLanguage) {
        BENGALI -> when (this) {
            BENGALI -> "বাংলা"
            ENGLISH -> "ইংরেজি (English)"
            ARABIC -> "আরবি (العربية)"
        }
        ENGLISH -> when (this) {
            BENGALI -> "Bengali (বাংলা)"
            ENGLISH -> "English"
            ARABIC -> "Arabic (العربية)"
        }
        ARABIC -> when (this) {
            BENGALI -> "البنغالية"
            ENGLISH -> "الإنجليزية"
            ARABIC -> "العربية"
        }
    }

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BENGALI
    }
}

enum class VoicePersona(
    val id: String,
    val englishName: String,
    val bengaliName: String,
    val arabicName: String,
    val subtitleBn: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val pitch: Float,
    val speechRate: Float,
    val stylePrompt: String
) {
    MAYA(
        id = "maya",
        englishName = "Maya",
        bengaliName = "মায়া",
        arabicName = "مايا",
        subtitleBn = "আন্তরিক ও শান্ত কণ্ঠ",
        subtitleEn = "Warm & Calm Companion",
        subtitleAr = "صوت دافئ وهادئ",
        pitch = 1.06f,
        speechRate = 0.95f,
        stylePrompt = "Speak warmly, gently, and reassuringly like a trusted friend."
    ),
    TISHA(
        id = "tisha",
        englishName = "Tisha",
        bengaliName = "তিশা",
        arabicName = "تيشا",
        subtitleBn = "প্রাণবন্ত ও দ্রুত সহায়ক",
        subtitleEn = "Bright & Energetic Helper",
        subtitleAr = "مساعدة حيوية وسريعة",
        pitch = 1.14f,
        speechRate = 1.04f,
        stylePrompt = "Be upbeat, clear, concise, and encouraging."
    ),
    AYESHA(
        id = "ayesha",
        englishName = "Ayesha",
        bengaliName = "আয়েশা",
        arabicName = "عائشة",
        subtitleBn = "মার্জিত ও প্রজ্ঞাময়ী",
        subtitleEn = "Thoughtful & Polite Guide",
        subtitleAr = "مرشدة مهذبة وحكيمة",
        pitch = 0.96f,
        speechRate = 0.92f,
        stylePrompt = "Be respectful, measured, articulate, and calm."
    ),
    TANIA(
        id = "tania",
        englishName = "Tania",
        bengaliName = "তানিয়া",
        arabicName = "تانيا",
        subtitleBn = "স্মার্ট ও পেশাদার",
        subtitleEn = "Crisp & Professional",
        subtitleAr = "ذكية ومهنية",
        pitch = 1.02f,
        speechRate = 1.0f,
        stylePrompt = "Be focused, structured, practical, and respectful."
    );

    fun displayName(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> bengaliName
        AppLanguage.ENGLISH -> englishName
        AppLanguage.ARABIC -> arabicName
    }

    fun subtitle(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> subtitleBn
        AppLanguage.ENGLISH -> subtitleEn
        AppLanguage.ARABIC -> subtitleAr
    }

    companion object {
        fun fromId(id: String): VoicePersona =
            entries.firstOrNull { it.id == id } ?: MAYA
    }
}

enum class AppThemeMode(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val labelAr: String
) {
    FUTURISTIC_NAVY("navy", "Futuristic Navy", "ফিউচারিস্টিক নেভি", "الأزرق الداكن المستقبلي"),
    CYBER_CYAN("cyan", "Midnight Cyan", "মিডনাইট সায়ান", "سماوي منتصف الليل"),
    DAYLIGHT_CLEAN("light", "Clean Daylight", "পরিচ্ছন্ন লাইট", "الوضع النهاري الصافي");

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.ARABIC -> labelAr
    }

    companion object {
        fun fromId(id: String): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: FUTURISTIC_NAVY
    }
}

enum class ControlMode(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val labelAr: String
) {
    BASIC("basic", "বেসিক মোড (নিরাপদ লঞ্চার)", "Basic Mode (Safe Intents)", "الوضع الأساسي (فتح آمن)"),
    ADVANCED("advanced", "অ্যাডভান্সড মোড (স্ক্রিন ও অ্যাসিস্টিভ)", "Advanced Mode (Screen & Assistive)", "الوضع المتقدم (الشاشة والمساعدة)");

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.ARABIC -> labelAr
    }

    companion object {
        fun fromId(id: String): ControlMode =
            entries.firstOrNull { it.id == id } ?: BASIC
    }
}

enum class AiModelProfile(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val titleAr: String,
    val subtitleBn: String,
    val subtitleEn: String,
    val subtitleAr: String
) {
    BALANCED(
        id = "balanced",
        titleEn = "Gemini 4 Hydrogen (Balanced)",
        titleBn = "ব্যালেন্সড প্রো (Gemini 4 Hydrogen)",
        titleAr = "متوازن احترافي (Gemini 4 Hydrogen)",
        subtitleBn = "গভীর যুক্তি, বাংলা অনুবাদ ও নিখুঁত উত্তরের জন্য সেরা",
        subtitleEn = "Best for reasoning, multilingual translation & accuracy",
        subtitleAr = "الأفضل للاستدلال العميق والترجمة الدقيقة"
    ),
    FAST(
        id = "fast",
        titleEn = "Gemini 3.5 Flash Lite (Fast)",
        titleBn = "ফাস্ট লাইট (Gemini 3.5 Flash Lite)",
        titleAr = "سريع وخفيف (Gemini 3.5 Flash Lite)",
        subtitleBn = "দ্রুত কমান্ড, চ্যাট ও কম সময়ে উত্তরের জন্য সেরা",
        subtitleEn = "Best for instant voice commands & quick replies",
        subtitleAr = "الأفضل للأوامر السريعة والدردشة الفورية"
    );

    fun title(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> titleBn
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.ARABIC -> titleAr
    }

    fun subtitle(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> subtitleBn
        AppLanguage.ENGLISH -> subtitleEn
        AppLanguage.ARABIC -> subtitleAr
    }

    companion object {
        fun fromId(id: String): AiModelProfile =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ContentTypeOption(
    val id: String,
    val labelBn: String,
    val labelEn: String,
    val labelAr: String
) {
    FACEBOOK_POST("facebook_post", "ফেসবুক পোস্ট ও হ্যাশট্যাগ", "Facebook Post & Hashtags", "منشور فيسبوك ووسوم"),
    INSTAGRAM_CAPTION("instagram_caption", "ইনস্টাগ্রাম ক্যাপশন", "Instagram Caption", "تسمية توضيحية لإنستغرام"),
    REEL_CAPTION("reel_caption", "রিলস ক্যাপশন ও হুক", "Reel Caption & Hook", "وصف ريلز وخطاف جذب"),
    SOCIAL_CAPTION("social_caption", "সোশ্যাল ক্যাপশন ও হ্যাশট্যাগ", "Social Caption & Hashtags", "تسمية اجتماعية ووسوم"),
    WHATSAPP_MSG("whatsapp_msg", "হোয়াটসঅ্যাপ বার্তা", "WhatsApp Message", "رسالة واتساب"),
    PROFESSIONAL_MSG("professional_msg", "অফিশিয়াল / পেশাদার মেসেজ", "Professional Message", "رسالة مهنية رسمية"),
    ARABIC_EXPLANATION("arabic_explanation", "আরবি-বাংলা ব্যাখ্যা", "Arabic-Bengali Explanation", "شرح عربي وبنغالي"),
    SUMMARY("summary", "সংক্ষিপ্ত সারসংক্ষেপ", "Concise Summary", "ملخص موجز"),
    DESCRIPTION("description", "প্রোডাক্ট বা ভিডিও বিবরণ", "Video / Item Description", "وصف فيديو أو منتج"),
    REWRITE("rewrite", "সুন্দর করে পুনর্লিখন", "Rewrite & Polish", "إعادة صياغة احترافية"),
    CREATIVE("creative", "সৃজনশীল লেখা / শুভেচ্ছা", "Creative Writing", "كتابة إبداعية");

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.ARABIC -> labelAr
    }
}

enum class ContentToneOption(
    val labelBn: String,
    val labelEn: String,
    val labelAr: String,
    val directiveEn: String
) {
    FRIENDLY("বন্ধুত্বপূর্ণ ও আন্তরিক", "Friendly & Warm", "ودود ودافئ", "warm, friendly, and conversational"),
    PROFESSIONAL("মার্জিত ও পেশাদার", "Polite & Professional", "مهذب ومهني", "polite, formal, and professional"),
    INSPIRING("আকর্ষণীয় ও অনুপ্রেরণামূলক", "Engaging & Inspiring", "جذاب وملهم", "engaging, inspiring, and creative"),
    CRISP("সংক্ষিপ্ত ও সরাসরি", "Crisp & Direct", "موجز ومباشر", "concise, direct, and clear");

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.ARABIC -> labelAr
    }
}

enum class ContentLengthOption(
    val labelBn: String,
    val labelEn: String,
    val labelAr: String,
    val directiveEn: String
) {
    SHORT("ছোট (২-৩ লাইন)", "Short (2-3 lines)", "قصير (٢-٣ أسطر)", "short (2-3 crisp lines)"),
    MEDIUM("মাঝারি (১-২ অনুচ্ছেদ)", "Medium (1-2 paragraphs)", "متوسط (١-٢ فقرات)", "medium (1-2 clear paragraphs)"),
    DETAILED("বিস্তারিত", "Detailed", "مفصل", "detailed and well-structured");

    fun label(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.ARABIC -> labelAr
    }
}

enum class CommandIntentType {
    OPEN_APP,
    OPEN_SETTINGS,
    MAKE_CALL,
    PREPARE_MESSAGE,
    CREATE_FACEBOOK_POST,
    CREATE_INSTAGRAM_REEL,
    MULTI_APP_WORKFLOW,
    SCREEN_ANALYSIS,
    SCREEN_CLICK,
    SCREEN_SCROLL,
    TEXT_ENTRY,
    CAMERA_ACTION,
    TRANSLATION,
    GAME_ASSISTANT,
    GENERAL_CHAT,
    UNKNOWN_COMMAND;

    companion object {
        fun fromString(raw: String): CommandIntentType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: UNKNOWN_COMMAND
    }
}

enum class GameVoiceAction {
    OPEN_HUB,
    START_GAME_MODE,
    STOP_GAME_MODE,
    WHAT_TO_DO,
    EXPLAIN_SCREEN,
    SHOW_SETTINGS;

    companion object {
        fun fromRaw(raw: String): GameVoiceAction =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: OPEN_HUB
    }
}

data class InstalledGameApp(
    val label: String,
    val packageName: String,
    val isManualEntry: Boolean = false
)

enum class WorkflowStepStatus {
    PENDING,
    RUNNING,
    WAITING_FOR_USER,
    COMPLETED,
    FAILED
}

data class WorkflowStepState(
    val stepIndex: Int,
    val title: String,
    val detail: String = "",
    val status: WorkflowStepStatus = WorkflowStepStatus.PENDING
)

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
    val titleAr: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val requiresSensitivePermission: String? = null
) {
    CHAT_AI(
        "chat_ai",
        "Chat AI", "চ্যাট AI", "الدردشة الذكية",
        "বাংলা, ইংরেজি ও আরবিতে স্মার্ট কথোপকথন",
        "Natural multi-language AI chat",
        "محادثة ذكية بالبنغالية والإنجليزية والعربية"
    ),
    VOICE_AI(
        "voice_ai",
        "Voice AI", "ভয়েস AI", "المساعد الصوتي",
        "ভয়েসে কথা বলুন ও কমান্ড দিন (মায়া/তিশা/আয়েশা/তানিয়া)",
        "Hands-free speech commands, wake word & personas",
        "أوامر صوتية وكلمة تنبيه وشخصيات متعددة",
        "RECORD_AUDIO"
    ),
    CONTENT_GENERATOR(
        "content_generator",
        "Content Studio", "কনটেন্ট স্টুডিও", "استوديو المحتوى",
        "ফেসবুক পোস্ট, ইনস্টাগ্রাম রিলস, হ্যাশট্যাগ ও মেসেজ তৈরি",
        "Facebook posts, Instagram Reels, captions & hashtags",
        "منشورات فيسبوك وريلز إنستغرام ورسائل ذكية"
    ),
    MULTI_APP_WORKFLOW(
        "multi_app_workflow",
        "Multi-App Workflow", "মাল্টি-অ্যাপ ওয়ার্কফ্লো", "سير العمل بين التطبيقات",
        "গ্যালারি/ভিডিও বাছাই → ক্যাপশন তৈরি → Facebook/Instagram/WhatsApp",
        "Gallery/video → AI caption → Facebook, Instagram & WhatsApp",
        "اختيار الوسائط ← كتابة الوصف ← فيسبوك وإنستغرام وواتساب"
    ),
    CUSTOM_SHORTCUTS(
        "custom_shortcuts",
        "Shortcuts & Macros", "কাস্টম শর্টকাট", "الاختصارات المخصصة",
        "নিজের শর্টকাট কমান্ড তৈরি ও এক ট্যাপে চালানো",
        "Create, toggle & run custom shortcuts",
        "إنشاء وتشغيل اختصارات الأوامر بلمسة واحدة"
    ),
    FLOATING_BUBBLE(
        "floating_bubble",
        "Floating Assistant", "ফ্লোটিং বাবল", "المساعد العائم",
        "অন্য অ্যাপের ওপর ছোট ভাসমান শর্টকাট প্যানেল",
        "Optional movable assistant overlay",
        "لوحة مساعدة عائمة قابلة للتحريك فوق التطبيقات",
        "SYSTEM_ALERT_WINDOW"
    ),
    MOBILE_CONTROL(
        "mobile_control",
        "Mobile Control", "মোবাইল কন্ট্রোল", "التحكم بالجوال",
        "অ্যাপ, সেটিংস, কল ও সোশ্যাল অটোমেশন কমান্ড",
        "App launcher, Call, WhatsApp & social adapters",
        "فتح التطبيقات والاتصال وإعدادات النظام",
        "READ_CONTACTS"
    ),
    SCREEN_INTELLIGENCE(
        "screen_intelligence",
        "Screen Control", "স্ক্রিন ইন্টেলিজেন্স", "التحكم بالشاشة",
        "স্ক্রিন বিশ্লেষণ, আরবি অনুবাদ ও অনুমোদিত অ্যাকশন",
        "MediaProjection vision & assistive controls",
        "تحليل الشاشة والترجمة والتحكم المساعد",
        "MEDIA_PROJECTION"
    ),
    TRANSLATION_AI(
        "translation_ai",
        "Translation AI", "আরবি-বাংলা অনুবাদক", "المترجم الذكي",
        "সৌদি কর্মক্ষেত্র ও দৈনন্দিন আরবি-বাংলা অনুবাদ",
        "Arabic ↔ Bengali + pronunciation & Saudi tips",
        "ترجمة عربية بنغالية مع النطق ونصائح العمل"
    ),
    CAMERA_AI(
        "camera_ai",
        "Camera AI", "ক্যামেরা AI", "كاميرا الرؤية الذكية",
        "লাইভ ক্যামেরা, ছবি তোলা বা গ্যালারি থেকে ব্যাখ্যা",
        "Live CameraX vision, capture & gallery explanation",
        "رؤية مباشرة بالكاميرا أو تحليل الصور",
        "CAMERA"
    ),
    PERMISSION_DASHBOARD(
        "permission_dashboard",
        "Permission Dashboard", "পারমিশন ড্যাশবোর্ড", "لوحة الأذونات",
        "মাইক, ক্যামেরা, ওভারলে, স্ক্রিন ও অ্যাক্সেসিবিলিটি নিয়ন্ত্রণ",
        "Manage permissions, wake word & emergency stop",
        "إدارة الأذونات وكلمة التنبيه والإيقاف الطارئ"
    ),
    MEMORY(
        "memory",
        "Memory", "মেমোরি সিস্টেম", "نظام الذاكرة",
        "গুরুত্বপূর্ণ তথ্য ও রুটিন নিরাপদে সংরক্ষণ",
        "Private long-term preferences & routines",
        "حفظ التفضيلات والروتين اليومي بأمان"
    ),
    DAILY_PLANNER(
        "daily_planner",
        "Daily Planner", "দৈনন্দিন ও নামাজ সূচি", "المخطط اليومي والصلاة",
        "কাজ, রিমাইন্ডার তালিকা ও নামাজের সময়",
        "Tasks, schedule & city prayer times",
        "المهام والجدول اليومي ومواقيت الصلاة"
    ),
    LEARNING_TUTOR(
        "learning_tutor",
        "Learning Tutor", "লার্নিং টিউটর", "المعلم الذكي",
        "সহজ ভাষায় যেকোনো বিষয় শিখুন ও কুইজ দিন",
        "Step-by-step tutor & practice quizzes",
        "تعلّم أي موضوع خطوة بخطوة مع اختبارات"
    ),
    JOB_ASSISTANT(
        "job_assistant",
        "Job Assistant", "চাকরি সহায়ক", "مساعد الوظائف",
        "সিভি, ইন্টারভিউ ও কর্মক্ষেত্র প্রস্তুতি",
        "CV, interview prep & workplace guidance",
        "السيرة الذاتية والمقابلات وتوجيهات العمل"
    ),
    EXPENSE_MANAGER(
        "expense_manager",
        "Expense Manager", "খরচ ব্যবস্থাপক", "إدارة المصاريف",
        "দৈনিক আয়-ব্যয় হিসাব ও AI পরামর্শ",
        "Track daily expenses & get AI insights",
        "تتبع المصاريف اليومية ونصائح الميزانية"
    ),
    TRAVEL_ASSISTANT(
        "travel_assistant",
        "Travel Assistant", "ভ্রমণ সহায়ক", "مساعد السفر",
        "ভ্রমণ পরিকল্পনা, প্যাকিং ও দরকারি বাক্য",
        "Itineraries, checklists & travel phrases",
        "خطط السفر وقوائم التحضير والعبارات المهمة"
    ),
    SMART_WRITER(
        "smart_writer",
        "Smart Message Writer", "স্মার্ট মেসেজ লেখক", "كاتب الرسائل الذكي",
        "পেশাদার বা সৌজন্যমূলক মেসেজ লিখে নিন",
        "Craft polite messages in BN / EN / AR",
        "صياغة رسائل مهذبة بالبنغالية والإنجليزية والعربية"
    ),
    SECURITY_MANAGER(
        "security_manager",
        "Security Manager", "সিকিউরিটি ও প্রাইভেসি", "مدير الأمان والخصوصية",
        "অ্যাপ লক, অডিট লগ ও ডেটা নিয়ন্ত্রণ",
        "App lock, security logs & data wipe",
        "قفل التطبيق وسجل الأمان والتحكم بالبيانات"
    ),
    PLUGIN_MANAGER(
        "plugin_manager",
        "Plugin Manager", "প্লাগইন স্টোর", "إدارة الإضافات",
        "নিরাপদ মডিউল চালু/বন্ধ ও অনুমতি নিয়ন্ত্রণ",
        "Enable/disable modules & permissions",
        "تفعيل أو إيقاف الوحدات والتحكم بالأذونات"
    ),
    GAME_ASSISTANT(
        "game_assistant",
        "Game Assistant", "গেম অ্যাসিস্ট্যান্ট", "مساعد الألعاب",
        "যেকোনো গেমে স্ক্রিন বুঝে ভয়েস গাইড, সেটিংস ও নিরাপদ সাহায্য",
        "Universal game screen guide, voice tips & safe controls",
        "مرشد الألعاب الشامل للشاشة والأوامر الصوتية والمساعدة الآمنة"
    ),
    TRADING_GUARD(
        "trading_guard",
        "Trading Guard", "ট্রেডিং গার্ড (শিক্ষামূলক)", "حارس التداول (تعليمي)",
        "Quotex Real Market রিস্ক ডিসিপ্লিন ও অনুশীলন",
        "Educational practice & strict risk limits",
        "تدريب تعليمي وإدارة صارمة للمخاطر"
    );

    fun title(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> titleBn
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.ARABIC -> titleAr
    }

    fun description(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> descriptionBn
        AppLanguage.ENGLISH -> descriptionEn
        AppLanguage.ARABIC -> descriptionAr
    }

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
) {
    fun localizedName(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> nameBn
        AppLanguage.ENGLISH -> nameEn
        AppLanguage.ARABIC -> when (id) {
            "dhaka" -> "دكا"
            "chattogram" -> "تشاتوغرام"
            "sylhet" -> "سيلهيت"
            "rajshahi" -> "راجشاهي"
            "riyadh" -> "الرياض"
            "jeddah" -> "جدة"
            "makkah" -> "مكة المكرمة"
            "madinah" -> "المدينة المنورة"
            "dubai" -> "دبي"
            "london" -> "لندن"
            else -> nameEn
        }
    }
}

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
) {
    fun nextPrayerName(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> nextPrayerNameBn
        AppLanguage.ENGLISH -> nextPrayerNameEn
        AppLanguage.ARABIC -> when (nextPrayerNameEn) {
            "Fajr" -> "الفجر"
            "Dhuhr" -> "الظهر"
            "Asr" -> "العصر"
            "Maghrib" -> "المغرب"
            "Isha" -> "العشاء"
            else -> nextPrayerNameEn
        }
    }
}

data class AriyaPluginSpec(
    val moduleId: AriyaModuleId,
    val declaredPermissions: List<String>,
    val capabilitySummaryBn: String,
    val capabilitySummaryEn: String,
    val isCoreAlwaysOn: Boolean = false
) {
    fun summary(language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> capabilitySummaryBn
        AppLanguage.ENGLISH -> capabilitySummaryEn
        AppLanguage.ARABIC -> moduleId.descriptionAr
    }
}
