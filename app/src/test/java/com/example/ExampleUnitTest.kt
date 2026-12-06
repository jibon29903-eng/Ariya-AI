package com.example

import com.example.ai.AriyaBrain
import com.example.domain.LocalizedStrings
import com.example.domain.PrayerTimeCalculator
import com.example.model.AiModelProfile
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.CommandIntentType
import com.example.model.ControlMode
import com.example.security.SensitiveDataFilter
import com.example.service.AriyaAccessibilityService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ExampleUnitTest {
    @Test
    fun sensitiveDataFilter_blocksSecretsAndAllowsSafeNotes() {
        assertTrue(SensitiveDataFilter.containsSensitiveData("password=mySecret123"))
        assertTrue(SensitiveDataFilter.containsSensitiveData("AIzaSyD1234567890abcdefghijk"))
        assertNotNull(SensitiveDataFilter.getBlockedReason("pin: 4321"))
        assertFalse(SensitiveDataFilter.containsSensitiveData("I prefer polite Bengali replies."))
    }

    @Test
    fun prayerTimeCalculator_computesValidDailySchedule() {
        val dhaka = PrayerTimeCalculator.cityById("dhaka")
        val summary = PrayerTimeCalculator.calculateToday(dhaka)
        assertEquals("dhaka", summary.city.id)
        assertTrue(summary.fajr.contains("AM"))
        assertTrue(summary.maghrib.contains("PM"))
        assertTrue(summary.isha.contains("PM"))
    }

    @Test
    fun commandIntentRouter_parsesAllTwelveIntentsAndLocalMatches() {
        assertEquals(CommandIntentType.MAKE_CALL, CommandIntentType.fromString("make_call"))
        assertEquals(CommandIntentType.PREPARE_MESSAGE, CommandIntentType.fromString("PREPARE_MESSAGE"))
        assertEquals(CommandIntentType.UNKNOWN_COMMAND, CommandIntentType.fromString("nonexistent"))
        assertEquals(ControlMode.BASIC, ControlMode.fromId("unknown"))
        assertEquals(ControlMode.ADVANCED, ControlMode.fromId("advanced"))
        assertEquals(AiModelProfile.BALANCED, AiModelProfile.fromId("unknown"))
        assertEquals(AiModelProfile.FAST, AiModelProfile.fromId("fast"))

        val brain = AriyaBrain()
        val scrollDown = brain.quickLocalIntentMatch("নিচে স্ক্রল করো")
        assertEquals(CommandIntentType.SCREEN_SCROLL, scrollDown?.intentType)
        assertEquals("DOWN", scrollDown?.direction)

        val wifi = brain.quickLocalIntentMatch("ওয়াইফাই সেটিংস খোলো")
        assertEquals(CommandIntentType.OPEN_SETTINGS, wifi?.intentType)
        assertEquals("wifi", wifi?.targetName)

        val screenArabic = brain.quickLocalIntentMatch("স্ক্রিনে থাকা আরবি অনুবাদ করো")
        assertEquals(CommandIntentType.SCREEN_ANALYSIS, screenArabic?.intentType)
        assertEquals("ARABIC_TRANSLATE", screenArabic?.targetName)

        val gallery = brain.quickLocalIntentMatch("গ্যালারি খোলো")
        assertEquals(CommandIntentType.OPEN_APP, gallery?.intentType)
        assertEquals("gallery", gallery?.targetName)

        val translate = brain.quickLocalIntentMatch("অনুবাদ করে দাও")
        assertEquals(CommandIntentType.TRANSLATION, translate?.intentType)

        assertNull(brain.quickLocalIntentMatch("আজকের আবহাওয়া কেমন?"))
    }

    @Test
    fun accessibilityEmergencyStop_togglesSafely() {
        AriyaAccessibilityService.clearEmergencyStop()
        assertFalse(AriyaAccessibilityService.isEmergencyStopped.value)

        AriyaAccessibilityService.triggerEmergencyStop()
        assertTrue(AriyaAccessibilityService.isEmergencyStopped.value)

        AriyaAccessibilityService.clearEmergencyStop()
        assertFalse(AriyaAccessibilityService.isEmergencyStopped.value)
    }

    @Test
    fun systemInstruction_injectsDeviceClockDateAcrossChatVoiceAndGamePaths() {
        val brain = AriyaBrain()
        val now = Calendar.getInstance()
        val expectedIsoDate = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )
        val expectedBnLine = LocalizedStrings.formatCurrentDateLine(AppLanguage.BENGALI, now)
        val expectedEnLine = LocalizedStrings.formatCurrentDateLine(AppLanguage.ENGLISH, now)

        val chatPrompt = brain.buildSystemInstruction(
            moduleId = AriyaModuleId.CHAT_AI,
            language = AppLanguage.BENGALI,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend"
        )
        assertTrue(chatPrompt.contains(expectedIsoDate))
        assertTrue(chatPrompt.contains(expectedBnLine))
        assertTrue(chatPrompt.contains(expectedEnLine))

        val voicePrompt = brain.buildSystemInstruction(
            moduleId = AriyaModuleId.VOICE_AI,
            language = AppLanguage.ENGLISH,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend"
        )
        assertTrue(voicePrompt.contains(expectedIsoDate))
        assertTrue(voicePrompt.contains(expectedEnLine))

        val gamePrompt = brain.buildSystemInstruction(
            moduleId = AriyaModuleId.GAME_ASSISTANT,
            language = AppLanguage.ARABIC,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend"
        )
        assertTrue(gamePrompt.contains(expectedIsoDate))
        assertTrue(gamePrompt.contains(LocalizedStrings.formatCurrentDateLine(AppLanguage.ARABIC, now)))

        val riyadhDec6 = Calendar.getInstance(TimeZone.getTimeZone("Asia/Riyadh")).apply {
            set(2026, Calendar.DECEMBER, 6, 12, 0, 0)
        }
        val bnRiyadhPrompt = brain.buildSystemInstruction(
            moduleId = AriyaModuleId.CHAT_AI,
            language = AppLanguage.BENGALI,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend",
            uiLanguage = AppLanguage.BENGALI,
            now = riyadhDec6
        )
        assertTrue(bnRiyadhPrompt.contains("আজ রবিবার, ৬ ডিসেম্বর ২০২৬ (Asia/Riyadh)"))
        assertTrue(bnRiyadhPrompt.contains("Today is Sunday, 6 December 2026 (Asia/Riyadh)"))

        val bengaliRegex = Regex("[\\u0980-\\u09FF]")
        val enRiyadhPrompt = brain.buildSystemInstruction(
            moduleId = AriyaModuleId.CHAT_AI,
            language = AppLanguage.ENGLISH,
            voicePersona = null,
            memories = emptyList(),
            userName = "Friend",
            uiLanguage = AppLanguage.ENGLISH,
            now = riyadhDec6
        )
        assertTrue(enRiyadhPrompt.contains("Today is Sunday, 6 December 2026 (Asia/Riyadh)"))
        assertFalse(bengaliRegex.containsMatchIn(enRiyadhPrompt))
    }

    @Test
    fun ageCalculation_from1965_12_27_yields60On2026_12_06_and61AfterDec27() {
        val tz = TimeZone.getTimeZone("Asia/Riyadh")

        val dec6 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 6, 12, 0, 0)
        }
        assertEquals(60, LocalizedStrings.calculateCompletedAge(1965, 12, 27, dec6))

        val dec27 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 27, 12, 0, 0)
        }
        assertEquals(61, LocalizedStrings.calculateCompletedAge(1965, 12, 27, dec27))

        val dec28 = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 28, 12, 0, 0)
        }
        assertEquals(61, LocalizedStrings.calculateCompletedAge(1965, 12, 27, dec28))
    }

    @Test
    fun errorCatalog_coversAll20TypesWithoutBengaliLeakageInEnOrAr() {
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")
        assertEquals(20, com.example.domain.model.ErrorType.entries.size)

        com.example.domain.model.ErrorType.entries.forEach { errorType ->
            AppLanguage.entries.forEach { lang ->
                val p = com.example.domain.model.ErrorCatalog.resolve(errorType, lang)
                assertTrue("Blank message for $errorType in $lang", p.message.isNotBlank())
                assertTrue("Blank actionLabel for $errorType in $lang", p.actionLabel.isNotBlank())
                if (lang != AppLanguage.BENGALI) {
                    assertFalse(
                        "Bengali char leaked in ErrorCatalog($errorType, $lang): ${p.message}",
                        bengaliRegex.containsMatchIn(p.message + " " + p.actionLabel)
                    )
                }
            }
        }
    }

    @Test
    fun voiceConfirmationUseCase_handlesYesNoAndSilenceSafely() {
        val useCase = com.example.domain.usecase.VoiceConfirmationUseCase()
        assertEquals(
            com.example.domain.usecase.VoiceConfirmationDecision.CONFIRMED,
            useCase.parseDecision("হ্যাঁ")
        )
        assertEquals(
            com.example.domain.usecase.VoiceConfirmationDecision.CONFIRMED,
            useCase.parseDecision("Yes confirm")
        )
        assertEquals(
            com.example.domain.usecase.VoiceConfirmationDecision.CANCELLED,
            useCase.parseDecision("না")
        )
        assertEquals(
            com.example.domain.usecase.VoiceConfirmationDecision.CANCELLED,
            useCase.parseDecision("")
        )
        assertEquals(
            com.example.domain.usecase.VoiceConfirmationDecision.CANCELLED,
            useCase.parseDecision(null)
        )
    }

    @Test
    fun gameVisualGuide_parsesThreePartStructureCleanly() {
        val rawBn = """
            লক্ষ্য: লাল ডোরাকাটা টাইলস মিলিয়ে স্কোর বাড়ানো
            পরের ধাপ: বাম দিকের নীল রত্নটি ডানে সরান
            সতর্কতা: সীমিত মুভ বাকি আছে, আগে নিচের সারি দেখুন
        """.trimIndent()
        val guide = com.example.domain.model.GameVisualGuide.fromVisionResponse(rawBn, AppLanguage.BENGALI)
        assertEquals("লাল ডোরাকাটা টাইলস মিলিয়ে স্কোর বাড়ানো", guide.goal)
        assertEquals("বাম দিকের নীল রত্নটি ডানে সরান", guide.nextStep)
        assertEquals("সীমিত মুভ বাকি আছে, আগে নিচের সারি দেখুন", guide.warning)
        assertEquals(listOf("বাম দিকের নীল রত্নটি ডানে সরান"), guide.nextSteps)
        assertEquals(listOf("সীমিত মুভ বাকি আছে, আগে নিচের সারি দেখুন"), guide.warnings)
    }

    @Test
    fun gameGuidanceEngine_detectsLanguageViaUnicodeAccurately() {
        val engine = com.example.domain.GameGuidanceEngine(null)
        assertEquals(AppLanguage.BENGALI, engine.detectLanguage("গেমের স্ক্রিন বুঝিয়ে দাও"))
        assertEquals(AppLanguage.BENGALI, engine.detectLanguage("লেআউট টিপস দাও"))
        assertEquals(AppLanguage.ARABIC, engine.detectLanguage("اشرح شاشة اللعبة"))
        assertEquals(AppLanguage.ARABIC, engine.detectLanguage("نصائح التخطيط"))
        assertEquals(AppLanguage.ENGLISH, engine.detectLanguage("Explain current screen"))
        assertEquals(AppLanguage.ENGLISH, engine.detectLanguage("Start game mode"))
    }

    @Test
    fun gameGuidanceEngine_classifiesAllIntentsAndPermittedActions() {
        val engine = com.example.domain.GameGuidanceEngine(null)

        // START_GAME_MODE
        val startBn = engine.process("গেম মোড চালু করো")
        assertEquals(com.example.domain.model.GameGuidanceIntent.START_GAME_MODE, startBn.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.NONE, startBn.permittedAction)

        val startEn = engine.process("start game mode")
        assertEquals(com.example.domain.model.GameGuidanceIntent.START_GAME_MODE, startEn.intent)

        // STOP_GAME_MODE
        val stopBn = engine.process("গেম মোড বন্ধ করো")
        assertEquals(com.example.domain.model.GameGuidanceIntent.STOP_GAME_MODE, stopBn.intent)

        val stopEn = engine.process("stop game mode")
        assertEquals(com.example.domain.model.GameGuidanceIntent.STOP_GAME_MODE, stopEn.intent)

        // EXPLAIN_SCREEN
        val explainBn = engine.process("স্ক্রিনটা বুঝিয়ে বলো")
        assertEquals(com.example.domain.model.GameGuidanceIntent.EXPLAIN_SCREEN, explainBn.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.EXPLAIN_CURRENT_SCREEN, explainBn.permittedAction)

        // SHOW_SETTINGS
        val settingsBn = engine.process("গেম সেটিংস দেখাও")
        assertEquals(com.example.domain.model.GameGuidanceIntent.SHOW_SETTINGS, settingsBn.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.OPEN_GAME_SETTINGS, settingsBn.permittedAction)

        // LAYOUT_TIPS
        val layoutEn = engine.process("layout tips")
        assertEquals(com.example.domain.model.GameGuidanceIntent.LAYOUT_TIPS, layoutEn.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.SHOW_LAYOUT_TIPS, layoutEn.permittedAction)
        assertNotNull(layoutEn.guide)
        assertTrue(layoutEn.guide!!.warnings.any { it.contains("manual") })

        // OPEN_GAME
        val openEn = engine.process("open game Subway Surfers")
        assertEquals(com.example.domain.model.GameGuidanceIntent.OPEN_GAME, openEn.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.OPEN_GAME, openEn.permittedAction)
        assertEquals("Subway Surfers", openEn.actionParam)

        // UNKNOWN
        val unknown = engine.process("tell me a random story")
        assertEquals(com.example.domain.model.GameGuidanceIntent.UNKNOWN, unknown.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.NONE, unknown.permittedAction)
    }

    @Test
    fun gameGuidanceEngine_honestlyRefusesWhenFlagSecureIsActive() {
        val engine = com.example.domain.GameGuidanceEngine(null)
        val secureScreen = com.example.domain.model.ScreenSummary(hasSecureFlag = true)

        val resBn = engine.process("স্ক্রিনটা বুঝিয়ে বলো", secureScreen)
        assertEquals(com.example.domain.model.GameGuidanceIntent.EXPLAIN_SCREEN, resBn.intent)
        assertEquals(com.example.domain.model.GamePermittedAction.NONE, resBn.permittedAction)
        assertTrue(resBn.spokenReply.contains("FLAG_SECURE") || resBn.spokenReply.contains("সুরক্ষিত"))
        assertTrue(resBn.spokenReply.contains("বর্ণনা"))

        val resEn = engine.process("explain screen", secureScreen)
        assertEquals(com.example.domain.model.GamePermittedAction.NONE, resEn.permittedAction)
        assertTrue(resEn.spokenReply.contains("FLAG_SECURE") || resEn.spokenReply.contains("protected"))
        assertTrue(resEn.spokenReply.contains("describe"))
    }
}
