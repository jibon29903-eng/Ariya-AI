package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationSessionEntity::class,
        ChatMessageEntity::class,
        MemoryEntity::class,
        PlannerTaskEntity::class,
        TradingEntryEntity::class,
        ExpenseEntity::class,
        PluginStateEntity::class,
        CustomShortcutEntity::class,
        SecurityAuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AriyaDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun memoryDao(): MemoryDao
    abstract fun plannerDao(): PlannerDao
    abstract fun tradingDao(): TradingDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun pluginDao(): PluginDao
    abstract fun shortcutDao(): ShortcutDao
    abstract fun securityLogDao(): SecurityLogDao

    companion object {
        @Volatile
        private var INSTANCE: AriyaDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_shortcuts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `commandText` TEXT NOT NULL,
                        `moduleId` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `requiresConfirmation` INTEGER NOT NULL,
                        `usageCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `security_audit_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `titleBn` TEXT NOT NULL,
                        `detailBn` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AriyaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AriyaDatabase::class.java,
                    "ariya_ai_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
