package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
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
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ModuleDisabledCard
import com.example.ui.navigation.AriyaRoutes
import com.example.service.AriyaFloatingBubbleService
import com.example.ui.screens.AssistantStudioScreen
import com.example.ui.screens.CameraAiScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ContentGeneratorScreen
import com.example.ui.screens.CustomShortcutsScreen
import com.example.ui.screens.ExpenseManagerScreen
import com.example.ui.screens.GameAssistantScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.MobileControlScreen
import com.example.ui.screens.ModulesHubScreen
import com.example.ui.screens.MultiAppWorkflowScreen
import com.example.ui.screens.PermissionsDashboardScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.PluginsScreen
import com.example.ui.screens.PrivacyLogScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.ScreenIntelligenceScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TradingGuardScreen
import com.example.ui.screens.TranslatorScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.AriyaTheme
import com.example.ui.viewmodel.AutomationViewModel
import com.example.ui.viewmodel.CameraAiViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.ContentGeneratorViewModel
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.GameAssistantViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.MemoryViewModel
import com.example.ui.viewmodel.MobileControlViewModel
import com.example.ui.viewmodel.PlannerViewModel
import com.example.ui.viewmodel.PrivacyLogViewModel
import com.example.ui.viewmodel.RoutinesViewModel
import com.example.ui.viewmodel.ScreenIntelligenceViewModel
import com.example.ui.viewmodel.SecurityPluginViewModel
import com.example.ui.viewmodel.TradingGuardViewModel
import com.example.ui.viewmodel.TranslatorViewModel
import com.example.ui.viewmodel.VoiceViewModel

