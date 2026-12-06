package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationSessionEntity
import com.example.data.local.CustomShortcutEntity
import com.example.data.local.ExpenseDao
import com.example.data.local.ExpenseEntity
import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntity
import com.example.data.local.PlannerDao
import com.example.data.local.PlannerTaskEntity
import com.example.data.local.PluginDao
import com.example.data.local.PluginStateEntity
import com.example.data.local.PrivacyLogDao
import com.example.data.local.PrivacyUsageLogEntity
import com.example.data.local.RoutineDao
import com.example.data.local.RoutineEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.SecurityLogDao
import com.example.data.local.ShortcutDao
import com.example.data.local.TradingDao
import com.example.data.local.TradingEntryEntity
import com.example.model.AriyaModuleId
import com.example.model.AriyaPluginSpec
import com.example.security.SensitiveDataFilter
import kotlinx.coroutines.flow.Flow

class ChatRepository(private val chatDao: ChatDao) {
    val sessions: Flow<List<ConversationSessionEntity>> = chatDao.observeSessions()

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(sessionId)

    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesOnce(sessionId)

    suspend fun createSession(title: String, moduleId: String, languageCode: String): Long {
        val now = System.currentTimeMillis()
        return chatDao.insertSession(
            ConversationSessionEntity(
                title = title,
                moduleId = moduleId,
                languageCode = languageCode,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun addMessage(
        sessionId: Long,
        role: String,
        text: String,
        isError: Boolean = false,
        moduleTag: String = "chat_ai"
    ): Long {
        val now = System.currentTimeMillis()
        chatDao.touchSession(sessionId, now)
        return chatDao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                text = text,
                timestamp = now,
                isError = isError,
                moduleTag = moduleTag
            )
        )
    }

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        chatDao.updateSessionTitle(sessionId, title.take(48), System.currentTimeMillis())
    }

    suspend fun deleteMessage(messageId: Long) = chatDao.deleteMessage(messageId)

    suspend fun clearSessionMessages(sessionId: Long) = chatDao.clearMessagesForSession(sessionId)

    suspend fun deleteSession(sessionId: Long) = chatDao.deleteSession(sessionId)

    suspend fun deleteAllSessions() = chatDao.deleteAllSessions()
}

sealed interface MemorySaveResult {
    data object Saved : MemorySaveResult
    data class Blocked(val reason: String) : MemorySaveResult
}

class MemoryRepository(private val memoryDao: MemoryDao) {
    val memories: Flow<List<MemoryEntity>> = memoryDao.observeAllMemories()

    suspend fun getMemoriesOnce(): List<MemoryEntity> = memoryDao.getMemoriesOnce()

    suspend fun addMemory(
        title: String,
        content: String,
        category: String,
        enforceSensitiveGuard: Boolean
    ): MemorySaveResult {
        if (enforceSensitiveGuard) {
            val blocked = SensitiveDataFilter.getBlockedReason("$title $content")
            if (blocked != null) return MemorySaveResult.Blocked(blocked)
        }
        val now = System.currentTimeMillis()
        memoryDao.insertMemory(
            MemoryEntity(
                title = title.trim(),
                content = content.trim(),
                category = category.trim().ifEmpty { "General" },
                createdAt = now,
                updatedAt = now
            )
        )
        return MemorySaveResult.Saved
    }

    suspend fun updateMemory(
        memory: MemoryEntity,
        title: String,
        content: String,
        category: String,
        enforceSensitiveGuard: Boolean
    ): MemorySaveResult {
        if (enforceSensitiveGuard) {
            val blocked = SensitiveDataFilter.getBlockedReason("$title $content")
            if (blocked != null) return MemorySaveResult.Blocked(blocked)
        }
        memoryDao.updateMemory(
            memory.copy(
                title = title.trim(),
                content = content.trim(),
                category = category.trim().ifEmpty { "General" },
                updatedAt = System.currentTimeMillis()
            )
        )
        return MemorySaveResult.Saved
    }

