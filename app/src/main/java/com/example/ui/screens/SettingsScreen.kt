package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.BuildConfig
import com.example.data.preferences.UserPreferences
import com.example.domain.LocalizedStrings
import com.example.domain.PrayerTimeCalculator
import com.example.model.AiModelProfile
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ControlMode
import com.example.model.VoicePersona
import com.example.service.AriyaFloatingBubbleService
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.AriyaTheme
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onSetUserName: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetVoicePersona: (VoicePersona) -> Unit,
    onSetVoiceTuning: (Float, Float) -> Unit,
    onSetControlMode: (ControlMode) -> Unit,
    onSetAiModelProfile: (AiModelProfile) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetFloatingBubbleEnabled: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalizedStrings.forLanguage(preferences.language)
    var nameDraft by remember(preferences.userName) { mutableStateOf(preferences.userName) }
    val city = PrayerTimeCalculator.cityById(preferences.prayerCityId)
    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.settingsTitle,
            subtitle = "ARIYA AI V${BuildConfig.VERSION_NAME}"
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Section
            item {
                FuturisticCard(accentBorder = true, cornerRadius = 26.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AriyaOrbAvatar(size = 76.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.profileTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "শহর: ${city.nameBn} • কণ্ঠ: ${preferences.voicePersona.bengaliName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AriyaTheme.colors.goldLight
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = { Text("আপনার নাম") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_name_input")
                        )
                        Button(
                            onClick = { onSetUserName(nameDraft) },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("settings_name_save")
                        ) {
                            Text("সেভ")
                        }
                    }
                }
            }

            // Language Settings
            item {
                FuturisticCard {
                    Text("ভাষা নির্বাচন (Language)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = lang == preferences.language,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.nativeName) },
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            )
                        }
                    }
                }
            }

            // Voice Persona Settings
            item {
                FuturisticCard {
                    Text("ভয়েস পারসোনা (Voice Persona)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoicePersona.entries.take(2).forEach { persona ->
                                FilterChip(
                                    selected = persona == preferences.voicePersona,
                                    onClick = { onSetVoicePersona(persona) },
                                    label = { Text("${persona.bengaliName} (${persona.englishName})") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoicePersona.entries.drop(2).forEach { persona ->
                                FilterChip(
                                    selected = persona == preferences.voicePersona,
                                    onClick = { onSetVoicePersona(persona) },
                                    label = { Text("${persona.bengaliName} (${persona.englishName})") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "ভয়েস স্পিড: ${String.format(Locale.US, "%.2fx", preferences.voiceSpeedMultiplier)} • পিচ: ${String.format(Locale.US, "%.2fx", preferences.voicePitchMultiplier)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Slider(
                            value = preferences.voiceSpeedMultiplier,
                            onValueChange = { onSetVoiceTuning(it, preferences.voicePitchMultiplier) },
                            valueRange = 0.7f..1.4f
                        )
                        Slider(
                            value = preferences.voicePitchMultiplier,
                            onValueChange = { onSetVoiceTuning(preferences.voiceSpeedMultiplier, it) },
                            valueRange = 0.75f..1.35f
                        )
                    }
                }
            }

            // Dual Mobile Control Mode Settings
            item {
                FuturisticCard(accentBorder = true) {
                    Text("মোবাইল কন্ট্রোল মোড (Control Mode)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ControlMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == preferences.controlMode,
                                onClick = { onSetControlMode(mode) },
                                label = { Text(if (mode == ControlMode.BASIC) "Basic Mode" else "Advanced Mode") },
                                modifier = Modifier.testTag("settings_control_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preferences.controlMode.labelBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // AI Model Profile Selection (Balanced vs Fast)
            item {
                FuturisticCard {
                    Text("AI মডেল প্রোফাইল (ARIYA Brain V3.1)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiModelProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = profile == preferences.aiModelProfile,
                                onClick = { onSetAiModelProfile(profile) },
                                label = { Text(if (profile == AiModelProfile.BALANCED) "Balanced Pro" else "Fast Lite") },
                                modifier = Modifier.testTag("settings_ai_profile_${profile.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${preferences.aiModelProfile.titleBn} — ${preferences.aiModelProfile.subtitleBn}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Floating Bubble Overlay + Automation Tools
            item {
                FuturisticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ফ্লোটিং অ্যাসিস্ট্যান্ট বাবল", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("অন্য অ্যাপের ওপর ছোট ভাসমান শর্টকাট আইকন (ওভারলে অনুমতি প্রয়োজন)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isBubbleRunning,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    AriyaFloatingBubbleService.stop(context)
                                    onSetFloatingBubbleEnabled(false)
                                } else if (Settings.canDrawOverlays(context)) {
                                    val started = AriyaFloatingBubbleService.start(context)
                                    onSetFloatingBubbleEnabled(started)
                                } else {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    runCatching { context.startActivity(intent) }
                                }
                            },
                            modifier = Modifier.testTag("settings_floating_bubble_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.CONTENT_GENERATOR) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("স্টুডিও")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.MULTI_APP_WORKFLOW) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AccountTree, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ওয়ার্কফ্লো")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.CUSTOM_SHORTCUTS) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("শর্টকাট")
                        }
                    }
                }
            }

            // Theme Settings
            item {
                FuturisticCard {
                    Text("থিম নির্বাচন (Theme)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == preferences.themeMode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.labelBn, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("settings_theme_${mode.id}")
                            )
                        }
                    }
                }
            }

            // Memory, Notifications & Privacy Shortcuts
            item {
                FuturisticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("কথোপকথন মেমোরি", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("সংরক্ষিত নোট দিয়ে উত্তর উন্নত করুন", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = preferences.memoryEnabled, onCheckedChange = onSetMemoryEnabled)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ইন-অ্যাপ সতর্কতা ব্যানার", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("অ্যাপের ভেতর গুরুত্বপূর্ণ সতর্কতা দেখান", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = preferences.notificationsEnabled, onCheckedChange = onSetNotificationsEnabled)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.MEMORY) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Memory, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("মেমোরি")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.SECURITY) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("প্রাইভেসি")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(AriyaRoutes.PERMISSIONS_DASHBOARD) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_permissions_dashboard")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("পারমিশন ড্যাশবোর্ড ও ইমার্জেন্সি স্টপ")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(AriyaRoutes.PLUGINS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Extension, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("প্লাগইন স্টোর ও মডিউল ব্যবস্থাপনা")
                    }
                }
            }

            // About ARIYA AI
            item {
                FuturisticCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("ARIYA AI সম্পর্কে", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "সংস্করণ: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n" +
                            "আর্কিটেকচার: Kotlin + Jetpack Compose + Room + DataStore + Firebase AI Logic (App Check সুরক্ষিত)।\n" +
                            "নিরাপত্তা: ক্লায়েন্ট অ্যাপে কোনো API Key বা গোপন তথ্য হার্ডকোড করা নেই। আপনার তথ্য আপনার ফোনেই সুরক্ষিত থাকে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
