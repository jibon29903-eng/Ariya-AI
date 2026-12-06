package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM conversation_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ConversationSessionEntity>>

    @Query("SELECT * FROM conversation_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ConversationSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ConversationSessionEntity): Long

    @Query("UPDATE conversation_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionTitle(sessionId: Long, title: String, updatedAt: Long)

    @Query("UPDATE conversation_sessions SET updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun touchSession(sessionId: Long, updatedAt: Long)

    @Query("DELETE FROM conversation_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM conversation_sessions")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun clearMessagesForSession(sessionId: Long)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    suspend fun getMemoriesOnce(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Update
    suspend fun updateMemory(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memories")
    suspend fun clearAllMemories()
}

@Dao
interface PlannerDao {
    @Query("SELECT * FROM planner_tasks ORDER BY isCompleted ASC, createdAt DESC")
    fun observeTasks(): Flow<List<PlannerTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: PlannerTaskEntity): Long

    @Query("UPDATE planner_tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setTaskCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM planner_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("DELETE FROM planner_tasks")
    suspend fun clearAllTasks()
}

@Dao
interface TradingDao {
    @Query("SELECT * FROM trading_entries WHERE dayKey = :dayKey ORDER BY createdAt DESC")
    fun observeEntriesForDay(dayKey: String): Flow<List<TradingEntryEntity>>

    @Query("SELECT * FROM trading_entries ORDER BY createdAt DESC LIMIT 50")
    fun observeRecentEntries(): Flow<List<TradingEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: TradingEntryEntity): Long

    @Query("DELETE FROM trading_entries WHERE id = :id")
    suspend fun deleteEntry(id: Long)

    @Query("DELETE FROM trading_entries")
    suspend fun clearAllEntries()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun clearAllExpenses()
}

@Dao
interface PluginDao {
    @Query("SELECT * FROM plugin_states")
    fun observePluginStates(): Flow<List<PluginStateEntity>>

    @Query("SELECT * FROM plugin_states")
    suspend fun getPluginStatesOnce(): List<PluginStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPluginState(state: PluginStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(states: List<PluginStateEntity>)
}

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM custom_shortcuts ORDER BY usageCount DESC, updatedAt DESC")
    fun observeShortcuts(): Flow<List<CustomShortcutEntity>>

    @Query("SELECT COUNT(*) FROM custom_shortcuts")
    suspend fun countShortcuts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: CustomShortcutEntity): Long

    @Update
    suspend fun updateShortcut(shortcut: CustomShortcutEntity)

    @Query("UPDATE custom_shortcuts SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setShortcutEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE custom_shortcuts SET usageCount = usageCount + 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun incrementUsage(id: Long, updatedAt: Long)

    @Query("DELETE FROM custom_shortcuts WHERE id = :id")
    suspend fun deleteShortcut(id: Long)

    @Query("DELETE FROM custom_shortcuts")
    suspend fun clearAllShortcuts()
}

@Dao
interface SecurityLogDao {
    @Query("SELECT * FROM security_audit_logs ORDER BY timestamp DESC LIMIT 80")
    fun observeLogs(): Flow<List<SecurityAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SecurityAuditLogEntity): Long

    @Query("DELETE FROM security_audit_logs")
    suspend fun clearLogs()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY isEnabled DESC, updatedAt DESC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines WHERE isEnabled = 1 ORDER BY updatedAt DESC")
    suspend fun getEnabledRoutinesOnce(): List<RoutineEntity>

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun countRoutines(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Update
    suspend fun updateRoutine(routine: RoutineEntity)

    @Query("UPDATE routines SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setRoutineEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Query("DELETE FROM routines")
    suspend fun clearAllRoutines()
}

@Dao
interface PrivacyLogDao {
    @Query("SELECT * FROM privacy_usage_logs ORDER BY timestamp DESC LIMIT 120")
    fun observePrivacyLogs(): Flow<List<PrivacyUsageLogEntity>>

    @Query("SELECT * FROM privacy_usage_logs ORDER BY timestamp DESC LIMIT 120")
    suspend fun getPrivacyLogsOnce(): List<PrivacyUsageLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrivacyLog(log: PrivacyUsageLogEntity): Long

    @Query("DELETE FROM privacy_usage_logs WHERE id = :id")
    suspend fun deletePrivacyLog(id: Long)

    @Query("DELETE FROM privacy_usage_logs")
    suspend fun clearPrivacyLogs()
}
