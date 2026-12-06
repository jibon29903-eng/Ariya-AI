package com.example.di

import android.content.Context
import com.example.ai.AriyaBrain
import com.example.core.DefaultDispatcherProvider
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

object CoreModule {
    fun provideDispatchers(): DispatcherProvider = DefaultDispatcherProvider()
}

object DataModule {
    fun provideDatabase(context: Context): AriyaDatabase = AriyaDatabase.getInstance(context)
    fun providePreferences(context: Context): UserPreferencesRepository = UserPreferencesRepository(context)
    fun provideChatRepository(db: AriyaDatabase): ChatRepository = ChatRepository(db.chatDao())
    fun provideMemoryRepository(db: AriyaDatabase): MemoryRepository = MemoryRepository(db.memoryDao())
    fun providePlannerRepository(db: AriyaDatabase): PlannerRepository = PlannerRepository(db.plannerDao())
    fun provideTradingRepository(db: AriyaDatabase): TradingRepository = TradingRepository(db.tradingDao())
    fun provideExpenseRepository(db: AriyaDatabase): ExpenseRepository = ExpenseRepository(db.expenseDao())
    fun providePluginRepository(db: AriyaDatabase): PluginRepository = PluginRepository(db.pluginDao())
    fun provideShortcutRepository(db: AriyaDatabase): ShortcutRepository = ShortcutRepository(db.shortcutDao())
    fun provideSecurityLogRepository(db: AriyaDatabase): SecurityLogRepository = SecurityLogRepository(db.securityLogDao())
    fun provideRoutineRepository(db: AriyaDatabase): RoutineRepository = RoutineRepository(db.routineDao())
    fun providePrivacyLogRepository(db: AriyaDatabase): PrivacyLogRepository = PrivacyLogRepository(db.privacyLogDao())
    fun provideSecureVault(context: Context): SecureVault = SecureVault(context)
}

object BrainModule {
    fun provideAriyaBrain(): AriyaBrain = AriyaBrain()
    fun provideIntentClassifier(brain: AriyaBrain, dispatchers: DispatcherProvider): IntentClassifier =
        IntentClassifier(brain, dispatchers)
    fun provideModuleRouter(): ModuleRouter = ModuleRouter()
    fun provideCommandOrchestrator(
        context: Context,
        classifier: IntentClassifier,
        router: ModuleRouter,
        routineRepository: RoutineRepository,
        dispatchers: DispatcherProvider
    ): CommandOrchestrator = CommandOrchestrator(context, classifier, router, routineRepository, dispatchers)
}

object DomainModule {
    fun provideExecuteCommandUseCase(orchestrator: CommandOrchestrator): ExecuteBrainCommandUseCase =
        ExecuteBrainCommandUseCase(orchestrator)

    fun provideManageRoutinesUseCase(
        routineRepository: RoutineRepository,
        preferencesRepository: UserPreferencesRepository,
        actionEngine: AndroidActionEngine,
        dispatchers: DispatcherProvider
    ): ManageRoutinesUseCase = ManageRoutinesUseCase(routineRepository, preferencesRepository, actionEngine, dispatchers)

    fun providePrivacyLogUseCase(
        privacyLogRepository: PrivacyLogRepository,
        dispatchers: DispatcherProvider
    ): PrivacyLogUseCase = PrivacyLogUseCase(privacyLogRepository, dispatchers)

    fun provideVoiceConfirmationUseCase(): VoiceConfirmationUseCase = VoiceConfirmationUseCase()

    fun provideEmergencyStopUseCase(
        context: Context,
        speechManager: AriyaSpeechManager,
        gameAssistantManager: GameAssistantManager,
        preferencesRepository: UserPreferencesRepository,
        securityLogRepository: SecurityLogRepository,
        privacyLogRepository: PrivacyLogRepository,
        dispatchers: DispatcherProvider
    ): EmergencyStopAllUseCase = EmergencyStopAllUseCase(
        context = context,
        speechManager = speechManager,
        gameAssistantManager = gameAssistantManager,
        preferencesRepository = preferencesRepository,
        securityLogRepository = securityLogRepository,
        privacyLogRepository = privacyLogRepository,
        dispatchers = dispatchers
    )
}
