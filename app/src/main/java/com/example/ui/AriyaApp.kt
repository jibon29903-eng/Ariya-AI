package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.di.AppContainer
import com.example.domain.LocalizedStrings
import com.example.model.AriyaModuleId
import com.example.ui.components.ModuleDisabledCard
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.screens.AssistantStudioScreen
import com.example.ui.screens.CameraAiScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ExpenseManagerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.MobileControlScreen
import com.example.ui.screens.ModulesHubScreen
import com.example.ui.screens.PermissionsDashboardScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.PluginsScreen
import com.example.ui.screens.ScreenIntelligenceScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TradingGuardScreen
import com.example.ui.screens.TranslatorScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.AriyaTheme
import com.example.ui.viewmodel.CameraAiViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.MemoryViewModel
import com.example.ui.viewmodel.MobileControlViewModel
import com.example.ui.viewmodel.PlannerViewModel
import com.example.ui.viewmodel.ScreenIntelligenceViewModel
import com.example.ui.viewmodel.SecurityPluginViewModel
import com.example.ui.viewmodel.TradingGuardViewModel
import com.example.ui.viewmodel.TranslatorViewModel
import com.example.ui.viewmodel.VoiceViewModel

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AriyaApp(container: AppContainer) {
    val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
    val chatViewModel: ChatViewModel = viewModel(factory = ChatViewModel.Factory(container))
    val voiceViewModel: VoiceViewModel = viewModel(factory = VoiceViewModel.Factory(container))
    val translatorViewModel: TranslatorViewModel = viewModel(factory = TranslatorViewModel.Factory(container))
    val cameraAiViewModel: CameraAiViewModel = viewModel(factory = CameraAiViewModel.Factory(container))
    val memoryViewModel: MemoryViewModel = viewModel(factory = MemoryViewModel.Factory(container))
    val plannerViewModel: PlannerViewModel = viewModel(factory = PlannerViewModel.Factory(container))
    val tradingGuardViewModel: TradingGuardViewModel = viewModel(factory = TradingGuardViewModel.Factory(container))
    val expenseViewModel: ExpenseViewModel = viewModel(factory = ExpenseViewModel.Factory(container))
    val securityPluginViewModel: SecurityPluginViewModel = viewModel(factory = SecurityPluginViewModel.Factory(container))
    val mobileControlViewModel: MobileControlViewModel = viewModel(factory = MobileControlViewModel.Factory(container))
    val screenIntelligenceViewModel: ScreenIntelligenceViewModel = viewModel(factory = ScreenIntelligenceViewModel.Factory(container))

    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val pluginStates by mainViewModel.pluginStates.collectAsStateWithLifecycle()
    val dashboardSummary by mainViewModel.dashboardSummary.collectAsStateWithLifecycle()

    val strings = LocalizedStrings.forLanguage(preferences.language)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val topLevelTabs = listOf(
        BottomNavTab(AriyaRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
        BottomNavTab(AriyaRoutes.CHAT, strings.navChat, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
        BottomNavTab(AriyaRoutes.VOICE, strings.navVoice, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
        BottomNavTab(AriyaRoutes.HUB, strings.navHub, Icons.Filled.Apps, Icons.Outlined.Apps),
        BottomNavTab(AriyaRoutes.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    val showTopLevelNav = currentRoute in topLevelTabs.map { it.route }
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 720

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openModule(moduleId: AriyaModuleId) {
        when (moduleId) {
            AriyaModuleId.CHAT_AI -> {
                chatViewModel.selectModule(AriyaModuleId.CHAT_AI)
                navigateTopLevel(AriyaRoutes.CHAT)
            }
            AriyaModuleId.VOICE_AI -> navigateTopLevel(AriyaRoutes.VOICE)
            AriyaModuleId.MOBILE_CONTROL -> navController.navigate(AriyaRoutes.MOBILE_CONTROL)
            AriyaModuleId.SCREEN_INTELLIGENCE -> navController.navigate(AriyaRoutes.SCREEN_INTELLIGENCE)
            AriyaModuleId.PERMISSION_DASHBOARD -> navController.navigate(AriyaRoutes.PERMISSIONS_DASHBOARD)
            AriyaModuleId.TRANSLATION_AI -> navController.navigate(AriyaRoutes.TRANSLATOR)
            AriyaModuleId.CAMERA_AI -> navController.navigate(AriyaRoutes.CAMERA_AI)
            AriyaModuleId.MEMORY -> navController.navigate(AriyaRoutes.MEMORY)
            AriyaModuleId.DAILY_PLANNER -> navController.navigate(AriyaRoutes.PLANNER)
            AriyaModuleId.TRADING_GUARD -> navController.navigate(AriyaRoutes.TRADING_GUARD)
            AriyaModuleId.EXPENSE_MANAGER -> navController.navigate(AriyaRoutes.EXPENSE_MANAGER)
            AriyaModuleId.SECURITY_MANAGER -> navController.navigate(AriyaRoutes.SECURITY)
            AriyaModuleId.PLUGIN_MANAGER -> navController.navigate(AriyaRoutes.PLUGINS)
            AriyaModuleId.LEARNING_TUTOR,
            AriyaModuleId.JOB_ASSISTANT,
            AriyaModuleId.TRAVEL_ASSISTANT,
            AriyaModuleId.SMART_WRITER -> navController.navigate(AriyaRoutes.assistantStudioRoute(moduleId.id))
        }
    }

    AriyaTheme(themeMode = preferences.themeMode) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTopLevelNav && !isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.testTag("bottom_nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                AriyaNavHost(
                    navController = navController,
                    preferences = preferences,
                    pluginStates = pluginStates,
                    dashboardSummary = dashboardSummary,
                    mainViewModel = mainViewModel,
                    chatViewModel = chatViewModel,
                    voiceViewModel = voiceViewModel,
                    translatorViewModel = translatorViewModel,
                    cameraAiViewModel = cameraAiViewModel,
                    memoryViewModel = memoryViewModel,
                    plannerViewModel = plannerViewModel,
                    tradingGuardViewModel = tradingGuardViewModel,
                    expenseViewModel = expenseViewModel,
                    securityPluginViewModel = securityPluginViewModel,
                    mobileControlViewModel = mobileControlViewModel,
                    screenIntelligenceViewModel = screenIntelligenceViewModel,
                    actionEngine = container.androidActionEngine,
                    onNavigateTopLevel = ::navigateTopLevel,
                    onOpenModule = ::openModule,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AriyaNavHost(
    navController: NavHostController,
    preferences: com.example.data.preferences.UserPreferences,
    pluginStates: List<com.example.data.local.PluginStateEntity>,
    dashboardSummary: com.example.ui.viewmodel.HomeDashboardSummary,
    mainViewModel: MainViewModel,
    chatViewModel: ChatViewModel,
    voiceViewModel: VoiceViewModel,
    translatorViewModel: TranslatorViewModel,
    cameraAiViewModel: CameraAiViewModel,
    memoryViewModel: MemoryViewModel,
    plannerViewModel: PlannerViewModel,
    tradingGuardViewModel: TradingGuardViewModel,
    expenseViewModel: ExpenseViewModel,
    securityPluginViewModel: SecurityPluginViewModel,
    mobileControlViewModel: MobileControlViewModel,
    screenIntelligenceViewModel: ScreenIntelligenceViewModel,
    actionEngine: com.example.domain.AndroidActionEngine,
    onNavigateTopLevel: (String) -> Unit,
    onOpenModule: (AriyaModuleId) -> Unit,
    modifier: Modifier = Modifier
) {
    val enabledMap = pluginStates.associate { it.pluginId to it.isEnabled }
    fun isEnabled(moduleId: AriyaModuleId): Boolean = enabledMap[moduleId.id] ?: true

    NavHost(
        navController = navController,
        startDestination = AriyaRoutes.HOME,
        modifier = modifier
    ) {
        composable(AriyaRoutes.HOME) {
            HomeScreen(
                preferences = preferences,
                summary = dashboardSummary,
                onLanguageChange = mainViewModel::setLanguage,
                onQuickAsk = { prompt ->
                    chatViewModel.startNewSession(AriyaModuleId.CHAT_AI)
                    chatViewModel.sendMessage(prompt)
                    onNavigateTopLevel(AriyaRoutes.CHAT)
                },
                onNavigate = { route ->
                    if (route in listOf(AriyaRoutes.HOME, AriyaRoutes.CHAT, AriyaRoutes.VOICE, AriyaRoutes.HUB, AriyaRoutes.SETTINGS)) {
                        onNavigateTopLevel(route)
                    } else {
                        navController.navigate(route)
                    }
                },
                onOpenModule = onOpenModule
            )
        }

        composable(AriyaRoutes.CHAT) {
            val activeModule by chatViewModel.activeModule.collectAsStateWithLifecycle()
            val sessions by chatViewModel.sessions.collectAsStateWithLifecycle()
            val activeSessionId by chatViewModel.activeSessionId.collectAsStateWithLifecycle()
            val messages by chatViewModel.messages.collectAsStateWithLifecycle()
            val streamState by chatViewModel.streamState.collectAsStateWithLifecycle()

            ChatScreen(
                preferences = preferences,
                activeModule = activeModule,
                sessions = sessions,
                activeSessionId = activeSessionId,
                messages = messages,
                streamState = streamState,
                onSendMessage = { chatViewModel.sendMessage(it) },
                onRetry = { chatViewModel.retryLastFailed() },
                onClearConversation = { chatViewModel.clearActiveConversation() },
                onNewSession = { chatViewModel.startNewSession(activeModule) },
                onSelectSession = { sessionId ->
                    val module = sessions.firstOrNull { it.id == sessionId }?.let { AriyaModuleId.fromId(it.moduleId) }
                    chatViewModel.selectSession(sessionId, module)
                },
                onDeleteSession = { chatViewModel.deleteSession(it) },
                onLanguageChange = mainViewModel::setLanguage,
                onSpeakText = { voiceViewModel.speakText(it) }
            )
        }

        composable(AriyaRoutes.VOICE) {
            if (isEnabled(AriyaModuleId.VOICE_AI)) {
                VoiceScreen(
                    preferences = preferences,
                    viewModel = voiceViewModel,
                    onLanguageChange = mainViewModel::setLanguage,
                    onNavigate = { route ->
                        if (route in listOf(AriyaRoutes.HOME, AriyaRoutes.CHAT, AriyaRoutes.VOICE, AriyaRoutes.HUB, AriyaRoutes.SETTINGS)) {
                            onNavigateTopLevel(route)
                        } else {
                            navController.navigate(route)
                        }
                    }
                )
            } else {
                DisabledPluginScreen(
                    title = AriyaModuleId.VOICE_AI.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.HUB) {
            ModulesHubScreen(
                preferences = preferences,
                pluginStates = pluginStates,
                onOpenModule = onOpenModule
            )
        }

        composable(AriyaRoutes.SETTINGS) {
            SettingsScreen(
                preferences = preferences,
                onSetUserName = mainViewModel::setUserName,
                onSetLanguage = mainViewModel::setLanguage,
                onSetVoicePersona = mainViewModel::setVoicePersona,
                onSetVoiceTuning = mainViewModel::setVoiceTuning,
                onSetControlMode = mainViewModel::setControlMode,
                onSetThemeMode = mainViewModel::setThemeMode,
                onSetMemoryEnabled = mainViewModel::setMemoryEnabled,
                onSetNotificationsEnabled = mainViewModel::setNotificationsEnabled,
                onNavigate = { navController.navigate(it) }
            )
        }

        composable(AriyaRoutes.MOBILE_CONTROL) {
            if (isEnabled(AriyaModuleId.MOBILE_CONTROL)) {
                MobileControlScreen(
                    preferences = preferences,
                    viewModel = mobileControlViewModel,
                    onNavigate = { navController.navigate(it) },
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    title = AriyaModuleId.MOBILE_CONTROL.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.SCREEN_INTELLIGENCE) {
            if (isEnabled(AriyaModuleId.SCREEN_INTELLIGENCE)) {
                ScreenIntelligenceScreen(
                    preferences = preferences,
                    viewModel = screenIntelligenceViewModel,
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    title = AriyaModuleId.SCREEN_INTELLIGENCE.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.PERMISSIONS_DASHBOARD) {
            PermissionsDashboardScreen(
                preferences = preferences,
                actionEngine = actionEngine,
                onToggleFeature = mainViewModel::setFeatureToggle,
                onToggleNotifications = mainViewModel::setNotificationsEnabled,
                onEmergencyStopAll = mainViewModel::emergencyStopAll,
                onNavigate = { navController.navigate(it) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.TRANSLATOR) {
            if (isEnabled(AriyaModuleId.TRANSLATION_AI)) {
                TranslatorScreen(
                    viewModel = translatorViewModel,
                    onBack = { navController.popBackStack() },
                    onSpeakArabicOrBengali = { voiceViewModel.speakText(it) }
                )
            } else {
                DisabledPluginScreen(
                    title = AriyaModuleId.TRANSLATION_AI.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.CAMERA_AI) {
            if (isEnabled(AriyaModuleId.CAMERA_AI)) {
                CameraAiScreen(
                    viewModel = cameraAiViewModel,
                    onBack = { navController.popBackStack() },
                    onSpeakText = { voiceViewModel.speakText(it) }
                )
            } else {
                DisabledPluginScreen(
                    title = AriyaModuleId.CAMERA_AI.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.MEMORY) {
            MemoryScreen(
                preferences = preferences,
                viewModel = memoryViewModel,
                onToggleMemoryEnabled = mainViewModel::setMemoryEnabled,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.PLANNER) {
            PlannerScreen(
                viewModel = plannerViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.TRADING_GUARD) {
            if (isEnabled(AriyaModuleId.TRADING_GUARD)) {
                TradingGuardScreen(
                    viewModel = tradingGuardViewModel,
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    title = AriyaModuleId.TRADING_GUARD.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.EXPENSE_MANAGER) {
            ExpenseManagerScreen(
                viewModel = expenseViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.SECURITY) {
            SecurityScreen(
                preferences = preferences,
                viewModel = securityPluginViewModel,
                onToggleSensitiveGuard = mainViewModel::setSensitiveGuard,
                onOpenPermissionsDashboard = { navController.navigate(AriyaRoutes.PERMISSIONS_DASHBOARD) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.PLUGINS) {
            PluginsScreen(
                viewModel = securityPluginViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = AriyaRoutes.ASSISTANT_STUDIO,
            arguments = listOf(navArgument("moduleId") { type = NavType.StringType })
        ) { backStackEntry ->
            val moduleId = AriyaModuleId.fromId(backStackEntry.arguments?.getString("moduleId").orEmpty())
            if (isEnabled(moduleId)) {
                AssistantStudioScreen(
                    moduleId = moduleId,
                    preferences = preferences,
                    chatViewModel = chatViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenInChat = { onNavigateTopLevel(AriyaRoutes.CHAT) },
                    onSpeakText = { voiceViewModel.speakText(it) }
                )
            } else {
                DisabledPluginScreen(
                    title = moduleId.titleBn,
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }
    }
}

@Composable
private fun DisabledPluginScreen(
    title: String,
    onOpenPlugins: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        ModuleDisabledCard(
            moduleTitle = title,
            onOpenPlugins = onOpenPlugins
        )
    }
}
