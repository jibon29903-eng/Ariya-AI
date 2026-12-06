package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.speech.SpeechRecognizer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AriyaBrain
import com.example.data.local.AriyaDatabase
import com.example.data.repository.SecurityLogRepository
import com.example.data.repository.ShortcutRepository
import com.example.domain.AndroidActionEngine
import com.example.domain.AppTargetId
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.ExtendedUiStrings
import com.example.domain.GameAssistantManager
import com.example.domain.LocalizedStrings
import com.example.domain.UiStrings
import com.example.domain.UniversalAppAutomationEngine
import com.example.model.AppLanguage
import com.example.model.CommandIntentType
import com.example.model.GameVoiceAction
import com.example.security.SecureVault
import com.example.service.AriyaWakeWordService
import com.example.service.WakeEngineState
import com.example.voice.AriyaSpeechManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string and v5_0 version from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Ariya AI", appName)
        assertEquals(7, BuildConfig.VERSION_CODE)
        assertEquals("5.0", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `secureVault hashes and verifies app lock PIN safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = SecureVault(context)
        vault.clearAll()

        assertFalse(vault.hasAppLockPin())
        assertFalse(vault.setAppLockPin("123"))
        assertTrue(vault.setAppLockPin("4589"))
        assertTrue(vault.hasAppLockPin())
        assertTrue(vault.verifyAppLockPin("4589"))
        assertFalse(vault.verifyAppLockPin("1111"))
    }

    @Test
    fun `room v2 shortcuts and security logs CRUD works`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AriyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val shortcutRepo = ShortcutRepository(db.shortcutDao())
            shortcutRepo.ensureSeeded()
            val seeded = shortcutRepo.shortcuts.first()
            assertEquals(5, seeded.size)

            shortcutRepo.addShortcut("টেস্ট শর্টকাট", "গ্যালারি খোলো", "mobile_control", false)
            val afterAdd = shortcutRepo.shortcuts.first()
            assertEquals(6, afterAdd.size)

            val added = afterAdd.first { it.title == "টেস্ট শর্টকাট" }
            shortcutRepo.setEnabled(added.id, false)
            assertFalse(shortcutRepo.shortcuts.first().first { it.id == added.id }.isEnabled)
            shortcutRepo.deleteShortcut(added.id)
            assertEquals(5, shortcutRepo.shortcuts.first().size)

            val logRepo = SecurityLogRepository(db.securityLogDao())
            logRepo.log("LOCK", "পিন চালু", "টেস্ট লগ")
            val logs = logRepo.logs.first()
            assertEquals(1, logs.size)
            assertEquals("LOCK", logs.first().category)
            logRepo.clearLogs()
            assertTrue(logRepo.logs.first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `english and arabic localization dictionaries have zero leaked bengali text`() {
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")

        listOf(AppLanguage.ENGLISH, AppLanguage.ARABIC).forEach { lang ->
            val ui = LocalizedStrings.forLanguage(lang)
            UiStrings::class.java.declaredFields
                .filter { it.type == String::class.java }
                .forEach { field ->
                    field.isAccessible = true
                    val value = field.get(ui) as String
                    assertTrue("${field.name} blank for $lang", value.isNotBlank())
                    assertFalse(
                        "Bengali character leaked in UiStrings.${field.name} for $lang: $value",
                        bengaliRegex.containsMatchIn(value)
                    )
                }

            val ext = ExtendedLocalizedStrings.forLanguage(lang)
            ExtendedUiStrings::class.java.declaredFields
                .filter { it.type == String::class.java }
                .forEach { field ->
                    field.isAccessible = true
                    val value = field.get(ext) as String
                    assertTrue("${field.name} blank for $lang", value.isNotBlank())
                    assertFalse(
                        "Bengali character leaked in ExtendedUiStrings.${field.name} for $lang: $value",
                        bengaliRegex.containsMatchIn(value)
                    )
                }
        }
    }

    @Test
    fun `wake word matcher detects english and bengali wake phrases and extracts command`() {
        assertTrue(AriyaWakeWordService.isWakeWordMatch("Hello ARIYA"))
        assertTrue(AriyaWakeWordService.isWakeWordMatch("হ্যালো আরিয়া"))
        assertTrue(AriyaWakeWordService.isWakeWordMatch("Hello Ariya open settings"))
        assertEquals("open settings", AriyaWakeWordService.extractPostWakeCommand("Hello ARIYA, open settings"))
        assertFalse(AriyaWakeWordService.isWakeWordMatch("Good morning everyone"))
    }

    @Test
    fun `universal app automation builds safe confirmation plans for facebook and instagram`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")

        val fbPlan = UniversalAppAutomationEngine.createPlan(
            context = context,
            target = AppTargetId.FACEBOOK,
            captionText = "Morning reflection #ARIYA",
            mediaUri = null,
            mimeType = "text/plain",
            language = AppLanguage.ENGLISH
        )
        assertTrue(fbPlan.requiresUserConfirmation)
        assertEquals(4, fbPlan.steps.size)
        assertTrue(fbPlan.steps.none { bengaliRegex.containsMatchIn(it.title + it.detail) })

        val igPlan = UniversalAppAutomationEngine.createPlan(
            context = context,
            target = AppTargetId.INSTAGRAM,
            captionText = "Daily Reel Hook #Reels",
            mediaUri = null,
            mimeType = "video/*",
            language = AppLanguage.ARABIC
        )
        assertTrue(igPlan.requiresUserConfirmation)
        assertEquals(4, igPlan.steps.size)
        assertTrue(igPlan.steps.none { bengaliRegex.containsMatchIn(it.title + it.detail) })
    }

    @Test
    fun `wake word service stays honest on start, caps retries at 5, and recovers via manual retry`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)

        val controller = Robolectric.buildService(AriyaWakeWordService::class.java).create()
        val service = controller.get()
        try {
            val startIntent = Intent(app, AriyaWakeWordService::class.java).apply {
                action = AriyaWakeWordService.ACTION_START
            }
            service.onStartCommand(startIntent, 0, 1)
            assertTrue(AriyaWakeWordService.isRunning.value)
            // Must NOT fake LISTENING before onReadyForSpeech
            assertFalse(AriyaWakeWordService.isListeningForWake.value)
            assertEquals(WakeEngineState.STARTING, AriyaWakeWordService.engineState.value)

            // 1st ERROR_SERVER_DISCONNECTED (11) -> schedules 500ms, stays RECONNECTING, no red error
            service.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
            assertTrue(AriyaWakeWordService.isRunning.value)
            assertTrue(AriyaWakeWordService.isReconnecting.value)
            assertEquals(WakeEngineState.RECONNECTING, AriyaWakeWordService.engineState.value)
            assertEquals(1, AriyaWakeWordService.consecutiveFailures.value)
            assertEquals(500L, AriyaWakeWordService.currentBackoffMs.value)
            assertNull(AriyaWakeWordService.wakeErrorAfterRetries.value)
            assertTrue(
                Shadows.shadowOf(Looper.getMainLooper()).nextScheduledTaskTime > java.time.Duration.ZERO
            )

            // 2nd..4th failures -> exponential backoff 1000, 2000, 4000
            service.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
            assertEquals(1000L, AriyaWakeWordService.currentBackoffMs.value)
            assertEquals(WakeEngineState.RECONNECTING, AriyaWakeWordService.engineState.value)
            assertNull(AriyaWakeWordService.wakeErrorAfterRetries.value)

            service.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
            assertEquals(2000L, AriyaWakeWordService.currentBackoffMs.value)
            assertNull(AriyaWakeWordService.wakeErrorAfterRetries.value)

            service.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
            assertEquals(4000L, AriyaWakeWordService.currentBackoffMs.value)
            assertNull(AriyaWakeWordService.wakeErrorAfterRetries.value)

            // 5th failure STOPS infinite retry loop cleanly and transitions to FAILED
            service.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
            assertEquals(5, AriyaWakeWordService.consecutiveFailures.value)
            assertFalse(AriyaWakeWordService.isReconnecting.value)
            assertFalse(AriyaWakeWordService.isListeningForWake.value)
            assertFalse(service.shouldKeepListening)
            assertEquals(WakeEngineState.FAILED, AriyaWakeWordService.engineState.value)
            assertEquals(SpeechRecognizer.ERROR_SERVER_DISCONNECTED, AriyaWakeWordService.wakeErrorAfterRetries.value)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(6000))
            assertEquals(WakeEngineState.FAILED, AriyaWakeWordService.engineState.value)
            assertEquals(5, AriyaWakeWordService.consecutiveFailures.value)
            assertFalse(AriyaWakeWordService.isReconnecting.value)

            // Manual Retry resets failures, clears error, and moves back to STARTING
            val retryIntent = Intent(app, AriyaWakeWordService::class.java).apply {
                action = AriyaWakeWordService.ACTION_RETRY
            }
            service.onStartCommand(retryIntent, 0, 2)
            assertEquals(0, AriyaWakeWordService.consecutiveFailures.value)
            assertNull(AriyaWakeWordService.wakeErrorAfterRetries.value)
            assertTrue(service.shouldKeepListening)
            assertEquals(WakeEngineState.STARTING, AriyaWakeWordService.engineState.value)

            // Successful listen resets backoff back to 500ms and clears failure count & error
            service.handleRecognitionResults(listOf("hello ariya"))
            assertEquals(500L, AriyaWakeWordService.currentBackoffMs.value)
            assertEquals(0, AriyaWakeWordService.consecutiveFailures.value)
            assertFalse(AriyaWakeWordService.isReconnecting.value)
            assertNull(AriyaWakeWordService.wakeErrorAfterRetries.value)

            // Stopping the service halts cleanly, cancels pending callbacks, and clears state
            val stopIntent = Intent(app, AriyaWakeWordService::class.java).apply {
                action = AriyaWakeWordService.ACTION_STOP
            }
            service.onStartCommand(stopIntent, 0, 3)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(6000))
            assertFalse(AriyaWakeWordService.isRunning.value)
            assertFalse(AriyaWakeWordService.isReconnecting.value)
            assertEquals(WakeEngineState.STOPPED, AriyaWakeWordService.engineState.value)
            assertEquals(0, AriyaWakeWordService.consecutiveFailures.value)
            assertEquals(
                java.time.Duration.ZERO,
                Shadows.shadowOf(Looper.getMainLooper()).nextScheduledTaskTime
            )
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `speech manager suppresses red error while auto-reconnecting and surfaces error after 5 failures`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AriyaSpeechManager(context)
        try {
            manager.startListening(AppLanguage.ENGLISH) { }
            // Errors 1..4 trigger reconnecting with no red error
            repeat(4) { idx ->
                manager.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
                assertEquals(idx + 1, manager.consecutiveFailures.value)
                assertTrue(manager.isReconnecting.value)
                assertNull(manager.speechError.value)
            }
            // Error 5 stops auto-retry and exposes error message for Retry UI
            manager.handleRecognitionError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
            assertEquals(5, manager.consecutiveFailures.value)
            assertFalse(manager.isReconnecting.value)
            assertNotNull(manager.speechError.value)

            manager.clearError()
            assertNull(manager.speechError.value)
            assertEquals(0, manager.consecutiveFailures.value)
        } finally {
            manager.destroy()
        }
    }

    @Test
    fun `ariya brain routes universal game voice commands across languages`() {
        val brain = AriyaBrain()

        val startBn = brain.quickLocalIntentMatch("Game Mode চালু করো", AppLanguage.BENGALI)
        assertEquals(CommandIntentType.GAME_ASSISTANT, startBn?.intentType)
        assertEquals(GameVoiceAction.START_GAME_MODE.name, startBn?.targetName)

        val stopBn = brain.quickLocalIntentMatch("Game Mode বন্ধ করো", AppLanguage.BENGALI)
        assertEquals(CommandIntentType.GAME_ASSISTANT, stopBn?.intentType)
        assertEquals(GameVoiceAction.STOP_GAME_MODE.name, stopBn?.targetName)

        val whatToDo = brain.quickLocalIntentMatch("এই গেমে কী করতে হবে?", AppLanguage.BENGALI)
        assertEquals(CommandIntentType.GAME_ASSISTANT, whatToDo?.intentType)
        assertEquals(GameVoiceAction.WHAT_TO_DO.name, whatToDo?.targetName)

        val settingsBn = brain.quickLocalIntentMatch("গেমের সেটিংস দেখাও", AppLanguage.BENGALI)
        assertEquals(CommandIntentType.GAME_ASSISTANT, settingsBn?.intentType)
        assertEquals(GameVoiceAction.SHOW_SETTINGS.name, settingsBn?.targetName)

        val explainBn = brain.quickLocalIntentMatch("স্ক্রিনটা বুঝিয়ে বলো", AppLanguage.BENGALI)
        assertEquals(CommandIntentType.GAME_ASSISTANT, explainBn?.intentType)
        assertEquals(GameVoiceAction.EXPLAIN_SCREEN.name, explainBn?.targetName)

        val startEn = brain.quickLocalIntentMatch("Start Game Mode", AppLanguage.ENGLISH)
        assertEquals(CommandIntentType.GAME_ASSISTANT, startEn?.intentType)
        assertEquals(GameVoiceAction.START_GAME_MODE.name, startEn?.targetName)
    }

    @Test
    fun `game assistant manager tracks game mode and keeps EN and AR prompts clean`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = GameAssistantManager(context, AndroidActionEngine(context))
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")

        manager.setManualGame("Ludo Star")
        assertEquals("Ludo Star", manager.activeGame.value?.label)
        assertTrue(manager.activeGame.value?.isManualEntry == true)

        manager.startGameMode()
        assertTrue(manager.isGameModeActive.value)

        val enPrompt = manager.buildScreenVisionPrompt(AppLanguage.ENGLISH, focusOnMission = true)
        assertTrue(enPrompt.contains("Ludo Star"))
        assertFalse(bengaliRegex.containsMatchIn(enPrompt))

        val arPrompt = manager.buildScreenVisionPrompt(AppLanguage.ARABIC, focusOnMission = false)
        assertTrue(arPrompt.contains("Ludo Star"))
        assertFalse(bengaliRegex.containsMatchIn(arPrompt))

        manager.stopGameMode()
        assertFalse(manager.isGameModeActive.value)
    }
}
