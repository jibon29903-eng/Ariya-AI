package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.PrayerTimeCalculator
import com.example.model.AiModelProfile
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ControlMode
import com.example.model.VoicePersona
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaWakeWordService
import com.example.service.WakeEngineState
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.EmeraldSuccess
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onSetUserName: (String) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetAiResponseLanguage: (AppLanguage) -> Unit = {},
    onSetVoicePersona: (VoicePersona) -> Unit,
    onSetVoiceTuning: (Float, Float) -> Unit,
    onSetWakeWordEnabled: (Boolean) -> Unit = {},
    onSetControlMode: (ControlMode) -> Unit,
    onSetAiModelProfile: (AiModelProfile) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetFloatingBubbleEnabled: (Boolean) -> Unit,
    onEmergencyStopAll: () -> Unit = {},
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    var nameDraft by remember(preferences.userName, lang) {
        mutableStateOf(preferences.displayUserName(lang))
    }
    val city = PrayerTimeCalculator.cityById(preferences.prayerCityId)
    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()
    val isWakeRunning by AriyaWakeWordService.isRunning.collectAsStateWithLifecycle()
    val wakeEngineState by AriyaWakeWordService.engineState.collectAsStateWithLifecycle()

    val micPermForWakeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            AriyaWakeWordService.start(context)
            onSetWakeWordEnabled(true)
        }
    }

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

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
                                text = "${city.localizedName(lang)} • ${preferences.voicePersona.displayName(lang)}",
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
                            label = { Text(ext.settingsNameHint) },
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
                            Text(strings.save)
                        }
                    }
                }
            }

            // UI Language & AI Response Language Settings
            item {
                FuturisticCard(accentBorder = true) {
                    Text(strings.uiLanguageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { langOption ->
                            FilterChip(
                                selected = langOption == lang,
                                onClick = { onSetLanguage(langOption) },
                                label = { Text(langOption.nativeName) },
                                modifier = Modifier.testTag("settings_lang_${langOption.code}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(strings.aiResponseLangTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { langOption ->
                            FilterChip(
                                selected = langOption == preferences.aiResponseLanguage,
                                onClick = { onSetAiResponseLanguage(langOption) },
                                label = { Text(langOption.nativeName) },
                                modifier = Modifier.testTag("settings_ai_lang_${langOption.code}")
                            )
                        }
                    }
                }
            }

            // Hands-Free "Hello ARIYA" Wake Word Engine Card
            item {
                val isWakeTrulyListening = wakeEngineState == WakeEngineState.LISTENING
                FuturisticCard(accentBorder = isWakeTrulyListening) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Filled.Hearing,
                                contentDescription = null,
                                tint = if (isWakeTrulyListening) EmeraldSuccess else MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(strings.wakeWordTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(strings.wakeWordSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = preferences.wakeWordEnabled && wakeEngineState != WakeEngineState.FAILED && wakeEngineState != WakeEngineState.STOPPED,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    AriyaWakeWordService.stop(context)
                                    onSetWakeWordEnabled(false)
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        AriyaWakeWordService.start(context)
                                        onSetWakeWordEnabled(true)
                                    } else {
                                        micPermForWakeLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("settings_wake_word_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.wakeWordLimitationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Voice Persona Settings
            item {
                FuturisticCard {
                    Text(strings.voicePersonaTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoicePersona.entries.take(2).forEach { persona ->
                                FilterChip(
                                    selected = persona == preferences.voicePersona,
                                    onClick = { onSetVoicePersona(persona) },
                                    label = { Text(persona.displayName(lang)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoicePersona.entries.drop(2).forEach { persona ->
                                FilterChip(
                                    selected = persona == preferences.voicePersona,
                                    onClick = { onSetVoicePersona(persona) },
                                    label = { Text(persona.displayName(lang)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.voiceSpeechSpeed}: ${String.format(Locale.US, "%.2fx", preferences.voiceSpeedMultiplier)} • ${strings.voiceSpeechPitch}: ${String.format(Locale.US, "%.2fx", preferences.voicePitchMultiplier)}",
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
                    Text(ext.mobileModeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ControlMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == preferences.controlMode,
                                onClick = { onSetControlMode(mode) },
                                label = {
                                    Text(
                                        if (mode == ControlMode.BASIC) loc("বেসিক মোড", "Basic Mode", "أساسي")
                                        else loc("অ্যাডভান্সড মোড", "Advanced Mode", "متقدم")
                                    )
                                },
                                modifier = Modifier.testTag("settings_control_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preferences.controlMode.label(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // AI Model Profile Selection
            item {
                FuturisticCard {
                    Text(
                        text = loc("AI মডেল প্রোফাইল", "AI Model Profile", "ملف نموذج الذكاء الاصطناعي"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiModelProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = profile == preferences.aiModelProfile,
                                onClick = { onSetAiModelProfile(profile) },
                                label = {
                                    Text(
                                        if (profile == AiModelProfile.BALANCED) loc("ব্যালেন্সড প্রো", "Balanced Pro", "متوازن احترافي")
                                        else loc("ফাস্ট লাইট", "Fast Lite", "سريع وخفيف")
                                    )
                                },
                                modifier = Modifier.testTag("settings_ai_profile_${profile.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${preferences.aiModelProfile.title(lang)} — ${preferences.aiModelProfile.subtitle(lang)}",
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
                            Text(strings.voiceFloatingBubble, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = loc(
                                    "অন্য অ্যাপের ওপর ছোট ভাসমান শর্টকাট আইকন (ওভারলে অনুমতি প্রয়োজন)",
                                    "Movable quick shortcut bubble over other apps (overlay permission required)",
                                    "أيقونة اختصار عائمة فوق التطبيقات الأخرى (تتطلب إذن التراكب)"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                            Text(strings.tileContentStudio, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.MULTI_APP_WORKFLOW) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AccountTree, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.tileAutomation, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.CUSTOM_SHORTCUTS) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.shortcutsTitle, maxLines = 1)
                        }
                    }
                }
            }

            // Theme Settings
            item {
                FuturisticCard {
                    Text(
                        text = loc("থিম নির্বাচন", "Theme Style", "مظهر التطبيق"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == preferences.themeMode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label(lang), style = MaterialTheme.typography.labelSmall) },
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
                            Text(strings.memoryTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(ext.memorySubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text(
                                text = loc("ইন-অ্যাপ সতর্কতা ব্যানার", "In-App Alerts", "تنبيهات داخل التطبيق"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = loc(
                                    "অ্যাপের ভেতর গুরুত্বপূর্ণ সতর্কতা দেখান",
                                    "Show helpful status & safety banners",
                                    "إظهار تنبيهات الأمان والحالة المهمة"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                            Text(strings.navMemory)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.SECURITY) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.securityTitle)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.ROUTINES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_open_routines")
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.routinesTitle, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AriyaRoutes.PRIVACY_LOG) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_open_privacy_log")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.privacyLogTitle, maxLines = 1)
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
                        Text(strings.permissionsTitle)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(AriyaRoutes.PLUGINS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Extension, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.pluginsTitle)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onEmergencyStopAll,
                        colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.CrimsonError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_emergency_stop_button")
                    ) {
                        Icon(Icons.Filled.Emergency, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.emergencyStopLabel)
                    }
                }
            }

            // About ARIYA AI
            item {
                FuturisticCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(ext.settingsAboutTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "V${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n${ext.settingsAboutBody}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
