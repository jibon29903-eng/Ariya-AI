package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.service.AriyaFloatingBubbleService
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.navigation.AriyaRoutes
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
    val strings = LocalizedStrings.forLanguage(preferences.language)
    var quickPrompt by remember { mutableStateOf("") }
    var showOverlayConsent by remember { mutableStateOf(false) }

    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar identity + Profile/Settings shortcut
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        Text(
                            text = "ARIYA AI V3.0 • ${preferences.voicePersona.bengaliName} • ${if (preferences.aiModelProfile.id == "fast") "Fast" else "Balanced"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onNavigate(AriyaRoutes.SETTINGS) },
                            modifier = Modifier.testTag("home_profile_settings_button")
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = strings.profileTitle, tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(
                            onClick = { onNavigate(AriyaRoutes.SETTINGS) },
                            modifier = Modifier.testTag("home_settings_shortcut")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = strings.navSettings)
                        }
                    }
                }
            }

            // V3.0 Hero Avatar + Waveform + Greeting + Voice Activation + Text Ask
            item {
                FuturisticCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "আসসালামু আলাইকুম! আমি ARIYA AI। কীভাবে সাহায্য করতে পারি?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "স্বাগতম, ${preferences.userName} • ${preferences.controlMode.labelBn}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AriyaOrbAvatar(
                            size = 86.dp,
                            isActive = true
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    VoiceWaveformVisualizer(
                        isListening = false,
                        isSpeaking = false,
                        rmsLevel = 0.25f
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Voice Activation + Floating Bubble Shortcut Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onNavigate(AriyaRoutes.VOICE) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_voice_activate_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ভয়েসে বলুন")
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
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_floating_bubble_button")
                        ) {
                            Icon(
                                Icons.Filled.BubbleChart,
                                contentDescription = null,
                                tint = if (isBubbleRunning) EmeraldSuccess else MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isBubbleRunning) "বাবল বন্ধ" else "ফ্লোটিং বাবল")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Language Switcher Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == preferences.language
                            FilterChip(
                                selected = selected,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.nativeName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("home_lang_${lang.code}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick Ask Input
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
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

            // V3.0 Core Quick Launch Grid (8 key actions)
            item {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "চ্যাট AI" else "Chat AI",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "বাংলা, ইংরেজি ও আরবি চ্যাট" else "Multi-language Gemini chat",
                            icon = Icons.Filled.ChatBubble,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_chat"),
                            onClick = { onNavigate(AriyaRoutes.CHAT) }
                        )
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "কনটেন্ট স্টুডিও" else "Content Studio",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "ক্যাপশন, হ্যাশট্যাগ ও মেসেজ" else "Captions, hashtags & polish",
                            icon = Icons.Filled.AutoAwesome,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_content_studio"),
                            onClick = { onNavigate(AriyaRoutes.CONTENT_GENERATOR) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "মাল্টি-অ্যাপ ফ্লো" else "Workflows",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "ভিডিও → ক্যাপশন → শেয়ার" else "Guided cross-app steps",
                            icon = Icons.Filled.AccountTree,
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_workflows"),
                            onClick = { onNavigate(AriyaRoutes.MULTI_APP_WORKFLOW) }
                        )
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "কাস্টম শর্টকাট" else "Shortcuts",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "নিজস্ব ম্যাক্রো ও এক-ট্যাপ" else "Custom macros & triggers",
                            icon = Icons.Filled.Bolt,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_shortcuts"),
                            onClick = { onNavigate(AriyaRoutes.CUSTOM_SHORTCUTS) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "আরবি ↔ বাংলা" else "Translator",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "সৌদি কর্মক্ষেত্র অনুবাদ" else "Arabic ↔ Bengali",
                            icon = Icons.Filled.Translate,
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_translator"),
                            onClick = { onNavigate(AriyaRoutes.TRANSLATOR) }
                        )
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "ক্যামেরা AI" else "Camera AI",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "ছবির বাংলা ব্যাখ্যা" else "Vision explanation",
                            icon = Icons.Filled.CameraAlt,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_camera"),
                            onClick = { onNavigate(AriyaRoutes.CAMERA_AI) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "মোবাইল কন্ট্রোল" else "Mobile Control",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "অ্যাপ, কল ও হোয়াটসঅ্যাপ" else "Apps, Calls & WhatsApp",
                            icon = Icons.Filled.PhoneAndroid,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_mobile_control"),
                            onClick = { onNavigate(AriyaRoutes.MOBILE_CONTROL) }
                        )
                        QuickActionTile(
                            title = if (preferences.language == AppLanguage.BENGALI) "স্ক্রিন কন্ট্রোল" else "Screen Control",
                            subtitle = if (preferences.language == AppLanguage.BENGALI) "স্ক্রিন বিশ্লেষণ ও অটোমেশন" else "Screen View & Accessibility",
                            icon = Icons.Filled.Visibility,
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tile_screen_intel"),
                            onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) }
                        )
                    }
                }
            }

            // Recent Conversations
            if (summary.recentSessions.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("সাম্প্রতিক কথোপকথন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(summary.recentSessions, key = { it.id }) { session ->
                            FuturisticCard(
                                onClick = { onOpenSession(session.id, session.moduleId) },
                                modifier = Modifier
                                    .width(196.dp)
                                    .testTag("home_recent_session_${session.id}")
                            ) {
                                Text(
                                    text = session.title.ifBlank { "ARIYA কথোপকথন" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = AriyaModuleId.fromId(session.moduleId).titleBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // Live Prayer & Planner + Memory Snapshot Row
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FuturisticCard(
                        onClick = { onNavigate(AriyaRoutes.PLANNER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_card_planner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = summary.prayerSummary.city.nameBn,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${summary.prayerSummary.nextPrayerNameBn} • ${summary.prayerSummary.nextPrayerTime}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "বাকি কাজ: ${summary.pendingTasksCount}টি",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FuturisticCard(
                        onClick = { onNavigate(AriyaRoutes.MEMORY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_card_memory")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "মেমোরি ও সুরক্ষা",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${summary.memoryCount} টি সংরক্ষিত",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (preferences.appLockEnabled) "অ্যাপ লক + গার্ড চালু"
                            else if (preferences.sensitiveDataGuardEnabled) "পাসওয়ার্ড গার্ড চালু"
                            else "গার্ড বন্ধ",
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
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "সব দেখুন →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onNavigate(AriyaRoutes.HUB) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("home_see_all_modules")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val featuredModules = listOf(
                    AriyaModuleId.CONTENT_GENERATOR,
                    AriyaModuleId.MULTI_APP_WORKFLOW,
                    AriyaModuleId.CUSTOM_SHORTCUTS,
                    AriyaModuleId.MOBILE_CONTROL,
                    AriyaModuleId.SCREEN_INTELLIGENCE,
                    AriyaModuleId.PERMISSION_DASHBOARD,
                    AriyaModuleId.TRADING_GUARD,
                    AriyaModuleId.LEARNING_TUTOR,
                    AriyaModuleId.JOB_ASSISTANT,
                    AriyaModuleId.EXPENSE_MANAGER,
                    AriyaModuleId.TRAVEL_ASSISTANT,
                    AriyaModuleId.SMART_WRITER,
                    AriyaModuleId.SECURITY_MANAGER,
                    AriyaModuleId.PLUGIN_MANAGER
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(featuredModules) { moduleId ->
                        val enabled = summary.enabledModules[moduleId.id] ?: true
                        ModuleChipCard(
                            moduleId = moduleId,
                            language = preferences.language,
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
            title = { Text("ফ্লোটিং বাবল অনুমতি") },
            text = {
                Text("অন্যান্য অ্যাপের ওপর ছোট ARIYA ভাসমান শর্টকাট বাবল দেখানোর জন্য Android-এর 'Display over other apps' অনুমতি প্রয়োজন। আপনি যেকোনো সময় বন্ধ করতে পারবেন। সেটিংস খুলবেন?")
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
                    Text("সেটিংস খুলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayConsent = false }) { Text("বাতিল") }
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
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = accent)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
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
    FuturisticCard(
        onClick = onClick,
        modifier = Modifier
            .width(172.dp)
            .testTag("home_module_${moduleId.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = moduleIcon(moduleId),
                contentDescription = moduleId.titleEn,
                tint = if (isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (isEnabled) "Active" else "Off",
                style = MaterialTheme.typography.labelSmall,
                color = if (isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (language == AppLanguage.BENGALI) moduleId.titleBn else moduleId.titleEn,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (language == AppLanguage.BENGALI) moduleId.descriptionBn else moduleId.descriptionEn,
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
    AriyaModuleId.TRADING_GUARD -> Icons.Filled.Shield
}
