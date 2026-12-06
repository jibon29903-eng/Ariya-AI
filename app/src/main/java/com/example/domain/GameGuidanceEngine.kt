package com.example.domain

import android.content.Context
import com.example.domain.model.GameGuidance
import com.example.domain.model.GameGuidanceIntent
import com.example.domain.model.GamePermittedAction
import com.example.domain.model.GameVisualGuide
import com.example.domain.model.ScreenSummary
import com.example.model.AppLanguage

/**
 * Universal Game Guidance & Screen Orchestrator (V6.1).
 * Strictly compliant with safety & fair-play policies:
 * - Zero anti-cheat bypass, zero memory/code injection, zero canvas drag-drop.
 * - Honest refusal for FLAG_SECURE protected screens with description request.
 * - Real layout & decoration advice for farm/city games with explicit manual-placement notice.
 * - Strict Unicode-based language detection (BN/EN/AR) without mixing languages.
 */
class GameGuidanceEngine(private val context: Context? = null) {

    private val bengaliRange = Regex("[\\u0980-\\u09FF]")
    private val arabicRange = Regex("[\\u0600-\\u06FF]")

    fun detectLanguage(text: String, fallback: AppLanguage = AppLanguage.ENGLISH): AppLanguage {
        val clean = text.trim()
        if (clean.isEmpty()) return fallback
        return when {
            bengaliRange.containsMatchIn(clean) -> AppLanguage.BENGALI
            arabicRange.containsMatchIn(clean) -> AppLanguage.ARABIC
            else -> AppLanguage.ENGLISH
        }
    }

    fun process(
        command: String,
        screen: ScreenSummary = ScreenSummary(),
        forcedLanguage: AppLanguage? = null
    ): GameGuidance {
        val clean = command.trim()
        val lang = forcedLanguage ?: detectLanguage(clean)
        val lower = clean.lowercase()

        val intent = classifyIntent(clean, lower)
        return buildGuidance(intent, screen, lang, clean)
    }

    fun process(
        screen: ScreenSummary,
        command: String,
        forcedLanguage: AppLanguage? = null
    ): GameGuidance = process(command, screen, forcedLanguage)

