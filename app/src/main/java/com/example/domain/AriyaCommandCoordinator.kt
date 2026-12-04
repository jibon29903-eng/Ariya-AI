package com.example.domain

import android.content.Context
import com.example.ai.AriyaBrain
import com.example.data.preferences.UserPreferences
import com.example.model.AriyaCommandIntent
import com.example.model.CommandIntentType
import com.example.model.ContactCandidate
import com.example.model.ControlMode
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
 * Pipeline coordinator:
 * User Command -> AriyaBrain Intent Router -> ControlMode & Permission Manager -> ActionEngine / Confirmation
 */
class AriyaCommandCoordinator(
    private val context: Context,
    private val ariyaBrain: AriyaBrain,
    private val actionEngine: AndroidActionEngine
) {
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
        return when (intent.intentType) {
            CommandIntentType.OPEN_APP -> {
                val target = intent.targetName.ifBlank { intent.rawCommand }
                val (ok, msg) = actionEngine.openAppByQuery(target)
                CommandExecutionOutcome.Executed(intent, msg)
            }

            CommandIntentType.OPEN_SETTINGS -> {
                val target = intent.targetName.ifBlank { intent.rawCommand }
                val (_, msg) = actionEngine.openSystemSettings(target)
                CommandExecutionOutcome.Executed(intent, msg)
            }

            CommandIntentType.MAKE_CALL -> {
                if (!preferences.phoneFeatureEnabled) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = "কল ফিচার বন্ধ আছে",
                        messageBn = "পারমিশন ড্যাশবোর্ডে ফোন কল ফিচারটি বন্ধ করা আছে। চালু করে আবার চেষ্টা করুন।",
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
                            "${candidate.name} (${candidate.phoneNumber})-কে কল করতে চান?"
                        } else {
                            "'$target' কন্টাক্ট খুঁজে পেতে কন্টাক্ট পিকার ব্যবহার করুন অথবা কন্টাক্ট অনুমতি দিন।"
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
                        titleBn = "অ্যাডভান্সড মোড প্রয়োজন",
                        messageBn = "স্ক্রিন বিশ্লেষণ ব্যবহার করতে সেটিংস বা মোবাইল কন্ট্রোল থেকে Advanced Mode চালু করুন।",
                        suggestedAction = SuggestedActionType.SWITCH_TO_ADVANCED_MODE
                    )
                }
                if (!preferences.screenShareFeatureEnabled) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = "স্ক্রিন ভিউ বন্ধ আছে",
                        messageBn = "পারমিশন ড্যাশবোর্ড থেকে স্ক্রিন শেয়ারিং ফিচারটি চালু করুন।",
                        suggestedAction = SuggestedActionType.OPEN_PERMISSION_DASHBOARD
                    )
                }
                if (!AriyaScreenCaptureService.isSharing.value || AriyaScreenCaptureService.latestScreenshot.value == null) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = "স্ক্রিন শেয়ারিং চালু করুন",
                        messageBn = "স্ক্রিন বিশ্লেষণের জন্য অনুমোদিত স্ক্রিন শেয়ার শুরু করতে স্ক্রিন ইন্টেলিজেন্স খুলুন।",
                        suggestedAction = SuggestedActionType.OPEN_SCREEN_INTELLIGENCE
                    )
                }
                val prompt = if (intent.targetName == "ARABIC_TRANSLATE") {
                    "এই স্ক্রিনে থাকা আরবি লেখাগুলো খুঁজে বের করো, বাংলায় অনুবাদ ও উচ্চারণ দাও এবং স্ক্রিনটি সংক্ষেপে বোঝাও।"
                } else {
                    "এই স্ক্রিনে এখন কী দেখা যাচ্ছে তা সহজ বাংলায় ব্যাখ্যা করো এবং কোনো আরবি লেখা থাকলে বাংলায় অনুবাদ করো।"
                }
                CommandExecutionOutcome.ScreenVisionReady(intent, prompt)
            }

            CommandIntentType.SCREEN_CLICK,
            CommandIntentType.SCREEN_SCROLL,
            CommandIntentType.TEXT_ENTRY -> {
                if (preferences.controlMode != ControlMode.ADVANCED) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = "অ্যাডভান্সড মোড প্রয়োজন",
                        messageBn = "ক্লিক, স্ক্রল বা টেক্সট লেখার জন্য Advanced Mode চালু থাকতে হবে।",
                        suggestedAction = SuggestedActionType.SWITCH_TO_ADVANCED_MODE
                    )
                }
                if (!preferences.accessibilityFeatureEnabled || AriyaAccessibilityService.instance == null) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = "অ্যাক্সেসিবিলিটি অনুমোদন প্রয়োজন",
                        messageBn = "স্ক্রিনে অনুমোদিত অ্যাকশন চালানোর জন্য Android Accessibility Settings থেকে ARIYA AI চালু করুন এবং পারমিশন ড্যাশবোর্ডে অনুমতি দিন।",
                        suggestedAction = SuggestedActionType.OPEN_ACCESSIBILITY_SETTINGS
                    )
                }
                if (AriyaAccessibilityService.isEmergencyStopped.value) {
                    return CommandExecutionOutcome.BlockedByModeOrPermission(
                        intent = intent,
                        titleBn = "ইমার্জেন্সি স্টপ চালু আছে",
                        messageBn = "স্ক্রিন অটোমেশন জরুরি অবস্থায় বন্ধ আছে। স্ক্রিন ইন্টেলিজেন্স থেকে রিসেট করলে আবার কাজ করবে।",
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
                                explanationBn = "'${intent.targetName}' বাটনে ক্লিক করার আগে আপনার নিশ্চিতকরণ প্রয়োজন।"
                            )
                        )
                    }
                    else -> {
                        CommandExecutionOutcome.NeedsConfirmation(
                            intent = intent,
                            confirmation = PendingActionConfirmation.AccessibilityTextEntryConfirmation(
                                targetLabel = intent.targetName,
                                textToEnter = intent.messageBody,
                                explanationBn = "স্ক্রিনের ইনপুট বক্সে '${intent.messageBody}' লিখে দেওয়ার আগে নিশ্চিত করুন।"
                            )
                        )
                    }
                }
            }

            CommandIntentType.CAMERA_ACTION -> {
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = intent.summaryBn.ifBlank { "ক্যামেরা AI খুলছি।" },
                    routeToNavigate = AriyaRoutes.CAMERA_AI
                )
            }

            CommandIntentType.TRANSLATION -> {
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = intent.summaryBn.ifBlank { "আরবি-বাংলা অনুবাদক খুলছি।" },
                    routeToNavigate = AriyaRoutes.TRANSLATOR
                )
            }

            CommandIntentType.GENERAL_CHAT -> {
                CommandExecutionOutcome.ChatRequired(intent, intent.rawCommand)
            }

            CommandIntentType.UNKNOWN_COMMAND -> {
                CommandExecutionOutcome.Executed(
                    intent = intent,
                    messageBn = intent.summaryBn.ifBlank {
                        "দুঃখিত, কমান্ডটি পুরোপুরি বুঝতে পারিনি। যেমন বলুন: 'হোয়াটসঅ্যাপ খোলো', 'আব্বুকে কল দাও', বা 'ওয়াইফাই সেটিংস খোলো'।"
                    }
                )
            }
        }
    }

    fun executeConfirmedAction(confirmation: PendingActionConfirmation, useDirectCall: Boolean): Pair<Boolean, String> {
        return when (confirmation) {
            is PendingActionConfirmation.CallConfirmation -> {
                val number = confirmation.candidate?.phoneNumber.orEmpty().ifBlank { confirmation.rawTarget }
                if (useDirectCall) {
                    actionEngine.initiateConfirmedCall(number)
                } else {
                    actionEngine.openDialer(number)
                }
            }
            is PendingActionConfirmation.WhatsAppConfirmation -> {
                actionEngine.launchWhatsAppPreparedMessage(
                    phoneNumber = confirmation.candidate?.phoneNumber,
                    message = confirmation.messageBody
                )
            }
            is PendingActionConfirmation.AccessibilityClickConfirmation -> {
                val service = AriyaAccessibilityService.instance
                    ?: return false to "অ্যাক্সেসিবিলিটি সার্ভিস সংযুক্ত নেই।"
                service.clickNodeByLabel(confirmation.targetLabel)
            }
            is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> {
                val service = AriyaAccessibilityService.instance
                    ?: return false to "অ্যাক্সেসিবিলিটি সার্ভিস সংযুক্ত নেই।"
                service.enterTextIntoNode(confirmation.targetLabel, confirmation.textToEnter)
            }
        }
    }
}
