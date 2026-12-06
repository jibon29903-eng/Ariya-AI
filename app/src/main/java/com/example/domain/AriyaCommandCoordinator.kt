package com.example.domain

import android.content.Context
import com.example.ai.AriyaBrain
import com.example.data.preferences.UserPreferences
import com.example.model.AppLanguage
import com.example.model.AriyaCommandIntent
import com.example.model.CommandIntentType
import com.example.model.ContactCandidate
import com.example.model.ControlMode
import com.example.model.GameVoiceAction
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaScreenCaptureService
import com.example.ui.navigation.AriyaRoutes

enum class SuggestedActionType {
    SWITCH_TO_ADVANCED_MODE,
    OPEN_PERMISSION_DASHBOARD,
    REQUEST_CONTACTS_PERMISSION,
    OPEN_ACCESSIBILITY_SETTINGS,
    OPEN_SCREEN_INTELLIGENCE
}

sealed interface PendingActionConfirmation {
    data class CallConfirmation(
        val candidate: ContactCandidate?,
        val rawTarget: String,
        val summaryBn: String
    ) : PendingActionConfirmation

    data class WhatsAppConfirmation(
        val candidate: ContactCandidate?,
        val targetQuery: String,
        val messageBody: String
    ) : PendingActionConfirmation

    data class AccessibilityClickConfirmation(
        val targetLabel: String,
        val explanationBn: String
    ) : PendingActionConfirmation

    data class AccessibilityTextEntryConfirmation(
        val targetLabel: String,
        val textToEnter: String,
        val explanationBn: String
    ) : PendingActionConfirmation
}

sealed interface CommandExecutionOutcome {
    data class Executed(
        val intent: AriyaCommandIntent,
        val messageBn: String,
        val routeToNavigate: String? = null
    ) : CommandExecutionOutcome

    data class NeedsConfirmation(
        val intent: AriyaCommandIntent,
        val confirmation: PendingActionConfirmation
    ) : CommandExecutionOutcome

    data class ScreenVisionReady(
        val intent: AriyaCommandIntent,
        val prompt: String
    ) : CommandExecutionOutcome

    data class BlockedByModeOrPermission(
        val intent: AriyaCommandIntent,
        val titleBn: String,
        val messageBn: String,
        val suggestedAction: SuggestedActionType
    ) : CommandExecutionOutcome

    data class ChatRequired(
        val intent: AriyaCommandIntent,
        val queryText: String
    ) : CommandExecutionOutcome
}

/**
 * Pipeline coordinator (V4.0):
 * User Command -> AriyaBrain Intent Router -> ControlMode & Permission Manager -> ActionEngine / Workflows / Confirmation
 */