    private fun classifyIntent(clean: String, lower: String): GameGuidanceIntent {
        if (clean.isEmpty()) return GameGuidanceIntent.UNKNOWN

        // 1. START_GAME_MODE
        val isStartGameMode = ("game mode" in lower && ("start" in lower || "on" in lower || "enable" in lower || "run" in lower || "launch" in lower)) ||
            (("গেম মোড" in clean || "গেমমোড" in clean) && ("চালু" in clean || "শুরু" in clean || "অন" in clean)) ||
            ("وضع الألعاب" in clean && ("شغل" in clean || "تفعيل" in clean || "ابدأ" in clean || "تشغيل" in clean))
        if (isStartGameMode) return GameGuidanceIntent.START_GAME_MODE

        // 2. STOP_GAME_MODE
        val isStopGameMode = ("game mode" in lower && ("stop" in lower || "off" in lower || "disable" in lower || "end" in lower || "pause" in lower)) ||
            (("গেম মোড" in clean || "গেমমোড" in clean) && ("বন্ধ" in clean || "থামাও" in clean || "অফ" in clean)) ||
            ("وضع الألعاب" in clean && ("أوقف" in clean || "إيقاف" in clean || "تعطيل" in clean || "إنهاء" in clean))
        if (isStopGameMode) return GameGuidanceIntent.STOP_GAME_MODE

        // 3. LAYOUT_TIPS (Farm, City, decoration, placement)
        val isLayoutTips = ("layout" in lower || "decorate" in lower || "decoration" in lower || "placement" in lower || "arrange" in lower || "farm city" in lower) ||
            ("লেআউট" in clean || "সাজাবো" in clean || "সাজানো" in clean || "ডেকোরেশন" in clean || "বিল্ডিং" in clean || "ফার্ম সিটি" in clean || "শহর সাজা" in clean || "ঘরবাড়ি সাজা" in clean) ||
            ("تصميم" in clean || "تزيين" in clean || "ترتيب" in clean || "تخطيط" in clean || "نصائح البناء" in clean || "تنسيق" in clean || "مزرعة" in clean)
        if (isLayoutTips) return GameGuidanceIntent.LAYOUT_TIPS

        // 4. SHOW_SETTINGS
        val isShowSettings = ("game setting" in lower || "game settings" in lower || "show settings" in lower || "open game settings" in lower) ||
            ("গেমের সেটিংস" in clean || "গেম সেটিংস" in clean || "সেটিংস দেখাও" in clean) ||
            ("إعدادات اللعبة" in clean || "أظهر إعدادات اللعبة" in clean || "أظهر الإعدادات" in clean)
        if (isShowSettings) return GameGuidanceIntent.SHOW_SETTINGS

        // 5. EXPLAIN_SCREEN
        val isExplainScreen = ("explain screen" in lower || "explain this screen" in lower || "explain the screen" in lower || "what is on my screen" in lower || "what's on screen" in lower) ||
            ("স্ক্রিনটা বুঝিয়ে বলো" in clean || "স্ক্রিন বুঝিয়ে বলো" in clean || "স্ক্রিন বুঝাও" in clean || "স্ক্রিনে কী আছে" in clean || "কী করতে হবে" in clean) ||
            ("اشرح الشاشة" in clean || "ماذا على الشاشة" in clean || "فسر الشاشة" in clean || "ماذا أفعل هنا" in clean)
        if (isExplainScreen) return GameGuidanceIntent.EXPLAIN_SCREEN

        // 6. OPEN_GAME
        val isOpenGame = ("open game" in lower || "launch game" in lower || "play game" in lower) ||
            ("গেম খোলো" in clean || "গেম চালু করো" in clean || "গেম ওপেন" in clean) ||
            ("افتح اللعبة" in clean || "شغل اللعبة" in clean || "العب اللعبة" in clean)
        if (isOpenGame) return GameGuidanceIntent.OPEN_GAME

        return GameGuidanceIntent.UNKNOWN
    }

