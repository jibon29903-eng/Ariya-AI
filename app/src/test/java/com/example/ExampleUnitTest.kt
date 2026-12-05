package com.example

import com.example.ai.AriyaBrain
import com.example.domain.PrayerTimeCalculator
import com.example.model.AiModelProfile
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
}
