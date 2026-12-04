package com.example

import com.example.domain.PrayerTimeCalculator
import com.example.security.SensitiveDataFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
}
