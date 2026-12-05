package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AriyaDatabase
import com.example.data.repository.SecurityLogRepository
import com.example.data.repository.ShortcutRepository
import com.example.security.SecureVault
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Ariya AI", appName)
        assertEquals(4, BuildConfig.VERSION_CODE)
        assertEquals("3.1", BuildConfig.VERSION_NAME)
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
}