class AriyaCommandCoordinator(
    private val context: Context,
    private val ariyaBrain: AriyaBrain,
    private val actionEngine: AndroidActionEngine,
    private val gameAssistantManager: GameAssistantManager? = null
) {
    private fun loc(lang: AppLanguage, bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    suspend fun processCommand(
        rawCommand: String,
        preferences: UserPreferences
    ): CommandExecutionOutcome {
        val intent = ariyaBrain.classifyIntent(rawCommand, preferences.language)
        return routeIntent(intent, preferences)
    }

    fun routeIntent(
        intent: AriyaCommandIntent,
        preferences: UserPreferences
    ): CommandExecutionOutcome {
        val uiLang = preferences.language
        val aiLang = preferences.aiResponseLanguage
        return when (intent.intentType) {
            CommandIntentType.OPEN_APP -> {
                val target = intent.targetName.ifBlank { intent.rawCommand }
                val (_, msg) = actionEngine.openAppByQuery(target, uiLang)
                CommandExecutionOutcome.Executed(intent, msg)
            }

            CommandIntentType.OPEN_SETTINGS -> {
                val target = intent.targetName.ifBlank { intent.rawCommand }
                val (_, msg) = actionEngine.openSystemSettings(target, uiLang)
                CommandExecutionOutcome.Executed(intent, msg)
            }

            CommandIntentType.CREATE_FACEBOOK_POST,
            CommandIntentType.CREATE_INSTAGRAM_REEL,
            CommandIntentType.MULTI_APP_WORKFLOW -> {
                val msg = intent.summaryBn.ifBlank {
                    loc(
                        uiLang,
                        "মাল্টি-অ্যাপ অটোমেশন ওয়ার্কফ্লো খুলছি।",
                        "Opening Multi-App Automation Workflow.",
                        "جارٍ فتح سير العمل متعدد التطبيقات."
                    )
                }
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = msg,
                    routeToNavigate = AriyaRoutes.MULTI_APP_WORKFLOW
                )
            }

            CommandIntentType.MAKE_CALL -> {
                if (!preferences.phoneFeatureEnabled) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "কল ফিচার বন্ধ আছে", "Phone Call Feature Off", "ميزة الاتصال متوقفة"),
                        messageBn = loc(
                            uiLang,
                            "পারমিশন ড্যাশবোর্ডে ফোন কল ফিচারটি বন্ধ করা আছে। চালু করে আবার চেষ্টা করুন।",
                            "Phone Call feature is disabled in Permission Dashboard. Enable it to continue.",
                            "تم إيقاف ميزة الاتصال في لوحة الأذونات. قم بتفعيلها للمتابعة."
                        ),
                        suggestedAction = SuggestedActionType.OPEN_PERMISSION_DASHBOARD
                    )
                }
                val target = intent.targetName.trim()
                val looksLikeNumber = target.replace(Regex("[^0-9+]"), "").length >= 5
                val matches = if (preferences.contactsFeatureEnabled && actionEngine.hasContactsPermission() && target.isNotEmpty()) {
                    actionEngine.searchContactsByName(target)
                } else {
                    emptyList()
                }
                val candidate = when {
                    matches.isNotEmpty() -> matches.first()
                    looksLikeNumber -> ContactCandidate(name = target, phoneNumber = target)
                    else -> null
                }
                CommandExecutionOutcome.NeedsConfirmation(
                    intent = intent,
                    confirmation = PendingActionConfirmation.CallConfirmation(
                        candidate = candidate,
                        rawTarget = target,
                        summaryBn = if (candidate != null) {
                            loc(
                                uiLang,
                                "${candidate.name} (${candidate.phoneNumber})-কে কল করতে চান?",
                                "Call ${candidate.name} (${candidate.phoneNumber})?",
                                "هل تريد الاتصال بـ ${candidate.name} (${candidate.phoneNumber})؟"
                            )
                        } else {
                            loc(
                                uiLang,
                                "'$target' কন্টাক্ট খুঁজে পেতে কন্টাক্ট পিকার ব্যবহার করুন অথবা কন্টাক্ট অনুমতি দিন।",
                                "Use Contact Picker to choose '$target' or grant Contacts permission.",
                                "استخدم منتقي جهات الاتصال لاختيار '$target' أو امنح إذن جهات الاتصال."
                            )
                        }
                    )
                )
            }

            CommandIntentType.PREPARE_MESSAGE -> {
                val target = intent.targetName.trim()
                val matches = if (preferences.contactsFeatureEnabled && actionEngine.hasContactsPermission() && target.isNotEmpty()) {
                    actionEngine.searchContactsByName(target)
                } else {
                    emptyList()
                }
                CommandExecutionOutcome.NeedsConfirmation(
                    intent = intent,
                    confirmation = PendingActionConfirmation.WhatsAppConfirmation(
                        candidate = matches.firstOrNull(),
                        targetQuery = target,
                        messageBody = intent.messageBody.ifBlank { intent.rawCommand }
                    )
                )
            }

            CommandIntentType.SCREEN_ANALYSIS -> {
                if (preferences.controlMode != ControlMode.ADVANCED) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "অ্যাডভান্সড মোড প্রয়োজন", "Advanced Mode Required", "الوضع المتقدم مطلوب"),
                        messageBn = loc(
                            uiLang,
                            "স্ক্রিন বিশ্লেষণ ব্যবহার করতে সেটিংস বা মোবাইল কন্ট্রোল থেকে Advanced Mode চালু করুন।",
                            "Enable Advanced Mode in Settings or Mobile Control to analyze your screen.",
                            "قم بتفعيل الوضع المتقدم من الإعدادات أو التحكم بالجوال لتحليل الشاشة."
                        ),
                        suggestedAction = SuggestedActionType.SWITCH_TO_ADVANCED_MODE
                    )
                }
                if (!preferences.screenShareFeatureEnabled) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "স্ক্রিন ভিউ বন্ধ আছে", "Screen View Disabled", "مشاركة الشاشة متوقفة"),
                        messageBn = loc(
                            uiLang,
                            "পারমিশন ড্যাশবোর্ড থেকে স্ক্রিন শেয়ারিং ফিচারটি চালু করুন।",
                            "Enable Screen Sharing in Permission Dashboard.",
                            "قم بتفعيل مشاركة الشاشة من لوحة الأذونات."
                        ),
                        suggestedAction = SuggestedActionType.OPEN_PERMISSION_DASHBOARD
                    )
                }
                if (!AriyaScreenCaptureService.isSharing.value || AriyaScreenCaptureService.latestScreenshot.value == null) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "স্ক্রিন শেয়ারিং চালু করুন", "Start Screen Sharing", "ابدأ مشاركة الشاشة"),
                        messageBn = loc(
                            uiLang,
                            "স্ক্রিন বিশ্লেষণের জন্য অনুমোদিত স্ক্রিন শেয়ার শুরু করতে স্ক্রিন ইন্টেলিজেন্স খুলুন।",
                            "Open Screen Control to start user-consented screen sharing.",
                            "افتح التحكم بالشاشة لبدء مشاركة الشاشة بموافقتك."
                        ),
                        suggestedAction = SuggestedActionType.OPEN_SCREEN_INTELLIGENCE
                    )
                }
                val prompt = if (intent.targetName == "ARABIC_TRANSLATE") {
                    when (aiLang) {
                        AppLanguage.BENGALI -> "এই স্ক্রিনে থাকা আরবি লেখাগুলো খুঁজে বের করো, বাংলায় অনুবাদ ও উচ্চারণ দাও এবং স্ক্রিনটি সংক্ষেপে বোঝাও।"
                        AppLanguage.ENGLISH -> "Find any Arabic text on this screen, translate it clearly into English with pronunciation notes, and summarize the screen."
                        AppLanguage.ARABIC -> "اشرح النصوص الظاهرة على الشاشة بوضوح وبأسلوب مبسط."
                    }
                } else {
                    when (aiLang) {
                        AppLanguage.BENGALI -> "এই স্ক্রিনে এখন কী দেখা যাচ্ছে তা সহজ বাংলায় ব্যাখ্যা করো এবং কোনো আরবি লেখা থাকলে বাংলায় অনুবাদ করো।"
                        AppLanguage.ENGLISH -> "Explain clearly what is visible on this screen in English, translating any Arabic or Bengali text found."
                        AppLanguage.ARABIC -> "اشرح بوضوح ما يظهر على هذه الشاشة باللغة العربية."
                    }
                }
                CommandExecutionOutcome.ScreenVisionReady(intent, prompt)
            }

            CommandIntentType.SCREEN_CLICK,
            CommandIntentType.SCREEN_SCROLL,
            CommandIntentType.TEXT_ENTRY -> {
                if (preferences.controlMode != ControlMode.ADVANCED) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "অ্যাডভান্সড মোড প্রয়োজন", "Advanced Mode Required", "الوضع المتقدم مطلوب"),
                        messageBn = loc(
                            uiLang,
                            "ক্লিক, স্ক্রল বা টেক্সট লেখার জন্য Advanced Mode চালু থাকতে হবে।",
                            "Advanced Mode must be enabled for clicks, scrolling, or text entry.",
                            "يجب تفعيل الوضع المتقدم للنقرات والتمرير وإدخال النص."
                        ),
                        suggestedAction = SuggestedActionType.SWITCH_TO_ADVANCED_MODE
                    )
                }
                if (!preferences.accessibilityFeatureEnabled || AriyaAccessibilityService.instance == null) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "অ্যাক্সেসিবিলিটি অনুমোদন প্রয়োজন", "Accessibility Permission Needed", "مطلوب إذن إمكانية الوصول"),
                        messageBn = loc(
                            uiLang,
                            "স্ক্রিনে অনুমোদিত অ্যাকশন চালানোর জন্য Android Accessibility Settings থেকে ARIYA AI চালু করুন এবং পারমিশন ড্যাশবোর্ডে অনুমতি দিন।",
                            "Enable ARIYA AI in Android Accessibility Settings and allow it in Permission Dashboard.",
                            "قم بتفعيل ARIYA AI من إعدادات إمكانية الوصول في أندرويد ولوحة الأذونات."
                        ),
                        suggestedAction = SuggestedActionType.OPEN_ACCESSIBILITY_SETTINGS
                    )
                }
                if (AriyaAccessibilityService.isEmergencyStopped.value) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = loc(uiLang, "ইমার্জেন্সি স্টপ চালু আছে", "Emergency Stop Active", "الإيقاف الطارئ مفعّل"),
                        messageBn = loc(
                            uiLang,
                            "স্ক্রিন অটোমেশন জরুরি অবস্থায় বন্ধ আছে। স্ক্রিন কন্ট্রোল থেকে রিসেট করলে আবার কাজ করবে।",
                            "Screen automation is paused by Emergency Stop. Reset it in Screen Control to resume.",
                            "تم إيقاف أتمتة الشاشة بسبب الإيقاف الطارئ. أعد التعيين من شاشة التحكم للمتابعة."
                        ),
                        suggestedAction = SuggestedActionType.OPEN_SCREEN_INTELLIGENCE
                    )
                }

                when (intent.intentType) {
                    CommandIntentType.SCREEN_SCROLL -> {
                        val isDown = !intent.direction.equals("UP", ignoreCase = true)
                        val (_, msg) = AriyaAccessibilityService.instance!!.scrollScreen(isDown)
                        CommandExecutionOutcome.Executed(intent, msg)
                    }
                    CommandIntentType.SCREEN_CLICK -> {
                        CommandExecutionOutcome.NeedsConfirmation(
                            intent = intent,
                            confirmation = PendingActionConfirmation.AccessibilityClickConfirmation(
                                targetLabel = intent.targetName,
                                explanationBn = loc(
                                    uiLang,
                                    "'${intent.targetName}' বাটনে ক্লিক করার আগে আপনার নিশ্চিতকরণ প্রয়োজন।",
                                    "Confirm before clicking '${intent.targetName}'.",
                                    "يرجى التأكيد قبل النقر على '${intent.targetName}'."
                                )
                            )
                        )
                    }
                    else -> {
                        CommandExecutionOutcome.NeedsConfirmation(
                            intent = intent,
                            confirmation = PendingActionConfirmation.AccessibilityTextEntryConfirmation(
                                targetLabel = intent.targetName,
                                textToEnter = intent.messageBody,
                                explanationBn = loc(
                                    uiLang,
                                    "স্ক্রিনের ইনপুট বক্সে '${intent.messageBody}' লিখে দেওয়ার আগে নিশ্চিত করুন।",
                                    "Confirm entering '${intent.messageBody}' into the active input field.",
                                    "تأكيد كتابة '${intent.messageBody}' في حقل الإدخال."
                                )
                            )
                        )
                    }
                }
            }

            CommandIntentType.CAMERA_ACTION -> {
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = intent.summaryBn.ifBlank {
                        loc(uiLang, "ক্যামেরা AI খুলছি।", "Opening Camera AI.", "جارٍ فتح الكاميرا الذكية.")
                    },
                    routeToNavigate = AriyaRoutes.CAMERA_AI
                )
            }

            CommandIntentType.TRANSLATION -> {
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = intent.summaryBn.ifBlank {
                        loc(uiLang, "অনুবাদক খুলছি।", "Opening Translator.", "جارٍ فتح المترجم.")
                    },
                    routeToNavigate = AriyaRoutes.TRANSLATOR
                )
            }

            CommandIntentType.GAME_ASSISTANT -> {
                val action = GameVoiceAction.fromRaw(intent.targetName)
                when (action) {
                    GameVoiceAction.START_GAME_MODE -> {
                        gameAssistantManager?.startGameMode()
                        CommandExecutionOutcome.Executed(
                            intent = intent,
                            messageBn = intent.summaryBn.ifBlank {
                                loc(
                                    uiLang,
                                    "Game Mode চালু করেছি। এখন গেম অ্যাসিস্ট্যান্ট খুলছি।",
                                    "Game Mode started. Opening Game Assistant.",
                                    "تم تشغيل وضع الألعاب. جارٍ فتح مساعد الألعاب."
                                )
                            },
                            routeToNavigate = AriyaRoutes.GAME_ASSISTANT
                        )
                    }
                    GameVoiceAction.STOP_GAME_MODE -> {
                        gameAssistantManager?.stopGameMode()
                        CommandExecutionOutcome.Executed(
                            intent = intent,
                            messageBn = intent.summaryBn.ifBlank {
                                loc(
                                    uiLang,
                                    "Game Mode বন্ধ করা হয়েছে।",
                                    "Game Mode has been stopped.",
                                    "تم إيقاف وضع الألعاب."
                                )
                            }
                        )
                    }
                    GameVoiceAction.SHOW_SETTINGS -> {
                        CommandExecutionOutcome.Executed(
                            intent = intent,
                            messageBn = intent.summaryBn.ifBlank {
                                loc(
                                    uiLang,
                                    "গেম অ্যাসিস্ট্যান্ট ও সেটিংস প্যানেল খুলছি।",
                                    "Opening Game Assistant settings.",
                                    "جارٍ فتح إعدادات مساعد الألعاب."
                                )
                            },
                            routeToNavigate = AriyaRoutes.GAME_ASSISTANT
                        )
                    }
                    GameVoiceAction.WHAT_TO_DO,
                    GameVoiceAction.EXPLAIN_SCREEN -> {
                        val hasCapture = preferences.screenShareFeatureEnabled &&
                            AriyaScreenCaptureService.isSharing.value &&
                            AriyaScreenCaptureService.latestScreenshot.value != null
                        if (hasCapture) {
                            val visionPrompt = gameAssistantManager?.buildScreenVisionPrompt(
                                aiLanguage = aiLang,
                                focusOnMission = (action == GameVoiceAction.WHAT_TO_DO)
                            ) ?: loc(
                                aiLang,
                                "এই গেম স্ক্রিন ও মিশনটি সহজ বাংলায় বুঝিয়ে বলো।",
                                "Explain what is happening on this game screen and what to do next.",
                                "اشرح ما يحدث على شاشة اللعبة وما يجب فعله."
                            )
                            CommandExecutionOutcome.ScreenVisionReady(intent, visionPrompt)
                        } else {
                            CommandExecutionOutcome.Executed(
                                intent = intent,
                                messageBn = loc(
                                    uiLang,
                                    "গেম স্ক্রিন বুঝে গাইড করতে গেম অ্যাসিস্ট্যান্ট খুলছি; সেখানে Screen Share চালু করুন বা প্রশ্ন লিখুন।",
                                    "Opening Game Assistant. Enable Screen Share there or ask your game question directly.",
                                    "جارٍ فتح مساعد الألعاب. فعّل مشاركة الشاشة أو اكتب سؤالك هناك."
                                ),
                                routeToNavigate = AriyaRoutes.GAME_ASSISTANT
                            )
                        }
                    }
                    GameVoiceAction.OPEN_HUB -> {
                        CommandExecutionOutcome.Executed(
                            intent = intent,
                            messageBn = intent.summaryBn.ifBlank {
                                loc(uiLang, "গেম অ্যাসিস্ট্যান্ট খুলছি।", "Opening Game Assistant.", "جارٍ فتح مساعد الألعاب.")
                            },
                            routeToNavigate = AriyaRoutes.GAME_ASSISTANT
                        )
                    }
                }
            }

            CommandIntentType.GENERAL_CHAT -> {
                CommandExecutionOutcome.ChatRequired(intent, intent.rawCommand)
            }

            CommandIntentType.UNKNOWN_COMMAND -> {
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = intent.summaryBn.ifBlank {
                        loc(
                            uiLang,
                            "দুঃখিত, কমান্ডটি পুরোপুরি বুঝতে পারিনি। যেমন বলুন: 'হোয়াটসঅ্যাপ খোলো', 'আব্বুকে কল দাও', বা 'ওয়াইফাই সেটিংস খোলো'।",
                            "Sorry, I couldn't match that command. Try 'Open WhatsApp', 'Open WiFi settings', or 'Create a Facebook post'.",
                            "عذرًا، لم أفهم الأمر بالكامل. جرّب: 'افتح واتساب' أو 'افتح إعدادات واي فاي'."
                        )
                    }
                )
            }
        }
    }

    fun executeConfirmedAction(
        confirmation: PendingActionConfirmation,
        useDirectCall: Boolean,
        language: AppLanguage = AppLanguage.BENGALI
    ): Pair<Boolean, String> {
        return when (confirmation) {
            is PendingActionConfirmation.CallConfirmation -> {
                val number = confirmation.candidate?.phoneNumber.orEmpty().ifBlank { confirmation.rawTarget }
                if (useDirectCall) {
                    actionEngine.initiateConfirmedCall(number, language)
                } else {
                    actionEngine.openDialer(number, language)
                }
            }
            is PendingActionConfirmation.WhatsAppConfirmation -> {
                actionEngine.launchWhatsAppPreparedMessage(
                    phoneNumber = confirmation.candidate?.phoneNumber,
                    message = confirmation.messageBody,
                    language = language
                )
            }
            is PendingActionConfirmation.AccessibilityClickConfirmation -> {
                val service = AriyaAccessibilityService.instance
                    ?: return false to loc(
                        language,
                        "অ্যাক্সেসিবিলিটি সার্ভিস সংযুক্ত নেই।",
                        "Accessibility Service is not connected.",
                        "خدمة إمكانية الوصول غير متصلة."
                    )
                service.clickNodeByLabel(confirmation.targetLabel)
            }
            is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> {
                val service = AriyaAccessibilityService.instance
                    ?: return false to loc(
                        language,
                        "অ্যাক্সেসিবিলিটি সার্ভিস সংযুক্ত নেই।",
                        "Accessibility Service is not connected.",
                        "خدمة إمكانية الوصول غير متصلة."
                    )
                service.enterTextIntoNode(confirmation.targetLabel, confirmation.textToEnter)
            }
        }
    }
}
