package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaWakeWordService
import com.example.service.WakeEngineState
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.FuturisticCard
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.HomeDashboardSummary

@Composable
fun HomeScreen(
    preferences: UserPreferences,
    summary: HomeDashboardSummary,
    onLanguageChange: (AppLanguage) -> Unit,
    onQuickAsk: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenModule: (AriyaModuleId) -> Unit,
    onOpenSession: (Long, String) -> Unit = { _, _ -> },
    onFloatingToggle: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val extStrings = ExtendedLocalizedStrings.forLanguage(lang)
    val extended = AriyaTheme.colors
    var quickPrompt by remember { mutableStateOf("") }
    var showOverlayConsent by remember { mutableStateOf(false) }

    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()
    val wakeEngineState by AriyaWakeWordService.engineState.collectAsStateWithLifecycle()
    val isWakeTrulyListening = wakeEngineState == WakeEngineState.LISTENING

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    val modelBadge = if (preferences.aiModelProfile.id == "fast") {
        loc("ফাস্ট", "Fast", "سريع")
    } else {
        loc("ব্যালেন্সড", "Balanced", "متوازن")
    }

    AriyaScreenBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // V4.0 Top Bar: Brand + Selected Persona + AI Mode + Profile & Settings
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(50))
                            .background(extended.glassTop.copy(alpha = 0.78f))
                            .border(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(extended.gold.copy(alpha = 0.50f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.38f))
                                ),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    when (wakeEngineState) {
                                        WakeEngineState.LISTENING -> EmeraldSuccess
                                        WakeEngineState.FAILED -> CrimsonError
                                        else -> extended.goldLight
                                    }
                                )
                        )
                        Text(
                            text = "${strings.appHeaderVersion} • ${preferences.voicePersona.displayName(lang)} • $modelBadge",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = extended.goldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { onNavigate(AriyaRoutes.SETTINGS) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(extended.glassTop.copy(alpha = 0.68f))
                                .border(1.dp, extended.glassBorder, CircleShape)
                                .testTag("home_profile_settings_button")
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = strings.profileTitle, tint = extended.goldLight)
                        }
                        IconButton(
                            onClick = { onNavigate(AriyaRoutes.SETTINGS) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(extended.glassTop.copy(alpha = 0.68f))
                                .border(1.dp, extended.glassBorder, CircleShape)
                                .testTag("home_settings_shortcut")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = strings.navSettings, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            // V4.0 Flagship Hero Orb + Localized Greeting + Wake Status + Waveform + Voice & Bubble + Quick Ask
            item {
                FuturisticCard(
                    accentBorder = true,
                    cornerRadius = 28.dp,
                    contentPadding = 22.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val orbWakeLabel = when (wakeEngineState) {
                            WakeEngineState.LISTENING -> strings.wakeWordActiveBadge
                            WakeEngineState.RECONNECTING -> strings.wakeWordReconnecting
                            WakeEngineState.STARTING -> strings.wakeWordStartingBadge
                            WakeEngineState.FAILED -> strings.wakeWordFailedBadge
                            WakeEngineState.STOPPED -> null
                        }
                        AriyaOrbAvatar(
                            size = 132.dp,
                            isActive = true,
                            statusLabel = orbWakeLabel
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.homeGreetingFull,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.welcomeBack}, ${preferences.displayUserName(lang)} • ${preferences.controlMode.label(lang)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            color = extended.goldLight
                        )

                        if (orbWakeLabel != null) {
                            val pillColor = when (wakeEngineState) {
                                WakeEngineState.LISTENING -> EmeraldSuccess
                                WakeEngineState.FAILED -> CrimsonError
                                else -> extended.goldLight
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = pillColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, pillColor.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Icon(Icons.Filled.Hearing, contentDescription = null, tint = pillColor, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = orbWakeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pillColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        VoiceWaveformVisualizer(
                            isListening = isWakeTrulyListening,
                            isSpeaking = false,
                            rmsLevel = if (isWakeTrulyListening) 0.45f else 0.24f
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Voice Activation + Floating Bubble Shortcut Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onNavigate(AriyaRoutes.VOICE) },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = MaterialTheme.colorScheme.primary)
                                    .testTag("home_voice_activate_button")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.speakNow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!Settings.canDrawOverlays(context)) {
                                        showOverlayConsent = true
                                    } else if (isBubbleRunning) {
                                        AriyaFloatingBubbleService.stop(context)
                                        onFloatingToggle(false)
                                    } else {
                                        val started = AriyaFloatingBubbleService.start(context)
                                        onFloatingToggle(started)
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isBubbleRunning) EmeraldSuccess else extended.gold.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("home_floating_bubble_button")
                            ) {
                                Icon(
                                    Icons.Filled.BubbleChart,
                                    contentDescription = null,
                                    tint = if (isBubbleRunning) EmeraldSuccess else extended.goldLight
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBubbleRunning) {
                                        "${strings.floatingBubbleLabel} (${strings.activeSuffix})"
                                    } else {
                                        strings.floatingBubbleLabel
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Central UI Language Switcher Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppLanguage.entries.forEach { langOption ->
                                val selected = langOption == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onLanguageChange(langOption) },
                                    shape = RoundedCornerShape(16.dp),
                                    label = {
                                        Text(
                                            text = langOption.nativeName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = extended.gold.copy(alpha = 0.22f),
                                        selectedLabelColor = extended.goldLight
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        selectedBorderColor = extended.goldLight.copy(alpha = 0.7f),
                                        borderColor = extended.glassBorder
                                    ),
                                    modifier = Modifier.testTag("home_lang_${langOption.code}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Quick Ask Input
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = quickPrompt,
                                onValueChange = { quickPrompt = it },
                                placeholder = {
                                    Text(
                                        text = strings.askAriyaHint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = extended.goldLight,
                                    unfocusedBorderColor = extended.glassBorder,
                                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_quick_ask_input")
                            )
                            IconButton(
                                onClick = {
                                    if (quickPrompt.isNotBlank()) {
                                        val prompt = quickPrompt
                                        quickPrompt = ""
                                        onQuickAsk(prompt)
                                    } else {
                                        onNavigate(AriyaRoutes.CHAT)
                                    }
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = extended.gold)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                extended.gold
                                            )
                                        )
                                    )
                                    .testTag("home_quick_ask_send")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.send,
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // V4.0 Quick Launch Grid (8 Required Localized Tiles)
            item {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickActionTile(
                            title = strings.tileChatAi,
                            subtitle = AriyaModuleId.CHAT_AI.description(lang),
                            icon = Icons.Filled.ChatBubble,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_chat"),
                            onClick = { onNavigate(AriyaRoutes.CHAT) }
                        )
                        QuickActionTile(
                            title = strings.tileVoiceAi,
                            subtitle = AriyaModuleId.VOICE_AI.description(lang),
                            icon = Icons.Filled.GraphicEq,
                            accent = extended.goldLight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_voice"),
                            onClick = { onNavigate(AriyaRoutes.VOICE) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickActionTile(
                            title = strings.tileScreenControl,
                            subtitle = AriyaModuleId.SCREEN_INTELLIGENCE.description(lang),
                            icon = Icons.Filled.Visibility,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_screen_intel"),
                            onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) }
                        )
                        QuickActionTile(
                            title = strings.tileAutomation,
                            subtitle = AriyaModuleId.MULTI_APP_WORKFLOW.description(lang),
                            icon = Icons.Filled.AccountTree,
                            accent = extended.goldLight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_workflows"),
                            onClick = { onNavigate(AriyaRoutes.MULTI_APP_WORKFLOW) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickActionTile(
                            title = strings.tileContentStudio,
                            subtitle = AriyaModuleId.CONTENT_GENERATOR.description(lang),
                            icon = Icons.Filled.AutoAwesome,
                            accent = extended.goldLight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_content_studio"),
                            onClick = { onNavigate(AriyaRoutes.CONTENT_GENERATOR) }
                        )
                        QuickActionTile(
                            title = strings.tileMemory,
                            subtitle = AriyaModuleId.MEMORY.description(lang),
                            icon = Icons.Filled.Memory,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_memory"),
                            onClick = { onNavigate(AriyaRoutes.MEMORY) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickActionTile(
                            title = strings.tileCameraAi,
                            subtitle = AriyaModuleId.CAMERA_AI.description(lang),
                            icon = Icons.Filled.CameraAlt,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_camera"),
                            onClick = { onNavigate(AriyaRoutes.CAMERA_AI) }
                        )
                        QuickActionTile(
                            title = strings.tileSettings,
                            subtitle = loc("ভাষা, ভয়েস ও প্রাইভেসি", "Language, Voice & Privacy", "اللغة والصوت والخصوصية"),
                            icon = Icons.Filled.Settings,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_settings"),
                            onClick = { onNavigate(AriyaRoutes.SETTINGS) }
                        )
                    }
                    // V5.0 Universal Game Assistant Spotlight Card
                    FuturisticCard(
                        accentBorder = true,
                        onClick = { onNavigate(AriyaRoutes.GAME_ASSISTANT) },
                        cornerRadius = 24.dp,
                        contentPadding = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_tile_game_assistant")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(extended.gold.copy(alpha = 0.2f))
                                    .border(1.dp, extended.goldLight.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SportsEsports,
                                    contentDescription = AriyaModuleId.GAME_ASSISTANT.title(lang),
                                    tint = extended.goldLight,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${AriyaModuleId.GAME_ASSISTANT.title(lang)} • V6.1",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = extended.goldLight
                                )
                                Text(
                                    text = AriyaModuleId.GAME_ASSISTANT.description(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    // V6.0 Routines & Privacy Log Quick Row
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickActionTile(
                            title = extStrings.routinesTitle,
                            subtitle = extStrings.routinesSubtitle,
                            icon = Icons.Filled.Schedule,
                            accent = extended.goldLight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_routines"),
                            onClick = { onNavigate(AriyaRoutes.ROUTINES) }
                        )
                        QuickActionTile(
                            title = extStrings.privacyLogTitle,
                            subtitle = extStrings.privacyLogSubtitle,
                            icon = Icons.Filled.Shield,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_privacy_log"),
                            onClick = { onNavigate(AriyaRoutes.PRIVACY_LOG) }
                        )
                    }
                }
            }

            // Recent Conversations
            if (summary.recentSessions.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = extended.goldLight)
                        Text(strings.recentConversations, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(summary.recentSessions, key = { it.id }) { session ->
                            FuturisticCard(
                                onClick = { onOpenSession(session.id, session.moduleId) },
                                cornerRadius = 24.dp,
                                contentPadding = 16.dp,
                                modifier = Modifier
                                    .width(210.dp)
                                    .testTag("home_recent_session_${session.id}")
                            ) {
                                Text(
                                    text = session.title.ifBlank { loc("ARIYA কথোপকথন", "ARIYA Chat", "محادثة أريا") },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = AriyaModuleId.fromId(session.moduleId).title(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.goldLight
                                )
                            }
                        }
                    }
                }
            }

            // Live Prayer & Planner + Memory Snapshot Row
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FuturisticCard(
                        onClick = { onNavigate(AriyaRoutes.PLANNER) },
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_card_planner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = extended.goldLight)
                            Text(
                                text = summary.prayerSummary.city.localizedName(lang),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${summary.prayerSummary.nextPrayerName(lang)} • ${summary.prayerSummary.nextPrayerTime}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = extended.goldLight
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${strings.pendingTasksLabel}: ${summary.pendingTasksCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FuturisticCard(
                        onClick = { onNavigate(AriyaRoutes.MEMORY) },
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_card_memory")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = strings.memoryAndSecurity,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${summary.memoryCount} ${strings.memorySavedItems}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                preferences.appLockEnabled -> strings.appLockActive
                                preferences.sensitiveDataGuardEnabled -> loc("পাসওয়ার্ড গার্ড চালু", "Password Guard On", "حماية كلمة المرور مفعلة")
                                else -> strings.appLockInactive
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ARIYA Brain Specialized Modules Carousel
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.brainModules,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.seeAllArrow,
                        style = MaterialTheme.typography.labelLarge,
                        color = extended.goldLight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onNavigate(AriyaRoutes.HUB) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("home_see_all_modules")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val featuredModules = listOf(
                    AriyaModuleId.GAME_ASSISTANT,
                    AriyaModuleId.CONTENT_GENERATOR,
                    AriyaModuleId.MULTI_APP_WORKFLOW,
                    AriyaModuleId.CUSTOM_SHORTCUTS,
                    AriyaModuleId.MOBILE_CONTROL,
                    AriyaModuleId.SCREEN_INTELLIGENCE,
                    AriyaModuleId.PERMISSION_DASHBOARD,
                    AriyaModuleId.TRANSLATION_AI,
                    AriyaModuleId.TRADING_GUARD,
                    AriyaModuleId.LEARNING_TUTOR,
                    AriyaModuleId.JOB_ASSISTANT,
                    AriyaModuleId.EXPENSE_MANAGER,
                    AriyaModuleId.TRAVEL_ASSISTANT,
                    AriyaModuleId.SMART_WRITER,
                    AriyaModuleId.SECURITY_MANAGER,
                    AriyaModuleId.PLUGIN_MANAGER
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(featuredModules) { moduleId ->
                        val enabled = summary.enabledModules[moduleId.id] ?: true
                        ModuleChipCard(
                            moduleId = moduleId,
                            language = lang,
                            isEnabled = enabled,
                            onClick = { onOpenModule(moduleId) }
                        )
                    }
                }
            }
        }
    }

    if (showOverlayConsent) {
        AlertDialog(
            onDismissRequest = { showOverlayConsent = false },
            title = { Text(strings.floatingBubbleLabel) },
            text = {
                Text(
                    loc(
                        "অন্যান্য অ্যাপের ওপর ছোট ARIYA ভাসমান শর্টকাট বাবল দেখানোর জন্য Android-এর 'Display over other apps' অনুমতি প্রয়োজন। আপনি যেকোনো সময় বন্ধ করতে পারবেন। সেটিংস খুলবেন?",
                        "Showing the floating ARIYA shortcut bubble over other apps requires Android's 'Display over other apps' permission. You can turn it off anytime. Open Settings?",
                        "لعرض فقاعة ARIYA العائمة فوق التطبيقات، يلزم منح إذن العرض فوق التطبيقات الأخرى من إعدادات أندرويد. هل تريد فتح الإعدادات؟"
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    showOverlayConsent = false
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    runCatching { context.startActivity(intent) }
                }) {
                    Text(strings.open)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayConsent = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FuturisticCard(
        onClick = onClick,
        cornerRadius = 24.dp,
        contentPadding = 18.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = accent)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.24f),
                            accent.copy(alpha = 0.10f)
                        )
                    )
                )
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ModuleChipCard(
    moduleId: AriyaModuleId,
    language: AppLanguage,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    val gold = AriyaTheme.colors.goldLight
    val activeLabel = when (language) {
        AppLanguage.BENGALI -> "সক্রিয়"
        AppLanguage.ENGLISH -> "Active"
        AppLanguage.ARABIC -> "نشط"
    }
    val offLabel = when (language) {
        AppLanguage.BENGALI -> "বন্ধ"
        AppLanguage.ENGLISH -> "Off"
        AppLanguage.ARABIC -> "متوقف"
    }
    FuturisticCard(
        onClick = onClick,
        cornerRadius = 24.dp,
        contentPadding = 16.dp,
        modifier = Modifier
            .width(184.dp)
            .testTag("home_module_${moduleId.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background((if (isEnabled) gold else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = moduleIcon(moduleId),
                    contentDescription = moduleId.title(language),
                    tint = if (isEnabled) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = if (isEnabled) activeLabel else offLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = moduleId.title(language),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = moduleId.description(language),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun moduleIcon(moduleId: AriyaModuleId): ImageVector = when (moduleId) {
    AriyaModuleId.CHAT_AI -> Icons.Filled.ChatBubble
    AriyaModuleId.VOICE_AI -> Icons.Filled.GraphicEq
    AriyaModuleId.CONTENT_GENERATOR -> Icons.Filled.AutoAwesome
    AriyaModuleId.MULTI_APP_WORKFLOW -> Icons.Filled.AccountTree
    AriyaModuleId.CUSTOM_SHORTCUTS -> Icons.Filled.Bolt
    AriyaModuleId.FLOATING_BUBBLE -> Icons.Filled.BubbleChart
    AriyaModuleId.MOBILE_CONTROL -> Icons.Filled.PhoneAndroid
    AriyaModuleId.SCREEN_INTELLIGENCE -> Icons.Filled.Visibility
    AriyaModuleId.PERMISSION_DASHBOARD -> Icons.Filled.AdminPanelSettings
    AriyaModuleId.TRANSLATION_AI -> Icons.Filled.Translate
    AriyaModuleId.CAMERA_AI -> Icons.Filled.CameraAlt
    AriyaModuleId.MEMORY -> Icons.Filled.Memory
    AriyaModuleId.DAILY_PLANNER -> Icons.Filled.CalendarMonth
    AriyaModuleId.LEARNING_TUTOR -> Icons.Filled.School
    AriyaModuleId.JOB_ASSISTANT -> Icons.Filled.Work
    AriyaModuleId.EXPENSE_MANAGER -> Icons.Filled.AccountBalanceWallet
    AriyaModuleId.TRAVEL_ASSISTANT -> Icons.Filled.FlightTakeoff
    AriyaModuleId.SMART_WRITER -> Icons.Filled.EditNote
    AriyaModuleId.SECURITY_MANAGER -> Icons.Filled.Security
    AriyaModuleId.PLUGIN_MANAGER -> Icons.Filled.Extension
    AriyaModuleId.GAME_ASSISTANT -> Icons.Filled.SportsEsports
    AriyaModuleId.TRADING_GUARD -> Icons.Filled.Shield
}