data class FloatingLaunchPayload(
    val route: String? = null,
    val autoListen: Boolean = false,
    val quickCommand: String? = null,
    val nonce: Long = 0L
)

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AriyaApp(
    container: AppContainer,
    launchPayload: FloatingLaunchPayload? = null,
    onConsumeLaunchPayload: () -> Unit = {}
) {
    val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
    val chatViewModel: ChatViewModel = viewModel(factory = ChatViewModel.Factory(container))
    val voiceViewModel: VoiceViewModel = viewModel(factory = VoiceViewModel.Factory(container))
    val contentGeneratorViewModel: ContentGeneratorViewModel = viewModel(factory = ContentGeneratorViewModel.Factory(container))
    val automationViewModel: AutomationViewModel = viewModel(factory = AutomationViewModel.Factory(container))
    val translatorViewModel: TranslatorViewModel = viewModel(factory = TranslatorViewModel.Factory(container))
    val cameraAiViewModel: CameraAiViewModel = viewModel(factory = CameraAiViewModel.Factory(container))
    val memoryViewModel: MemoryViewModel = viewModel(factory = MemoryViewModel.Factory(container))
    val plannerViewModel: PlannerViewModel = viewModel(factory = PlannerViewModel.Factory(container))
    val tradingGuardViewModel: TradingGuardViewModel = viewModel(factory = TradingGuardViewModel.Factory(container))
    val expenseViewModel: ExpenseViewModel = viewModel(factory = ExpenseViewModel.Factory(container))
    val securityPluginViewModel: SecurityPluginViewModel = viewModel(factory = SecurityPluginViewModel.Factory(container))
    val mobileControlViewModel: MobileControlViewModel = viewModel(factory = MobileControlViewModel.Factory(container))
    val screenIntelligenceViewModel: ScreenIntelligenceViewModel = viewModel(factory = ScreenIntelligenceViewModel.Factory(container))
    val gameAssistantViewModel: GameAssistantViewModel = viewModel(factory = GameAssistantViewModel.Factory(container))
    val routinesViewModel: RoutinesViewModel = viewModel(factory = RoutinesViewModel.Factory(container))
    val privacyLogViewModel: PrivacyLogViewModel = viewModel(factory = PrivacyLogViewModel.Factory(container))

    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val pluginStates by mainViewModel.pluginStates.collectAsStateWithLifecycle()
    val dashboardSummary by mainViewModel.dashboardSummary.collectAsStateWithLifecycle()

    val strings = LocalizedStrings.forLanguage(preferences.language)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    var isUnlocked by remember { mutableStateOf(false) }
    var voiceAutoListenPending by remember { mutableStateOf(false) }
    var gameAutoExplainPending by remember { mutableStateOf(false) }

    val topLevelTabs = listOf(
        BottomNavTab(AriyaRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
        BottomNavTab(AriyaRoutes.CHAT, strings.navChat, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
        BottomNavTab(AriyaRoutes.VOICE, strings.navVoice, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
        BottomNavTab(AriyaRoutes.HUB, strings.navHub, Icons.Filled.Apps, Icons.Outlined.Apps),
        BottomNavTab(AriyaRoutes.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    val wideRailTabs = topLevelTabs + listOf(
        BottomNavTab(AriyaRoutes.SCREEN_INTELLIGENCE, strings.navScreen, Icons.Filled.Visibility, Icons.Outlined.Visibility),
        BottomNavTab(AriyaRoutes.MEMORY, strings.navMemory, Icons.Filled.Memory, Icons.Outlined.Memory)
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

    LaunchedEffect(launchPayload?.nonce) {
        val payload = launchPayload ?: return@LaunchedEffect
        onConsumeLaunchPayload()
        if (payload.autoListen) {
            voiceAutoListenPending = true
        }
        val cmd = payload.quickCommand
        val target = payload.route
        if (!cmd.isNullOrBlank()) {
            when {
                cmd == AriyaFloatingBubbleService.QUICK_CMD_GAME_EXPLAIN -> {
                    gameAutoExplainPending = true
                }
                target == AriyaRoutes.VOICE -> {
                    voiceViewModel.submitVoiceQuery(cmd)
                }
                else -> {
                    chatViewModel.startNewSession(AriyaModuleId.CHAT_AI)
                    chatViewModel.sendMessage(cmd)
                }
            }
        }
        if (!target.isNullOrBlank()) {
            if (target in topLevelTabs.map { it.route }) {
                navigateTopLevel(target)
            } else {
                navController.navigate(target) { launchSingleTop = true }
            }
        }
    }

    fun openModule(moduleId: AriyaModuleId) {
        when (moduleId) {
            AriyaModuleId.CHAT_AI -> {
                chatViewModel.selectModule(AriyaModuleId.CHAT_AI)
                navigateTopLevel(AriyaRoutes.CHAT)
            }
            AriyaModuleId.VOICE_AI -> navigateTopLevel(AriyaRoutes.VOICE)
            AriyaModuleId.CONTENT_GENERATOR -> navController.navigate(AriyaRoutes.CONTENT_GENERATOR)
            AriyaModuleId.MULTI_APP_WORKFLOW -> navController.navigate(AriyaRoutes.MULTI_APP_WORKFLOW)
            AriyaModuleId.CUSTOM_SHORTCUTS -> navController.navigate(AriyaRoutes.CUSTOM_SHORTCUTS)
            AriyaModuleId.FLOATING_BUBBLE -> navController.navigate(AriyaRoutes.PERMISSIONS_DASHBOARD)
            AriyaModuleId.MOBILE_CONTROL -> navController.navigate(AriyaRoutes.MOBILE_CONTROL)
            AriyaModuleId.SCREEN_INTELLIGENCE -> navController.navigate(AriyaRoutes.SCREEN_INTELLIGENCE)
            AriyaModuleId.PERMISSION_DASHBOARD -> navController.navigate(AriyaRoutes.PERMISSIONS_DASHBOARD)
            AriyaModuleId.TRANSLATION_AI -> navController.navigate(AriyaRoutes.TRANSLATOR)
            AriyaModuleId.CAMERA_AI -> navController.navigate(AriyaRoutes.CAMERA_AI)
            AriyaModuleId.MEMORY -> navController.navigate(AriyaRoutes.MEMORY)
            AriyaModuleId.DAILY_PLANNER -> navController.navigate(AriyaRoutes.PLANNER)
            AriyaModuleId.GAME_ASSISTANT -> navController.navigate(AriyaRoutes.GAME_ASSISTANT)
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

    val layoutDir = if (preferences.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        AriyaTheme(themeMode = preferences.themeMode) {
            val extended = AriyaTheme.colors
            val lockRequired = preferences.appLockEnabled && mainViewModel.hasAppLockPin() && !isUnlocked
            if (lockRequired) {
                AppLockGateScreen(
                    language = preferences.language,
                    onVerifyPin = { pin ->
                        val ok = mainViewModel.verifyAppLockPin(pin)
                        if (ok) isUnlocked = true
                        ok
                    }
                )
                return@AriyaTheme
            }

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (showTopLevelNav && !isWideScreen) {
                        FloatingPillBottomBar(
                            tabs = topLevelTabs,
                            isSelected = { tab ->
                                currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            },
                            onSelectTab = { tab -> navigateTopLevel(tab.route) }
                        )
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
                            containerColor = extended.pillNavSurface
                        ) {
                            wideRailTabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route in topLevelTabs.map { it.route }) {
                                            navigateTopLevel(tab.route)
                                        } else {
                                            navController.navigate(tab.route) { launchSingleTop = true }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = extended.goldLight,
                                        selectedTextColor = extended.goldLight,
                                        indicatorColor = extended.gold.copy(alpha = 0.22f)
                                    )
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
                        contentGeneratorViewModel = contentGeneratorViewModel,
                        automationViewModel = automationViewModel,
                        translatorViewModel = translatorViewModel,
                        cameraAiViewModel = cameraAiViewModel,
                        memoryViewModel = memoryViewModel,
                        plannerViewModel = plannerViewModel,
                        tradingGuardViewModel = tradingGuardViewModel,
                        expenseViewModel = expenseViewModel,
                        securityPluginViewModel = securityPluginViewModel,
                        mobileControlViewModel = mobileControlViewModel,
                        screenIntelligenceViewModel = screenIntelligenceViewModel,
                        gameAssistantViewModel = gameAssistantViewModel,
                        routinesViewModel = routinesViewModel,
                        privacyLogViewModel = privacyLogViewModel,
                        actionEngine = container.androidActionEngine,
                        voiceAutoListenPending = voiceAutoListenPending,
                        onConsumeVoiceAutoListen = { voiceAutoListenPending = false },
                        gameAutoExplainPending = gameAutoExplainPending,
                        onConsumeGameAutoExplain = { gameAutoExplainPending = false },
                        onNavigateTopLevel = ::navigateTopLevel,
                        onOpenModule = ::openModule,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingPillBottomBar(
    tabs: List<BottomNavTab>,
    isSelected: (BottomNavTab) -> Boolean,
    onSelectTab: (BottomNavTab) -> Unit
) {
    val extended = AriyaTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = extended.pillNavSurface,
            shadowElevation = 16.dp,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        extended.gold.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = isSelected(tab)
                    val interactionSource = remember { MutableInteractionSource() }
                    val itemShape = RoundedCornerShape(22.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(itemShape)
                            .then(
                                if (selected) {
                                    Modifier.background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                                extended.gold.copy(alpha = 0.24f)
                                            )
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                onClick = { onSelectTab(tab) }
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("bottom_nav_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) extended.goldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) extended.goldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockGateScreen(
    language: AppLanguage,
    onVerifyPin: (String) -> Boolean
) {
    val strings = LocalizedStrings.forLanguage(language)
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    AriyaScreenBackground(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            FuturisticCard(
                accentBorder = true,
                cornerRadius = 28.dp,
                contentPadding = 22.dp,
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AriyaOrbAvatar(size = 112.dp, isActive = false, statusLabel = strings.lockScreenTitle)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = AriyaTheme.colors.goldLight)
                        Text(strings.appLockActive, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = strings.lockScreenPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { input ->
                            pinInput = input.filter { it.isDigit() }.take(8)
                            pinError = null
                        },
                        label = { Text(strings.lockEnterPinLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("applock_pin_input")
                    )
                    if (!pinError.isNullOrBlank()) {
                        Text(pinError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            if (!onVerifyPin(pinInput)) {
                                pinError = strings.lockWrongPinError
                            }
                        },
                        enabled = pinInput.length >= 4,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("applock_unlock_button")
                    ) {
                        Text(strings.lockUnlockBtn)
                    }
                }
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
    contentGeneratorViewModel: ContentGeneratorViewModel,
    automationViewModel: AutomationViewModel,
    translatorViewModel: TranslatorViewModel,
    cameraAiViewModel: CameraAiViewModel,
    memoryViewModel: MemoryViewModel,
    plannerViewModel: PlannerViewModel,
    tradingGuardViewModel: TradingGuardViewModel,
    expenseViewModel: ExpenseViewModel,
    securityPluginViewModel: SecurityPluginViewModel,
    mobileControlViewModel: MobileControlViewModel,
    screenIntelligenceViewModel: ScreenIntelligenceViewModel,
    gameAssistantViewModel: GameAssistantViewModel,
    routinesViewModel: RoutinesViewModel,
    privacyLogViewModel: PrivacyLogViewModel,
    actionEngine: com.example.domain.AndroidActionEngine,
    voiceAutoListenPending: Boolean,
    onConsumeVoiceAutoListen: () -> Unit,
    gameAutoExplainPending: Boolean,
    onConsumeGameAutoExplain: () -> Unit,
    onNavigateTopLevel: (String) -> Unit,
    onOpenModule: (AriyaModuleId) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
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
                onOpenModule = onOpenModule,
                onOpenSession = { sessionId, moduleIdStr ->
                    chatViewModel.selectSession(sessionId, AriyaModuleId.fromId(moduleIdStr))
                    onNavigateTopLevel(AriyaRoutes.CHAT)
                },
                onFloatingToggle = mainViewModel::setFloatingBubbleEnabled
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
                    },
                    autoListenOnEntry = voiceAutoListenPending,
                    onConsumeAutoListen = onConsumeVoiceAutoListen
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.VOICE_AI.title(lang),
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
                onSetAiResponseLanguage = mainViewModel::setAiResponseLanguage,
                onSetVoicePersona = mainViewModel::setVoicePersona,
                onSetVoiceTuning = mainViewModel::setVoiceTuning,
                onSetWakeWordEnabled = mainViewModel::setWakeWordEnabled,
                onSetControlMode = mainViewModel::setControlMode,
                onSetAiModelProfile = mainViewModel::setAiModelProfile,
                onSetThemeMode = mainViewModel::setThemeMode,
                onSetMemoryEnabled = mainViewModel::setMemoryEnabled,
                onSetNotificationsEnabled = mainViewModel::setNotificationsEnabled,
                onSetFloatingBubbleEnabled = mainViewModel::setFloatingBubbleEnabled,
                onEmergencyStopAll = mainViewModel::emergencyStopAll,
                onNavigate = { navController.navigate(it) }
            )
        }

        composable(AriyaRoutes.CONTENT_GENERATOR) {
            if (isEnabled(AriyaModuleId.CONTENT_GENERATOR)) {
                ContentGeneratorScreen(
                    preferences = preferences,
                    viewModel = contentGeneratorViewModel,
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.CONTENT_GENERATOR.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.MULTI_APP_WORKFLOW) {
            if (isEnabled(AriyaModuleId.MULTI_APP_WORKFLOW)) {
                MultiAppWorkflowScreen(
                    preferences = preferences,
                    viewModel = automationViewModel,
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.MULTI_APP_WORKFLOW.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.CUSTOM_SHORTCUTS) {
            if (isEnabled(AriyaModuleId.CUSTOM_SHORTCUTS)) {
                CustomShortcutsScreen(
                    preferences = preferences,
                    viewModel = automationViewModel,
                    onNavigate = { route ->
                        if (route in listOf(AriyaRoutes.HOME, AriyaRoutes.CHAT, AriyaRoutes.VOICE, AriyaRoutes.HUB, AriyaRoutes.SETTINGS)) {
                            onNavigateTopLevel(route)
                        } else {
                            navController.navigate(route)
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.CUSTOM_SHORTCUTS.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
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
                    language = lang,
                    title = AriyaModuleId.MOBILE_CONTROL.title(lang),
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
                    language = lang,
                    title = AriyaModuleId.SCREEN_INTELLIGENCE.title(lang),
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
                onToggleWakeWord = mainViewModel::setWakeWordEnabled,
                onEmergencyStopAll = mainViewModel::emergencyStopAll,
                onNavigate = { navController.navigate(it) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.TRANSLATOR) {
            if (isEnabled(AriyaModuleId.TRANSLATION_AI)) {
                TranslatorScreen(
                    preferences = preferences,
                    viewModel = translatorViewModel,
                    onBack = { navController.popBackStack() },
                    onSpeakArabicOrBengali = { voiceViewModel.speakText(it) }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.TRANSLATION_AI.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.CAMERA_AI) {
            if (isEnabled(AriyaModuleId.CAMERA_AI)) {
                CameraAiScreen(
                    preferences = preferences,
                    viewModel = cameraAiViewModel,
                    onBack = { navController.popBackStack() },
                    onSpeakText = { voiceViewModel.speakText(it) }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.CAMERA_AI.title(lang),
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
                preferences = preferences,
                viewModel = plannerViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.GAME_ASSISTANT) {
            if (isEnabled(AriyaModuleId.GAME_ASSISTANT)) {
                GameAssistantScreen(
                    preferences = preferences,
                    viewModel = gameAssistantViewModel,
                    autoExplainOnEntry = gameAutoExplainPending,
                    onConsumeAutoExplain = onConsumeGameAutoExplain,
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.GAME_ASSISTANT.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.TRADING_GUARD) {
            if (isEnabled(AriyaModuleId.TRADING_GUARD)) {
                TradingGuardScreen(
                    preferences = preferences,
                    viewModel = tradingGuardViewModel,
                    onBack = { navController.popBackStack() }
                )
            } else {
                DisabledPluginScreen(
                    language = lang,
                    title = AriyaModuleId.TRADING_GUARD.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }

        composable(AriyaRoutes.EXPENSE_MANAGER) {
            ExpenseManagerScreen(
                preferences = preferences,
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
                preferences = preferences,
                viewModel = securityPluginViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.ROUTINES) {
            RoutinesScreen(
                preferences = preferences,
                viewModel = routinesViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(AriyaRoutes.PRIVACY_LOG) {
            PrivacyLogScreen(
                preferences = preferences,
                viewModel = privacyLogViewModel,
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
                    language = lang,
                    title = moduleId.title(lang),
                    onOpenPlugins = { navController.navigate(AriyaRoutes.PLUGINS) }
                )
            }
        }
    }
}

@Composable
private fun DisabledPluginScreen(
    language: AppLanguage,
    title: String,
    onOpenPlugins: () -> Unit
) {
    AriyaScreenBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            ModuleDisabledCard(
                moduleTitle = title,
                onOpenPlugins = onOpenPlugins,
                language = language
            )
        }
    }
}
