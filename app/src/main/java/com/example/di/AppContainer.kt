package com.example.di

import android.content.Context
import com.example.ai.AriyaBrain
import com.example.core.DispatcherProvider
import com.example.data.local.AriyaDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.MemoryRepository
import com.example.data.repository.PlannerRepository
import com.example.data.repository.PluginRepository
import com.example.data.repository.PrivacyLogRepository
import com.example.data.repository.RoutineRepository
import com.example.data.repository.SecurityLogRepository
import com.example.data.repository.ShortcutRepository
import com.example.data.repository.TradingRepository
import com.example.domain.AndroidActionEngine
import com.example.domain.AriyaCommandCoordinator
import com.example.domain.GameAssistantManager
import com.example.domain.brain.CommandOrchestrator
import com.example.domain.brain.IntentClassifier
import com.example.domain.brain.ModuleRouter
import com.example.domain.usecase.EmergencyStopAllUseCase
import com.example.domain.usecase.ExecuteBrainCommandUseCase
import com.example.domain.usecase.ManageRoutinesUseCase
import com.example.domain.usecase.PrivacyLogUseCase
import com.example.domain.usecase.VoiceConfirmationUseCase
import com.example.security.SecureVault
import com.example.voice.AriyaSpeechManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val dispatchers: DispatcherProvider by lazy { CoreModule.provideDispatchers() }
    val database: AriyaDatabase by lazy { DataModule.provideDatabase(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { DataModule.providePreferences(appContext) }
    val chatRepository: ChatRepository by lazy { DataModule.provideChatRepository(database) }
    val memoryRepository: MemoryRepository by lazy { DataModule.provideMemoryRepository(database) }
    val plannerRepository: PlannerRepository by lazy { DataModule.providePlannerRepository(database) }
    val tradingRepository: TradingRepository by lazy { DataModule.provideTradingRepository(database) }
    val expenseRepository: ExpenseRepository by lazy { DataModule.provideExpenseRepository(database) }
    val pluginRepository: PluginRepository by lazy { DataModule.providePluginRepository(database) }
    val shortcutRepository: ShortcutRepository by lazy { DataModule.provideShortcutRepository(database) }
    val securityLogRepository: SecurityLogRepository by lazy { DataModule.provideSecurityLogRepository(database) }
    val routineRepository: RoutineRepository by lazy { DataModule.provideRoutineRepository(database) }
    val privacyLogRepository: PrivacyLogRepository by lazy { DataModule.providePrivacyLogRepository(database) }
    val secureVault: SecureVault by lazy { DataModule.provideSecureVault(appContext) }
    val ariyaBrain: AriyaBrain by lazy { BrainModule.provideAriyaBrain() }
    val intentClassifier: IntentClassifier by lazy { BrainModule.provideIntentClassifier(ariyaBrain, dispatchers) }
    val moduleRouter: ModuleRouter by lazy { BrainModule.provideModuleRouter() }
    val commandOrchestrator: CommandOrchestrator by lazy {
        BrainModule.provideCommandOrchestrator(appContext, intentClassifier, moduleRouter, routineRepository, dispatchers)
    }
    val speechManager: AriyaSpeechManager by lazy { AriyaSpeechManager(appContext) }
    val androidActionEngine: AndroidActionEngine by lazy { AndroidActionEngine(appContext) }
    val gameAssistantManager: GameAssistantManager by lazy {
        GameAssistantManager(appContext, androidActionEngine)
    }
    val gameGuidanceEngine: com.example.domain.GameGuidanceEngine by lazy {
        com.example.domain.GameGuidanceEngine(appContext)
    }
    val commandCoordinator: AriyaCommandCoordinator by lazy {
        AriyaCommandCoordinator(appContext, ariyaBrain, androidActionEngine, gameAssistantManager)
    }
    val executeBrainCommandUseCase: ExecuteBrainCommandUseCase by lazy {
        DomainModule.provideExecuteCommandUseCase(commandOrchestrator)
    }
    val manageRoutinesUseCase: ManageRoutinesUseCase by lazy {
        DomainModule.provideManageRoutinesUseCase(routineRepository, preferencesRepository, androidActionEngine, dispatchers)
    }
    val privacyLogUseCase: PrivacyLogUseCase by lazy {
        DomainModule.providePrivacyLogUseCase(privacyLogRepository, dispatchers)
    }
    val voiceConfirmationUseCase: VoiceConfirmationUseCase by lazy {
        DomainModule.provideVoiceConfirmationUseCase()
    }
    val emergencyStopAllUseCase: EmergencyStopAllUseCase by lazy {
        DomainModule.provideEmergencyStopUseCase(
            appContext,
            speechManager,
            gameAssistantManager,
            preferencesRepository,
            securityLogRepository,
            privacyLogRepository,
            dispatchers
        )
    }
}
