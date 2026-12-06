package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.model.ErrorCatalog
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaScreenCaptureService
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import androidx.compose.foundation.layout.Box
import com.example.domain.model.GameModeStatus
import com.example.ui.components.FloatingGameBubble
import com.example.ui.viewmodel.GameAssistantViewModel

@Composable
fun GameAssistantScreen(
    preferences: UserPreferences,
    viewModel: GameAssistantViewModel,
    autoExplainOnEntry: Boolean = false,
    onConsumeAutoExplain: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)
    val extended = AriyaTheme.colors

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingLaunchPackage by viewModel.pendingLaunchPackage.collectAsStateWithLifecycle()

    val isGameModeActive by viewModel.isGameModeActive.collectAsStateWithLifecycle()
    val installedGames by viewModel.installedGames.collectAsStateWithLifecycle()
    val activeGame by viewModel.activeGame.collectAsStateWithLifecycle()
    val detectedFg by viewModel.detectedForegroundApp.collectAsStateWithLifecycle()
    val guidanceText by viewModel.guidanceText.collectAsStateWithLifecycle()
    val visualGuide by viewModel.visualGuide.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val visibleNodes by viewModel.visibleNodes.collectAsStateWithLifecycle()
    val isSecureScreenBlocked by viewModel.isSecureScreenBlocked.collectAsStateWithLifecycle()

    val isSharing by AriyaScreenCaptureService.isSharing.collectAsStateWithLifecycle()
    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()
    val isAccessibilityConnected by AriyaAccessibilityService.isServiceConnected.collectAsStateWithLifecycle()

    var manualGameInput by remember { mutableStateOf("") }
    var gameQuestion by remember { mutableStateOf("") }
    var showInAppBubblePreview by remember { mutableStateOf(false) }

    LaunchedEffect(pendingLaunchPackage) {
        if (pendingLaunchPackage != null) {
            val pkg = viewModel.consumePendingLaunchPackage()
            if (!pkg.isNullOrBlank()) {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(launchIntent) }
                } else {
                    viewModel.actionEngine.openAppByQuery(pkg, lang)
                }
            }
        }
    }

    val screenShareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            AriyaScreenCaptureService.startSharing(context, result.resultCode, data)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshGames()
    }

    LaunchedEffect(autoExplainOnEntry) {
        if (autoExplainOnEntry) {
            onConsumeAutoExplain()
            viewModel.analyzeGameScreen(focusOnMission = true, speakAloud = true)
        }
    }

    val quickPrompts = when (lang) {
        AppLanguage.BENGALI -> listOf(
            "এই গেমে কী করতে হবে?",
            "স্ক্রিনটা বুঝিয়ে বলো",
            "গেমের সেটিংস কীভাবে সহজ করবো?"
        )
        AppLanguage.ENGLISH -> listOf(
            "What should I do in this game?",
            "Explain the game screen controls",
            "How do I optimize game settings?"
        )
        AppLanguage.ARABIC -> listOf(
            "ماذا أفعل في هذه اللعبة؟",
            "اشرح عناصر التحكم على الشاشة",
            "كيف أضبط إعدادات اللعبة بسهولة؟"
        )
    }

    AriyaScreenBackground(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AriyaTopBar(
                title = ext.gameTitle,
                subtitle = ext.gameSubtitle,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshGames() },
                        modifier = Modifier.testTag("game_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.retry)
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Game Mode Status + Floating Game Helper Card
                item {
                    val isStatusTrulyActive = uiState.status == GameModeStatus.ACTIVE
                    val statusLabel = when (uiState.status) {
                        GameModeStatus.ACTIVE -> ext.gameModeActive
                        GameModeStatus.IDLE -> when (lang) {
                            AppLanguage.BENGALI -> "স্ট্যান্ডবাই (নিষ্ক্রিয়)"
                            AppLanguage.ENGLISH -> "Standby (Idle)"
                            AppLanguage.ARABIC -> "جاهز (خامل)"
                        }
                        GameModeStatus.STARTING -> when (lang) {
                            AppLanguage.BENGALI -> "শুরু হচ্ছে…"
                            AppLanguage.ENGLISH -> "Starting…"
                            AppLanguage.ARABIC -> "جارٍ البدء…"
                        }
                        GameModeStatus.PAUSED -> when (lang) {
                            AppLanguage.BENGALI -> "সাময়িক স্থগিত"
                            AppLanguage.ENGLISH -> "Paused"
                            AppLanguage.ARABIC -> "متوقف مؤقتًا"
                        }
                        GameModeStatus.STOPPED -> ext.gameModeInactive
                        GameModeStatus.ERROR -> when (lang) {
                            AppLanguage.BENGALI -> "ত্রুটি"
                            AppLanguage.ENGLISH -> "Error"
                            AppLanguage.ARABIC -> "خطأ"
                        }
                    }

                    FuturisticCard(
                        accentBorder = isStatusTrulyActive,
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Filled.SportsEsports,
                                    contentDescription = null,
                                    tint = if (isStatusTrulyActive) EmeraldSuccess else extended.goldLight,
                                    modifier = Modifier.size(30.dp)
                                )
                                Column {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = uiState.currentGameName ?: activeGame?.label ?: ext.gameSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = isStatusTrulyActive,
                                onCheckedChange = { viewModel.toggleGameMode(it) },
                                modifier = Modifier.testTag("game_mode_switch")
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusBadge(
                            text = statusLabel,
                            active = isStatusTrulyActive
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.toggleGameMode(!isGameModeActive) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isGameModeActive) CrimsonError else MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_mode_toggle_button")
                            ) {
                                Icon(
                                    if (isGameModeActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isGameModeActive) ext.gameStopModeBtn else ext.gameStartModeBtn)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!Settings.canDrawOverlays(context)) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        runCatching { context.startActivity(intent) }
                                    } else {
                                        viewModel.toggleFloatingGameHelper(!isBubbleRunning, lang)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_floating_helper_button")
                            ) {
                                Icon(Icons.Filled.BubbleChart, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isBubbleRunning) ext.gameFloatingStopBtn else ext.gameFloatingBtn)
                            }
                        }
                    }
                }

                // 2. Game Detection & Installed Game Selector
                item {
                    FuturisticCard(cornerRadius = 24.dp) {
                        Text(
                            text = ext.gameDetectTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = extended.goldLight
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (detectedFg != null) {
                            Text(
                                text = "${ext.gameForegroundLabel}: ${detectedFg!!.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = ext.gameNoForegroundHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = ext.gameInstalledTitle,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (installedGames.isEmpty()) {
                            Text(
                                text = ext.gameNoGamesInstalled,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(installedGames, key = { it.packageName }) { game ->
                                    val selected = activeGame?.packageName == game.packageName &&
                                        activeGame?.label == game.label
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.selectGame(game) },
                                        label = { Text(game.label) },
                                        modifier = Modifier.testTag("game_chip_${game.packageName}")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualGameInput,
                                onValueChange = { manualGameInput = it },
                                label = { Text(ext.gameCustomTitleHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("game_manual_input")
                            )
                            Button(
                                onClick = {
                                    if (manualGameInput.isNotBlank()) {
                                        viewModel.setManualGame(manualGameInput)
                                        manualGameInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("game_set_manual_button")
                            ) {
                                Text(ext.gameSetManualBtn)
                            }
                        }

                        if (activeGame != null && activeGame!!.packageName.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { viewModel.launchSelectedGame(lang) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("game_launch_selected_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${ext.gameLaunchBtn}: ${activeGame!!.label}")
                            }
                        }
                    }
                }

                // 3. Game Screen Vision & Quick Voice Guidance
                item {
                    FuturisticCard(accentBorder = isSharing, cornerRadius = 24.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = ext.gameScreenVisionTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusBadge(
                            text = if (isSharing) ext.screenShareActive else ext.screenShareInactive,
                            active = isSharing
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (isSharing) {
                                        AriyaScreenCaptureService.stopSharing(context)
                                    } else {
                                        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        screenShareLauncher.launch(mpm.createScreenCaptureIntent())
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSharing) CrimsonError else MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_screen_share_button")
                            ) {
                                Icon(Icons.Filled.ScreenShare, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSharing) ext.screenStopShareBtn else ext.screenStartShareBtn)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.analyzeGameScreen(focusOnMission = false) },
                                enabled = !isAnalyzing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_explain_screen_button")
                            ) {
                                Text(ext.gameScreenExplainBtn)
                            }
                            OutlinedButton(
                                onClick = { viewModel.analyzeGameScreen(focusOnMission = true) },
                                enabled = !isAnalyzing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_mission_help_button")
                            ) {
                                Text(ext.gameMissionHelpBtn)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.showLayoutTips(lang) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_layout_tips_button")
                            ) {
                                Text(ext.gameLayoutTipsBtn)
                            }
                            OutlinedButton(
                                onClick = { showInAppBubblePreview = !showInAppBubblePreview },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_preview_bubble_button")
                            ) {
                                Text(if (showInAppBubblePreview) "Hide Orb" else "Preview Orb")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = ext.gameQuickVoiceTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.goldLight
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickPrompts) { prompt ->
                                AssistChip(
                                    onClick = { viewModel.askGameQuestion(prompt) },
                                    label = { Text(prompt) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = gameQuestion,
                                onValueChange = { gameQuestion = it },
                                label = { Text(strings.askAriyaHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("game_question_input")
                            )
                            IconButton(
                                onClick = {
                                    if (gameQuestion.isNotBlank()) {
                                        viewModel.askGameQuestion(gameQuestion)
                                        gameQuestion = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("game_question_send")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send)
                            }
                        }
                    }
                }

                if (isSecureScreenBlocked) {
                    item {
                        val blocked = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, lang)
                        FuturisticCard(cornerRadius = 20.dp) {
                            Text(
                                text = blocked.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonError,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("game_secure_blocked_banner")
                            )
                        }
                    }
                } else if (statusBanner.isNotBlank()) {
                    item {
                        FuturisticCard(cornerRadius = 20.dp) {
                            Text(
                                text = statusBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                color = extended.goldLight
                            )
                        }
                    }
                }

                val activeGuide = visualGuide ?: uiState.guide
                if (activeGuide != null) {
                    item {
                        FuturisticCard(
                            accentBorder = true,
                            cornerRadius = 24.dp,
                            modifier = Modifier.testTag("game_visual_guide_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ext.gameScreenVisionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = extended.goldLight
                                )
                                IconButton(onClick = { viewModel.stopSpeaking() }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = strings.stopSpeaking)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${ext.gameGuideGoalLabel}: ${activeGuide.goal}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldSuccess
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (activeGuide.nextSteps.isNotEmpty()) {
                                Text(
                                    text = "${ext.gameGuideNextStepLabel}:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                activeGuide.nextSteps.forEach { step ->
                                    Text(
                                        text = "• $step",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "${ext.gameGuideNextStepLabel}: ${activeGuide.nextStep}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (activeGuide.warnings.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${ext.gameGuideWarningLabel}:",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extended.goldLight
                                )
                                activeGuide.warnings.forEach { warn ->
                                    Text(
                                        text = "⚠️ $warn",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.goldLight,
                                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                                    )
                                }
                            } else if (activeGuide.warning.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${ext.gameGuideWarningLabel}: ${activeGuide.warning}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.goldLight
                                )
                            }
                        }
                    }
                } else if (isAnalyzing || guidanceText.isNotBlank() || uiState.spokenReply.isNotBlank()) {
                    item {
                        FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isAnalyzing) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = ext.gameScreenVisionTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                IconButton(onClick = { viewModel.stopSpeaking() }) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = strings.stopSpeaking)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (guidanceText.isNotBlank()) guidanceText else uiState.spokenReply,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                if (!uiState.limitationNotice.isNullOrBlank()) {
                    item {
                        FuturisticCard(cornerRadius = 20.dp) {
                            Text(
                                text = uiState.limitationNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.goldLight
                            )
                        }
                    }
                }

                // Disclaimer on visual-only placement
                item {
                    FuturisticCard(cornerRadius = 20.dp) {
                        Text(
                            text = "ℹ️ ${ext.gameDisclaimer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.goldLight
                        )
                    }
                }

                // Dedicated Honest Limitation Card
                item {
                    FuturisticCard(cornerRadius = 24.dp) {
                        Text(
                            text = ext.gameLimitationTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = extended.goldLight
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = ext.gameLimitationBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Action Log Card
                if (uiState.actionLog.isNotEmpty()) {
                    item {
                        FuturisticCard(cornerRadius = 24.dp) {
                            Text(
                                text = ext.gameActionLogTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.goldLight
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            uiState.actionLog.take(6).forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = entry.timeFormatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Safe Accessibility Assistance & Controls
                item {
                    FuturisticCard(cornerRadius = 24.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = extended.goldLight)
                            Text(
                                text = ext.gameControlsHelpTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusBadge(
                            text = if (isAccessibilityConnected) strings.activeSuffix else strings.wakeWordStandbyBadge,
                            active = isAccessibilityConnected
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.inspectGameAccessibilityUi(lang) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_inspect_ui_button")
                            ) {
                                Text(ext.gameInspectUiBtn)
                            }
                            OutlinedButton(
                                onClick = { viewModel.actionEngine.openSystemSettings("accessibility", lang) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("game_open_accessibility_button")
                            ) {
                                Text(ext.screenAccessibilityOpenBtn)
                            }
                        }

                        if (visibleNodes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(visibleNodes.filter { it.isClickable }.take(10)) { node ->
                                    AssistChip(
                                        onClick = { viewModel.performSafeNodeClick(node.label) },
                                        label = { Text(node.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Strict Fair-Play & Anti-Cheat Safety Card
                item {
                    FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldSuccess)
                            Text(
                                text = ext.gameSafetyTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = ext.gameSafetyBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (showInAppBubblePreview) {
            FloatingGameBubble(
                gameName = uiState.currentGameName.orEmpty(),
                isListening = uiState.isListening,
                onSendCommand = { cmd -> viewModel.onCommand(cmd) },
                onVoiceClick = { viewModel.onCommand("গেমের স্ক্রিন বুঝিয়ে দাও") },
                onExplainScreenClick = { viewModel.analyzeGameScreen(focusOnMission = false) },
                onLayoutTipsClick = { viewModel.showLayoutTips(lang) },
                onClose = { showInAppBubblePreview = false },
                language = lang,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            )
        }
    }
}