    suspend fun deleteMemory(id: Long) = memoryDao.deleteMemoryById(id)

    suspend fun clearAllMemories() = memoryDao.clearAllMemories()
}

class PlannerRepository(private val plannerDao: PlannerDao) {
    val tasks: Flow<List<PlannerTaskEntity>> = plannerDao.observeTasks()

    suspend fun addTask(title: String, category: String, scheduledTime: String) {
        plannerDao.insertTask(
            PlannerTaskEntity(
                title = title.trim(),
                category = category,
                scheduledTime = scheduledTime.trim().ifEmpty { "Anytime" }
            )
        )
    }

    suspend fun toggleTask(id: Long, completed: Boolean) = plannerDao.setTaskCompleted(id, completed)

    suspend fun deleteTask(id: Long) = plannerDao.deleteTask(id)

    suspend fun clearAllTasks() = plannerDao.clearAllTasks()
}

class TradingRepository(private val tradingDao: TradingDao) {
    fun observeDayEntries(dayKey: String): Flow<List<TradingEntryEntity>> =
        tradingDao.observeEntriesForDay(dayKey)

    val recentEntries: Flow<List<TradingEntryEntity>> = tradingDao.observeRecentEntries()

    suspend fun logEntry(entry: TradingEntryEntity) = tradingDao.insertEntry(entry)

    suspend fun deleteEntry(id: Long) = tradingDao.deleteEntry(id)

    suspend fun clearAll() = tradingDao.clearAllEntries()
}

class ExpenseRepository(private val expenseDao: ExpenseDao) {
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.observeAllExpenses()

    suspend fun addExpense(title: String, amount: Double, category: String, isIncome: Boolean, note: String) {
        expenseDao.insertExpense(
            ExpenseEntity(
                title = title.trim(),
                amount = amount,
                category = category,
                isIncome = isIncome,
                note = note.trim()
            )
        )
    }

    suspend fun deleteExpense(id: Long) = expenseDao.deleteExpense(id)

    suspend fun clearAll() = expenseDao.clearAllExpenses()
}

