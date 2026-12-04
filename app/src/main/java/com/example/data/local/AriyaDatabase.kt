package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationSessionEntity::class,
        ChatMessageEntity::class,
        MemoryEntity::class,
        PlannerTaskEntity::class,
        TradingEntryEntity::class,
        ExpenseEntity::class,
        PluginStateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AriyaDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun memoryDao(): MemoryDao
    abstract fun plannerDao(): PlannerDao
    abstract fun tradingDao(): TradingDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun pluginDao(): PluginDao

    companion object {
        @Volatile
        private var INSTANCE: AriyaDatabase? = null

        fun getInstance(context: Context): AriyaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AriyaDatabase::class.java,
                    "ariya_ai_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
