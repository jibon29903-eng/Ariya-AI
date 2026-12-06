package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_sessions")
data class ConversationSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val moduleId: String,
    val languageCode: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val role: String, // "user" or "model"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val moduleTag: String = "chat_ai"
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "planner_tasks")
data class PlannerTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val scheduledTime: String,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "trading_entries")
data class TradingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetName: String,
    val marketType: String, // "REAL" or "OTC"
    val direction: String,  // "CALL" or "PUT"
    val stakeAmount: Double,
    val pnlAmount: Double,  // positive for win, negative for loss
    val outcome: String,    // "WIN" or "LOSS"
    val notes: String,
    val dayKey: String,     // yyyy-MM-dd
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val isIncome: Boolean = false,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "plugin_states")
data class PluginStateEntity(
    @PrimaryKey val pluginId: String,
    val isEnabled: Boolean,
    val permissionApproved: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_shortcuts")
data class CustomShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val commandText: String,
    val moduleId: String = "mobile_control",
    val isEnabled: Boolean = true,
    val requiresConfirmation: Boolean = true,
    val usageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "security_audit_logs")
data class SecurityAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "PERMISSION", "ACTION", "ERROR", "LOCK"
    val titleBn: String,
    val detailBn: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val triggerPhrase: String,
    val targetLanguageCode: String = "bn",
    val readTimeAndWeatherInfo: Boolean = true,
    val appNamesCsv: String = "",
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "privacy_usage_logs")
data class PrivacyUsageLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sensorType: String, // "MIC", "CAMERA", "SCREEN", "ACCESSIBILITY"
    val reason: String,
    val detail: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