class PluginRepository(private val pluginDao: PluginDao) {
    val catalog: List<AriyaPluginSpec> = listOf(
        AriyaPluginSpec(
            moduleId = AriyaModuleId.CHAT_AI,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "মূল কথোপকথন ও প্রশ্নোত্তর ইঞ্জিন",
            capabilitySummaryEn = "Core conversational AI engine",
            isCoreAlwaysOn = true
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.VOICE_AI,
            declaredPermissions = listOf("RECORD_AUDIO", "INTERNET"),
            capabilitySummaryBn = "মাইক্রোফোন ইনপুট ও বাংলা/ইংরেজি/আরবি কণ্ঠস্বর",
            capabilitySummaryEn = "Speech recognition & spoken responses"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.CONTENT_GENERATOR,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "সোশ্যাল ক্যাপশন, হ্যাশট্যাগ, মেসেজ ও পুনর্লিখন স্টুডিও",
            capabilitySummaryEn = "AI Content Studio for captions, messages & summaries"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.MULTI_APP_WORKFLOW,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "ফাইল/ভিডিও বাছাই থেকে ক্যাপশন তৈরি ও অ্যাপে শেয়ার ওয়ার্কফ্লো",
            capabilitySummaryEn = "Cross-app guided workflow engine"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.CUSTOM_SHORTCUTS,
            declaredPermissions = listOf("LOCAL_STORAGE"),
            capabilitySummaryBn = "নিজস্ব কমান্ড শর্টকাট ও ম্যাক্রো তৈরি এবং পরিচালনা",
            capabilitySummaryEn = "User-defined shortcuts & automation macros"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.FLOATING_BUBBLE,
            declaredPermissions = listOf("SYSTEM_ALERT_WINDOW"),
            capabilitySummaryBn = "অন্য অ্যাপের ওপর ছোট ভাসমান অ্যাসিস্ট্যান্ট বাবল",
            capabilitySummaryEn = "Optional movable floating assistant overlay"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.MOBILE_CONTROL,
            declaredPermissions = listOf("READ_CONTACTS", "CALL_PHONE", "QUERY_ALL_PACKAGES"),
            capabilitySummaryBn = "অ্যাপ খোলা, সিস্টেম সেটিংস, কল ও হোয়াটসঅ্যাপ অ্যাসিস্ট্যান্ট",
            capabilitySummaryEn = "App launcher, system settings, call & WhatsApp assistant"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.SCREEN_INTELLIGENCE,
            declaredPermissions = listOf("MEDIA_PROJECTION", "BIND_ACCESSIBILITY_SERVICE", "INTERNET"),
            capabilitySummaryBn = "অনুমোদিত স্ক্রিন বিশ্লেষণ, আরবি অনুবাদ ও অ্যাসিস্টিভ অ্যাকশন",
            capabilitySummaryEn = "User-approved screen analysis & assistive accessibility controls"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.PERMISSION_DASHBOARD,
            declaredPermissions = listOf("LOCAL_STORAGE"),
            capabilitySummaryBn = "সকল পারমিশন নিয়ন্ত্রণ ও জরুরি স্টপ প্যানেল",
            capabilitySummaryEn = "Permissions audit, feature toggles & emergency stop",
            isCoreAlwaysOn = true
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.TRANSLATION_AI,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "আরবি ↔ বাংলা অনুবাদ ও সৌদি কর্মক্ষেত্র সহায়তা",
            capabilitySummaryEn = "Arabic-Bengali translation & Saudi workplace guide"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.CAMERA_AI,
            declaredPermissions = listOf("CAMERA", "INTERNET"),
            capabilitySummaryBn = "ছবি বিশ্লেষণ করে বাংলায় সহজ ব্যাখ্যা",
            capabilitySummaryEn = "Image & document vision explanation"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.MEMORY,
            declaredPermissions = listOf("LOCAL_STORAGE"),
            capabilitySummaryBn = "ব্যক্তিগত পছন্দ ও নোট লোকাল ডেটাবেসে সংরক্ষণ",
            capabilitySummaryEn = "Private local memory vault"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.DAILY_PLANNER,
            declaredPermissions = listOf("LOCAL_STORAGE"),
            capabilitySummaryBn = "দৈনিক কাজের তালিকা ও নামাজের সময়সূচি",
            capabilitySummaryEn = "Daily tasks & manual-city prayer times"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.LEARNING_TUTOR,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "বিষয়ভিত্তিক টিউশন, সহজ ব্যাখ্যা ও কুইজ",
            capabilitySummaryEn = "Structured topic tutor & practice quizzes"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.JOB_ASSISTANT,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "সিভি ড্রাফট, ইন্টারভিউ প্রশ্ন ও পেশাদার প্রস্তুতি",
            capabilitySummaryEn = "CV drafting & interview preparation"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.EXPENSE_MANAGER,
            declaredPermissions = listOf("LOCAL_STORAGE", "INTERNET"),
            capabilitySummaryBn = "আয়-ব্যয় ট্র্যাকার ও AI সঞ্চয় পরামর্শ",
            capabilitySummaryEn = "Expense ledger & AI budget insight"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.TRAVEL_ASSISTANT,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "ভ্রমণ রুট, প্যাকিং তালিকা ও দরকারি বাক্য",
            capabilitySummaryEn = "Travel checklists & local phrase guide"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.SMART_WRITER,
            declaredPermissions = listOf("INTERNET"),
            capabilitySummaryBn = "মেসেজ, ইমেইল ও আবেদনপত্র সুন্দরভাবে লেখা",
            capabilitySummaryEn = "Polite message & email composer"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.GAME_ASSISTANT,
            declaredPermissions = listOf("MEDIA_PROJECTION", "SYSTEM_ALERT_WINDOW"),
            capabilitySummaryBn = "যেকোনো অ্যান্ড্রয়েড গেমে স্ক্রিন বুঝে ভয়েস গাইড ও নিরাপদ সহায়তা",
            capabilitySummaryEn = "Universal game screen guide, voice coaching & safe controls"
        ),
        AriyaPluginSpec(
            moduleId = AriyaModuleId.TRADING_GUARD,
            declaredPermissions = listOf("LOCAL_STORAGE"),
            capabilitySummaryBn = "Quotex Real Market শিক্ষামূলক অনুশীলন ও রিস্ক গার্ড",
            capabilitySummaryEn = "Educational Quotex practice & strict risk control"
        )
    )