    private fun buildGuidance(
        intent: GameGuidanceIntent,
        screen: ScreenSummary,
        language: AppLanguage,
        command: String = ""
    ): GameGuidance {
        val gameDisplayName = screen.gameName.ifBlank { screen.packageName.ifBlank { "" } }

        return when (intent) {
            GameGuidanceIntent.START_GAME_MODE -> {
                val reply = when (language) {
                    AppLanguage.BENGALI -> "Game Mode চালু করা হয়েছে।"
                    AppLanguage.ENGLISH -> "Game Mode has been activated."
                    AppLanguage.ARABIC -> "تم تفعيل وضع الألعاب بنجاح."
                }
                GameGuidance(
                    language = language,
                    intent = intent,
                    spokenReply = reply,
                    guide = GameVisualGuide(
                        goal = when (language) {
                            AppLanguage.BENGALI -> "গেম মোড সক্রিয়"
                            AppLanguage.ENGLISH -> "Game Mode Active"
                            AppLanguage.ARABIC -> "وضع الألعاب نشط"
                        },
                        nextSteps = when (language) {
                            AppLanguage.BENGALI -> listOf("গেম স্ক্রিনে গিয়ে যে কোনো সময় ভাসমান বাবল ট্যাপ করুন", "স্ক্রিন বুঝতে 'স্ক্রিনটা বুঝিয়ে বলো' বলুন")
                            AppLanguage.ENGLISH -> listOf("Tap the floating bubble anytime inside your game", "Ask 'Explain screen' to read objectives")
                            AppLanguage.ARABIC -> listOf("اضغط على الفقاعة العائمة في أي وقت أثناء اللعب", "اطلب 'اشرح الشاشة' لقراءة الأهداف")
                        },
                        warnings = when (language) {
                            AppLanguage.BENGALI -> listOf("ন্যায্য খেলার নিয়ম মেনে চলুন; কোনো চিট ব্যবহৃত হয় না")
                            AppLanguage.ENGLISH -> listOf("Fair play strictly enforced; cheats are never supported")
                            AppLanguage.ARABIC -> listOf("الالتزام التام باللعب النظيف ودون أي غش")
                        }
                    ),
                    permittedAction = GamePermittedAction.NONE
                )
            }

            GameGuidanceIntent.STOP_GAME_MODE -> {
                val reply = when (language) {
                    AppLanguage.BENGALI -> "Game Mode বন্ধ করা হয়েছে।"
                    AppLanguage.ENGLISH -> "Game Mode has been turned off."
                    AppLanguage.ARABIC -> "تم إيقاف وضع الألعاب."
                }
                GameGuidance(
                    language = language,
                    intent = intent,
                    spokenReply = reply,
                    guide = null,
                    permittedAction = GamePermittedAction.NONE
                )
            }

            GameGuidanceIntent.EXPLAIN_SCREEN -> {
                if (screen.hasSecureFlag) {
                    val honestRefusal = when (language) {
                        AppLanguage.BENGALI -> "এই স্ক্রিনটি সুরক্ষিত (FLAG_SECURE), তাই ARIYA এটি পড়তে পারছে না। আপনি যা দেখতে পাচ্ছেন তা বর্ণনা করুন, আমি আপনাকে সাহায্য করব।"
                        AppLanguage.ENGLISH -> "This screen is protected (FLAG_SECURE) and cannot be captured. Please describe what you see, and I will guide you."
                        AppLanguage.ARABIC -> "هذه الشاشة محمية (FLAG_SECURE) ولا يمكن قراءتها. يرجى وصف ما تراه وسأقوم بإرشادك."
                    }
                    GameGuidance(
                        language = language,
                        intent = intent,
                        spokenReply = honestRefusal,
                        guide = GameVisualGuide(
                            goal = when (language) {
                                AppLanguage.BENGALI -> "সুরক্ষিত স্ক্রিন (ম্যানুয়াল বর্ণনা প্রয়োজন)"
                                AppLanguage.ENGLISH -> "Protected Screen (Manual description needed)"
                                AppLanguage.ARABIC -> "شاشة محمية (يلزم الوصف اليدوي)"
                            },
                            nextSteps = when (language) {
                                AppLanguage.BENGALI -> listOf("স্ক্রিনে থাকা লেখা বা প্রশ্ন মুখে বলুন বা লিখে দিন")
                                AppLanguage.ENGLISH -> listOf("Describe the visible question or text using voice or text input")
                                AppLanguage.ARABIC -> listOf("صف السؤال أو النص الظاهر بالصوت أو النص")
                            },
                            warnings = when (language) {
                                AppLanguage.BENGALI -> listOf("অ্যান্ড্রয়েড নিরাপত্তা নিয়ম অনুযায়ী সুরক্ষিত ফ্রেম ক্যাপচার করা যায় না")
                                AppLanguage.ENGLISH -> listOf("Android security policies prevent capturing FLAG_SECURE content")
                                AppLanguage.ARABIC -> listOf("تمنع سياسات أمان أندرويد التقاط المحتوى المحمي بـ FLAG_SECURE")
                            }
                        ),
                        permittedAction = GamePermittedAction.NONE
                    )
                } else {
                    val promptText = when (language) {
                        AppLanguage.BENGALI -> "স্ক্রিন বিশ্লেষণ করছি।"
                        AppLanguage.ENGLISH -> "Analyzing current screen."
                        AppLanguage.ARABIC -> "جارٍ تحليل الشاشة الحالية."
                    }
                    GameGuidance(
                        language = language,
                        intent = intent,
                        spokenReply = promptText,
                        guide = null,
                        permittedAction = GamePermittedAction.EXPLAIN_CURRENT_SCREEN
                    )
                }
            }

            GameGuidanceIntent.SHOW_SETTINGS -> {
                val reply = when (language) {
                    AppLanguage.BENGALI -> "গেমের স্ক্রিনের সাধারণত উপরের ডান বা বাম কোণে থাকা গিয়ার (Gear) আইকনে ট্যাপ করে শব্দ ও গ্রাফিক্স সেটিংস পরিবর্তন করতে পারেন।"
                    AppLanguage.ENGLISH -> "Tap the gear icon (usually in the top-right or top-left corner of the game screen) to adjust sound and graphics settings."
                    AppLanguage.ARABIC -> "اضغط على أيقونة الترس (عادة في الزاوية العلوية من شاشة اللعبة) لضبط الصوت والرسومات."
                }
                GameGuidance(
                    language = language,
                    intent = intent,
                    spokenReply = reply,
                    guide = GameVisualGuide(
                        goal = when (language) {
                            AppLanguage.BENGALI -> "গেম সেটিংস সমন্বয়"
                            AppLanguage.ENGLISH -> "Adjust Game Settings"
                            AppLanguage.ARABIC -> "ضبط إعدادات اللعبة"
                        },
                        nextSteps = when (language) {
                            AppLanguage.BENGALI -> listOf("গেম স্ক্রিনের কোণে গিয়ার (Gear) আইকন খুঁজুন", "সেটিংস থেকে সাউন্ড ও ফ্রেমরেট প্রয়োজনমতো সাজান")
                            AppLanguage.ENGLISH -> listOf("Locate the gear icon in the corner of the game screen", "Adjust sound, graphics, and notifications in settings")
                            AppLanguage.ARABIC -> listOf("ابحث عن أيقونة الترس في زاوية شاشة اللعبة", "اضبط الصوت والرسومات والإشعارات حسب الرغبة")
                        },
                        warnings = when (language) {
                            AppLanguage.BENGALI -> listOf("গেমে সরাসরি সেটিং বাটন স্পর্শ ব্যবহারকারীকেই করতে হয়")
                            AppLanguage.ENGLISH -> listOf("In-game settings must be opened by tapping the screen manually")
                            AppLanguage.ARABIC -> listOf("يجب فتح إعدادات اللعبة يدويًا بالنقر على الترس")
                        }
                    ),
                    permittedAction = GamePermittedAction.OPEN_GAME_SETTINGS
                )
            }

            GameGuidanceIntent.LAYOUT_TIPS -> {
                val reply = when (language) {
                    AppLanguage.BENGALI -> "ফার্ম ও সিটি গেমে সাজানোর কৌশল: একই ধরণের ভবন ও কারখানা রাস্তার কাছে রাখুন, যাতে যাতায়াত সহজ হয়। বাড়ি ও পার্কের পাশে ফুল ও গাছ লাগান এবং ভবিষ্যতের প্রসারণের জন্য কিছু জায়গা ফাঁকা রাখুন। মনে রাখবেন: গেম ক্যানভাসে স্বয়ংক্রিয় ড্র্যাগ-ড্রপ বা অটোমেশন নিষিদ্ধ, তাই ভবনগুলো আপনাকে নিজের হাতে সরাতে হবে।"
                    AppLanguage.ENGLISH -> "Layout tips for farm and city games: Keep similar production buildings together near roads for easy access, place houses and parks near decorations like trees and flowers, and leave open space for future expansion. Note: games block automated canvas drag-and-drop, so you place and move buildings yourself."
                    AppLanguage.ARABIC -> "نصائح لتنظيم ألعاب المزرعة والمدينة: رتب المصانع والمباني المتشابهة بالقرب من الطرق لتسهيل الوصول إليها، وضع المنازل بجانب الحدائق والأشجار، واترك مساحات فارغة للتوسعات القادمة. تنبيه: تمنع الألعاب السحب والإفلات التلقائي، لذا يجب عليك نقل وبناء المباني بنفسك."
                }
                GameGuidance(
                    language = language,
                    intent = intent,
                    spokenReply = reply,
                    guide = GameVisualGuide(
                        goal = when (language) {
                            AppLanguage.BENGALI -> "দক্ষ ও সুন্দর সিটি/ফার্ম লেআউট সাজানো"
                            AppLanguage.ENGLISH -> "Design an organized and productive farm or city layout"
                            AppLanguage.ARABIC -> "تنظيم وتنسيق تصميم المدينة أو المزرعة بنجاح"
                        },
                        nextSteps = when (language) {
                            AppLanguage.BENGALI -> listOf(
                                "একই ধরনের উৎপাদন কারখানা রাস্তার কাছে ক্লাস্টার করে রাখুন",
                                "বাড়ি ও নাগরিক ভবনের চারপাশে গাছপালা ও পথ তৈরি করুন",
                                "পরবর্তী লেভেলের নতুন ভবনের জন্য পর্যাপ্ত খোলা জায়গা রাখুন"
                            )
                            AppLanguage.ENGLISH -> listOf(
                                "Cluster factories and shops near roadways",
                                "Decorate residential areas with parks and trees",
                                "Reserve open land for upcoming level unlocks"
                            )
                            AppLanguage.ARABIC -> listOf(
                                "تجميع الورش والمصانع المتشابهة بمحاذاة الطرق",
                                "تزيين المناطق السكنية بالأشجار والزهور",
                                "ترك مساحة فارغة لمباني المستويات المتقدمة"
                            )
                        },
                        warnings = when (language) {
                            AppLanguage.BENGALI -> listOf(
                                "গেম অটোমেশন ব্লক করে, তাই ভবন বসানো ব্যবহারকারীকেই ম্যানুয়ালি করতে হয়",
                                "কোনো আনফেয়ার বট বা অটো-প্লেয়ার ব্যবহার করবেন না"
                            )
                            AppLanguage.ENGLISH -> listOf(
                                "Automated canvas placement is blocked by games; building placement is always manual",
                                "Never use unfair placement bots"
                            )
                            AppLanguage.ARABIC -> listOf(
                                "تمنع الألعاب البناء التلقائي، لذا يتم وضع المباني يدويًا من قِبل اللاعب",
                                "تجنب أي أدوات أتمتة غير مصرح بها"
                            )
                        }
                    ),
                    limitationNotice = when (language) {
                        AppLanguage.BENGALI -> "ক্যানভাস অটোমেশন সীমাবদ্ধতা: বিল্ডিং বসানো সম্পূর্ণ ম্যানুয়াল।"
                        AppLanguage.ENGLISH -> "Canvas automation limit: building placement is strictly manual."
                        AppLanguage.ARABIC -> "قيود الألعاب: وضع وبناء العناصر يتم يدويًا فقط."
                    },
                    permittedAction = GamePermittedAction.SHOW_LAYOUT_TIPS
                )
            }

            GameGuidanceIntent.OPEN_GAME -> {
                val parsedTarget = command.replace(Regex("(?i)open game|launch game|play game|গেম খোলো|গেম চালু করো|গেম ওপেন|افتح اللعبة|شغل اللعبة|العب اللعبة"), "").trim()
                val targetName = parsedTarget.ifBlank { gameDisplayName }
                val target = if (targetName.isNotBlank()) targetName else "Game"
                val reply = when (language) {
                    AppLanguage.BENGALI -> "$target চালু করা হচ্ছে।"
                    AppLanguage.ENGLISH -> "Launching $target."
                    AppLanguage.ARABIC -> "جارٍ فتح $target."
                }
                GameGuidance(
                    language = language,
                    intent = intent,
                    spokenReply = reply,
                    guide = null,
                    permittedAction = GamePermittedAction.OPEN_GAME,
                    actionParam = target
                )
            }

            GameGuidanceIntent.UNKNOWN -> {
                val reply = when (language) {
                    AppLanguage.BENGALI -> "বুঝতে পারিনি। আপনি কি গেম মোড চালু করতে, স্ক্রিন বুঝতে, লেআউট টিপস জানতে বা সেটিংস দেখতে চান?"
                    AppLanguage.ENGLISH -> "I didn't understand that. Would you like to start Game Mode, explain the screen, get layout tips, or view settings?"
                    AppLanguage.ARABIC -> "لم أفهم ذلك. هل ترغب في تشغيل وضع الألعاب، شرح الشاشة، نصائح التصميم، أو عرض الإعدادات؟"
                }
                GameGuidance(
                    language = language,
                    intent = intent,
                    spokenReply = reply,
                    guide = null,
                    permittedAction = GamePermittedAction.NONE
                )
            }
        }
    }
}
