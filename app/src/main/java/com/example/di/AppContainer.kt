package com.example.di

import android.content.Context
import com.example.ai.AriyaBrain
import com.example.data.local.AriyaDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.MemoryRepository
import com.example.data.repository.PlannerRepository
import com.example.data.repository.PluginRepository
import com.example.data.repository.SecurityLogRepository
import com.example.data.repository.ShortcutRepository
import com.example.data.repository.TradingRepository
import com.example.domain.AndroidActionEngine
import com.example.domain.AriyaCommandCoordinator
import com.example.domain.GameAssistantManager
import com.example.security.SecureVault
import com.example.voice.AriyaSpeechManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AriyaDatabase by lazy { AriyaDatabase.getInstance(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val chatRepository: ChatRepository by lazy { ChatRepository(database.chatDao()) }
    val memoryRepository: MemoryRepository by lazy { MemoryRepository(database.memoryDao()) }
    val plannerRepository: PlannerRepository by lazy { PlannerRepository(database.plannerDao()) }
    val tradingRepository: TradingRepository by lazy { TradingRepository(database.tradingDao()) }
    val expenseRepository: ExpenseRepository by lazy { ExpenseRepository(database.expenseDao()) }
    val pluginRepository: PluginRepository by lazy { PluginRepository(database.pluginDao()) }
    val shortcutRepository: ShortcutRepository by lazy { ShortcutRepository(database.shortcutDao()) }
    val securityLogRepository: SecurityLogRepository by lazy { SecurityLogRepository(database.securityLogDao()) }
    val secureVault: SecureVault by lazy { SecureVault(appContext) }
    val ariyaBrain: AriyaBrain by lazy { AriyaBrain() }
    val speechManager: AriyaSpeechManager by lazy { AriyaSpeechManager(appContext) }
    val androidActionEngine: AndroidActionEngine by lazy { AndroidActionEngine(appContext) }
    val gameAssistantManager: GameAssistantManager by lazy {
        GameAssistantManager(appContext, androidActionEngine)
    }
    val commandCoordinator: AriyaCommandCoordinator by lazy {
        AriyaCommandCoordinator(appContext, ariyaBrain, androidActionEngine, gameAssistantManager)
    }
}