    val pluginStates: Flow<List<PluginStateEntity>> = pluginDao.observePluginStates()

    suspend fun ensureSeeded() {
        val defaults = catalog.map { spec ->
            PluginStateEntity(
                pluginId = spec.moduleId.id,
                isEnabled = true,
                permissionApproved = spec.moduleId.requiresSensitivePermission == null
            )
        }
        pluginDao.insertAllIgnore(defaults)
    }

    suspend fun setPluginState(pluginId: String, enabled: Boolean, permissionApproved: Boolean) {
        pluginDao.upsertPluginState(
            PluginStateEntity(
                pluginId = pluginId,
                isEnabled = enabled,
                permissionApproved = permissionApproved,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}

class ShortcutRepository(private val shortcutDao: ShortcutDao) {
    val shortcuts: Flow<List<CustomShortcutEntity>> = shortcutDao.observeShortcuts()

    suspend fun ensureSeeded() {
        if (shortcutDao.countShortcuts() > 0) return
        val defaults = listOf(
            CustomShortcutEntity(
                title = "আমার দৈনিক সহায়ক খুলুন",
                commandText = "দৈনিক পরিকল্পনা ও নামাজের সূচি দেখাও",
                moduleId = AriyaModuleId.DAILY_PLANNER.id,
                requiresConfirmation = false
            ),
            CustomShortcutEntity(
                title = "গ্যালারি ওপেন করুন",
                commandText = "গ্যালারি খোলো",
                moduleId = AriyaModuleId.MOBILE_CONTROL.id,
                requiresConfirmation = false
            ),
            CustomShortcutEntity(
                title = "ভয়েস অ্যাসিস্ট্যান্ট শুরু করুন",
                commandText = "ভয়েস অ্যাসিস্ট্যান্ট চালু করো",
                moduleId = AriyaModuleId.VOICE_AI.id,
                requiresConfirmation = false
            ),
            CustomShortcutEntity(
                title = "আরবি লেখা অনুবাদ করুন",
                commandText = "আরবি-বাংলা অনুবাদক খোলো",
                moduleId = AriyaModuleId.TRANSLATION_AI.id,
                requiresConfirmation = false
            ),
            CustomShortcutEntity(
                title = "মেসেজ প্রস্তুত করুন",
                commandText = "একটি ভদ্র হোয়াটসঅ্যাপ মেসেজ তৈরি করো",
                moduleId = AriyaModuleId.CONTENT_GENERATOR.id,
                requiresConfirmation = true
            )
        )
        defaults.forEach { shortcutDao.insertShortcut(it) }
    }

    suspend fun addShortcut(
        title: String,
        commandText: String,
        moduleId: String,
        requiresConfirmation: Boolean
    ) {
        val now = System.currentTimeMillis()
        shortcutDao.insertShortcut(
            CustomShortcutEntity(
                title = title.trim(),
                commandText = commandText.trim(),
                moduleId = moduleId,
                isEnabled = true,
                requiresConfirmation = requiresConfirmation,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateShortcut(
        shortcut: CustomShortcutEntity,
        title: String,
        commandText: String,
        requiresConfirmation: Boolean
    ) {
        shortcutDao.updateShortcut(
            shortcut.copy(
                title = title.trim(),
                commandText = commandText.trim(),
                requiresConfirmation = requiresConfirmation,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        shortcutDao.setShortcutEnabled(id, enabled, System.currentTimeMillis())
    }

    suspend fun recordUsage(id: Long) {
        shortcutDao.incrementUsage(id, System.currentTimeMillis())
    }

    suspend fun deleteShortcut(id: Long) {
        shortcutDao.deleteShortcut(id)
    }

    suspend fun clearAll() {
        shortcutDao.clearAllShortcuts()
    }
}

class SecurityLogRepository(private val securityLogDao: SecurityLogDao) {
    val logs: Flow<List<SecurityAuditLogEntity>> = securityLogDao.observeLogs()

    suspend fun log(category: String, titleBn: String, detailBn: String) {
        securityLogDao.insertLog(
            SecurityAuditLogEntity(
                category = category,
                titleBn = titleBn,
                detailBn = detailBn
            )
        )
    }

    suspend fun clearLogs() {
        securityLogDao.clearLogs()
    }
}

class RoutineRepository(private val routineDao: RoutineDao) {
    val routines: Flow<List<RoutineEntity>> = routineDao.observeRoutines()

    suspend fun ensureSeeded() {
        if (routineDao.countRoutines() > 0) return
        val now = System.currentTimeMillis()
        routineDao.insertRoutine(
            RoutineEntity(
                title = "সকালের রুটিন (Morning Routine)",
                triggerPhrase = "সকালের রুটিন",
                targetLanguageCode = "bn",
                readTimeAndWeatherInfo = true,
                appNamesCsv = "WhatsApp, YouTube",
                isEnabled = true,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun getEnabledRoutinesOnce(): List<RoutineEntity> = routineDao.getEnabledRoutinesOnce()

    suspend fun findMatchingRoutine(query: String): RoutineEntity? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        return routineDao.getEnabledRoutinesOnce().firstOrNull { routine ->
            val t = routine.triggerPhrase.trim().lowercase()
            val title = routine.title.trim().lowercase()
            (t.isNotEmpty() && (q.contains(t) || t.contains(q))) ||
                (title.isNotEmpty() && q.contains(title)) ||
                ("morning routine" in q && "সকালের রুটিন" in title)
        }
    }

    suspend fun addRoutine(
        title: String,
        triggerPhrase: String,
        targetLanguageCode: String,
        readTimeAndWeatherInfo: Boolean,
        appNamesCsv: String
    ): Long {
        val now = System.currentTimeMillis()
        return routineDao.insertRoutine(
            RoutineEntity(
                title = title.trim(),
                triggerPhrase = triggerPhrase.trim().ifEmpty { title.trim() },
                targetLanguageCode = targetLanguageCode,
                readTimeAndWeatherInfo = readTimeAndWeatherInfo,
                appNamesCsv = appNamesCsv.trim(),
                isEnabled = true,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateRoutine(routine: RoutineEntity) {
        routineDao.updateRoutine(routine.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        routineDao.setRoutineEnabled(id, enabled, System.currentTimeMillis())
    }

    suspend fun deleteRoutine(id: Long) = routineDao.deleteRoutine(id)

    suspend fun clearAll() = routineDao.clearAllRoutines()
}

class PrivacyLogRepository(private val privacyLogDao: PrivacyLogDao) {
    val logs: Flow<List<PrivacyUsageLogEntity>> = privacyLogDao.observePrivacyLogs()

    suspend fun getLogsOnce(): List<PrivacyUsageLogEntity> = privacyLogDao.getPrivacyLogsOnce()

    suspend fun recordUsage(sensorType: String, reason: String, detail: String = ""): Long {
        return privacyLogDao.insertPrivacyLog(
            PrivacyUsageLogEntity(
                sensorType = sensorType.trim().uppercase(),
                reason = reason.trim(),
                detail = detail.trim(),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteEntry(id: Long) = privacyLogDao.deletePrivacyLog(id)

    suspend fun clearAll() = privacyLogDao.clearPrivacyLogs()
}
