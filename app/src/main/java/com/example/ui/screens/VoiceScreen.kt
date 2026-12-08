package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.PendingActionConfirmation
import com.example.domain.SuggestedActionType
import com.example.domain.model.AssistantStatus
import com.example.domain.model.ErrorActionTarget
import com.example.domain.model.ErrorCatalog
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import com.example.model.VoicePersona
import com.example.service.AriyaWakeWordService
import com.example.service.WakeEngineState
import com.example.service.WakeWordStatus
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.VoiceUiState
import com.example.ui.viewmodel.VoiceViewModel
import java.util.Locale

@Composable
fun VoiceScreen(
    preferences: UserPreferences,
    viewModel: VoiceViewModel,
    onLanguageChange: (AppLanguage) -> Unit,
    onNavigate: (String) -> Unit,
    autoListenOnEntry: Boolean = false,
    onConsumeAutoListen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)
    val extended = AriyaTheme.colors

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeakReplies.collectAsStateWithLifecycle()
    val commandMode by viewModel.voiceCommandModeEnabled.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val pendingRoute by viewModel.pendingRoute.collectAsStateWithLifecycle()
    val history by viewModel.voiceHistory.collectAsStateWithLifecycle()
    val isListening by viewModel.speechManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.speechManager.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.speechManager.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.speechManager.partialTranscript.collectAsStateWithLifecycle()
    val speechError by viewModel.speechManager.speechError.collectAsStateWithLifecycle()
    val speechErrorType by viewModel.speechManager.lastErrorType.collectAsStateWithLifecycle()
    val isSpeechReconnecting by viewModel.speechManager.isReconnecting.collectAsStateWithLifecycle()
    val activeErrorType by viewModel.activeErrorType.collectAsStateWithLifecycle()
    val porcupineConfig by viewModel.porcupineConfig.collectAsStateWithLifecycle()

    val isWakeRunning by AriyaWakeWordService.isRunning.collectAsStateWithLifecycle()
    val wakeEngineState by AriyaWakeWordService.engineState.collectAsStateWithLifecycle()
    val isWakeReconnecting by AriyaWakeWordService.isReconnecting.collectAsStateWithLifecycle()
    val wakeErrorAfterRetries by AriyaWakeWordService.wakeErrorAfterRetries.collectAsStateWithLifecycle()
    val wakeCount by AriyaWakeWordService.wakeCount.collectAsStateWithLifecycle()
    val isLowBatteryPaused by AriyaWakeWordService.lowBatteryPaused.collectAsStateWithLifecycle()
    val batteryPercent by AriyaWakeWordService.batteryPercent.collectAsStateWithLifecycle()
    val wakeStatus by AriyaWakeWordService.status.collectAsStateWithLifecycle()
    val isWakeFailed = wakeStatus == WakeWordStatus.FAILED

    var showMicRationale by remember { mutableStateOf(false) }
    var showBatteryOptDialog by remember { mutableStateOf(false) }
    var textFallback by remember { mutableStateOf("") }
    var porcupineKeyDraft by remember { mutableStateOf("") }

    fun maybePromptBatteryOptimizationOnce() {
        if (preferences.batteryOptPromptShown) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val alreadyIgnoring = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        if (alreadyIgnoring) {
            viewModel.markBatteryOptPromptShown()
            return
        }
        showBatteryOptDialog = true
    }

    DisposableEffect(Unit) {
        viewModel.setVoiceScreenActive(true)
        onDispose {
            viewModel.setVoiceScreenActive(false)
        }
    }

    LaunchedEffect(pendingRoute) {
        val route = pendingRoute
        if (route != null) {
            viewModel.consumePendingRoute()
            onNavigate(route)
        }
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri != null) {
            viewModel.updateCallConfirmationFromPickedContact(uri)
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.confirmPendingAction(useDirectCall = granted)
    }

    val wakeMicPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            viewModel.setWakeWordEnabled(true)
            maybePromptBatteryOptimizationOnce()
        } else {
            showMicRationale = true
        }
    }

    val ppnPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.setPorcupinePpnPath(uri.toString())
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.recordMicPrivacyUsage("Manual voice mic input")
            viewModel.speechManager.startListening(preferences.aiResponseLanguage) { spokenText ->
                viewModel.submitVoiceQuery(spokenText)
            }
        } else {
            showMicRationale = true
        }
    }

    fun handleMicTap() {
        if (isListening) {
            viewModel.speechManager.stopListening()
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.recordMicPrivacyUsage("Manual voice mic input")
            viewModel.speechManager.startListening(preferences.aiResponseLanguage) { spokenText ->
                viewModel.submitVoiceQuery(spokenText)
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun handleErrorActionTarget(target: ErrorActionTarget) {
        when (target) {
            ErrorActionTarget.OPEN_PERMISSION_DASHBOARD -> onNavigate(AriyaRoutes.PERMISSIONS_DASHBOARD)
            ErrorActionTarget.OPEN_ACCESSIBILITY_SETTINGS -> viewModel.actionEngine.openSystemSettings("accessibility", lang)
            ErrorActionTarget.OPEN_NETWORK_SETTINGS -> viewModel.actionEngine.openSystemSettings("wifi", lang)
            ErrorActionTarget.OPEN_LANGUAGE_INPUT_SETTINGS -> runCatching {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { viewModel.actionEngine.openSystemSettings("settings", lang) }
            ErrorActionTarget.OPEN_BATTERY_SETTINGS -> runCatching {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { viewModel.actionEngine.openSystemSettings("battery", lang) }
            ErrorActionTarget.OPEN_OVERLAY_SETTINGS -> runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            ErrorActionTarget.OPEN_APP_SETTINGS -> runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            ErrorActionTarget.START_SCREEN_SHARE -> onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE)
            ErrorActionTarget.RETRY_ACTION -> {
                viewModel.clearActiveErrorType()
                if (wakeErrorAfterRetries != null) {
                    AriyaWakeWordService.retryNow(context)
                } else {
                    handleMicTap()
                }
            }
        }
    }

    fun handleWakeWordToggle(enable: Boolean) {
        if (!enable) {
            viewModel.setWakeWordEnabled(false)
            return
        }
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.setWakeWordEnabled(true)
            maybePromptBatteryOptimizationOnce()
        } else {
            wakeMicPermissionLauncher.launch(perms)
        }
    }

    LaunchedEffect(autoListenOnEntry) {
        if (autoListenOnEntry) {
            onConsumeAutoListen()
            handleMicTap()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.restartListeningSignal.collect { listenLang ->
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm && !viewModel.speechManager.isListening.value && !viewModel.speechManager.isSpeaking.value) {
                viewModel.speechManager.startListening(listenLang) { spokenText ->
                    viewModel.submitVoiceQuery(spokenText)
                }
            }
        }
    }

    AriyaScreenBackground(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AriyaTopBar(
                title = "${strings.tileVoiceAi} V6.0 • ${preferences.voicePersona.displayName(lang)}",
                subtitle = "${preferences.voicePersona.subtitle(lang)} • ${preferences.controlMode.label(lang)}",
                actions = {
                    IconButton(
                        onClick = { viewModel.emergencyStopAll() },
                        modifier = Modifier.testTag("voice_emergency_stop_button")
                    ) {
                        Icon(Icons.Filled.Emergency, contentDescription = strings.emergencyStopLabel, tint = CrimsonError)
                    }
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearVoiceConversation() },
                            modifier = Modifier.testTag("voice_clear_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = strings.clearChat)
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Persona selector
                item {
                    Text(
                        text = strings.voicePersonaTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(VoicePersona.entries) { persona ->
                            val selected = persona == preferences.voicePersona
                            FuturisticCard(
                                accentBorder = selected,
                                cornerRadius = 22.dp,
                                contentPadding = 16.dp,
                                onClick = { viewModel.selectPersona(persona) },
                                modifier = Modifier.testTag("voice_persona_${persona.id}")
                            ) {
                                Text(
                                    text = "${persona.displayName(lang)} (${persona.englishName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) extended.goldLight else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = persona.subtitle(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Glowing Orb + Waveform + Independent Manual Mic & Interrupt
                item {
                    val isThinkingOrStreaming = uiState is VoiceUiState.Thinking || uiState is VoiceUiState.Streaming
                    val orbActive = isListening || isSpeaking || isThinkingOrStreaming
                    FuturisticCard(
                        accentBorder = true,
                        cornerRadius = 28.dp,
                        contentPadding = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val statusSnapshot = viewModel.currentAssistantStatus()
                            val orbStatus = when (statusSnapshot) {
                                AssistantStatus.Recording -> strings.listeningNow
                                AssistantStatus.Processing -> strings.thinkingNow
                                AssistantStatus.Speaking -> "${preferences.voicePersona.displayName(lang)} — ${strings.speakingNow}"
                                AssistantStatus.WakeListening -> "${strings.wakeWordActiveBadge} ($wakeCount)"
                                AssistantStatus.WakeEngineStarting -> strings.wakeWordStartingBadge
                                AssistantStatus.WakeEngineNotInstalled -> ErrorCatalog.resolve(ErrorType.WAKE_ENGINE_MISSING, lang).message
                                is AssistantStatus.Error -> ErrorCatalog.resolve(statusSnapshot.type, lang).actionLabel
                                AssistantStatus.Idle -> "${preferences.aiResponseLanguage.nativeName} • ${strings.chatBrainReady}"
                            }
                            AriyaOrbAvatar(
                                size = 164.dp,
                                isActive = orbActive || statusSnapshot is AssistantStatus.WakeListening,
                                statusLabel = orbStatus
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            VoiceWaveformVisualizer(
                                isListening = isListening,
                                isSpeaking = isSpeaking,
                                rmsLevel = rmsLevel
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            if (partialTranscript.isNotBlank()) {
                                Text(
                                    text = "\"$partialTranscript\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = extended.goldLight
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = ::handleMicTap,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .height(56.dp)
                                        .shadow(
                                            10.dp,
                                            CircleShape,
                                            ambientColor = if (isListening) MaterialTheme.colorScheme.error else extended.gold
                                        )
                                        .testTag("voice_mic_button")
                                ) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = strings.speakNow
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (isListening) strings.stopSpeaking else strings.speakNow)
                                }

                                if (isSpeaking || isThinkingOrStreaming) {
                                    Button(
                                        onClick = { viewModel.interruptResponse() },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .height(56.dp)
                                            .testTag("voice_stop_tts_button")
                                    ) {
                                        Icon(Icons.Filled.Stop, contentDescription = strings.stopSpeaking)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.stopSpeaking)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (lang) {
                                            AppLanguage.BENGALI -> "ভয়েস কমান্ড রাউটার (মোবাইল কন্ট্রোল)"
                                            AppLanguage.ENGLISH -> "Voice Command Router (Mobile Control)"
                                            AppLanguage.ARABIC -> "موجه الأوامر الصوتية (التحكم بالجوال)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = when (lang) {
                                            AppLanguage.BENGALI -> "যেমন: 'হোয়াটসঅ্যাপ খোলো', 'আব্বুকে কল দাও'"
                                            AppLanguage.ENGLISH -> "e.g. 'Open WhatsApp', 'Call Mom', 'Scroll down'"
                                            AppLanguage.ARABIC -> "مثال: 'افتح واتساب'، 'افتح إعدادات واي فاي'"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = commandMode,
                                    onCheckedChange = { viewModel.setVoiceCommandMode(it) },
                                    modifier = Modifier.testTag("voice_command_mode_switch")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (lang) {
                                            AppLanguage.BENGALI -> "উত্তর মুখে শোনান (বাক্য-ভিত্তিক TTS)"
                                            AppLanguage.ENGLISH -> "Speak Replies Aloud (Streaming TTS)"
                                            AppLanguage.ARABIC -> "نطق الردود صوتيًا (بث مباشر)"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = when (lang) {
                                            AppLanguage.BENGALI -> "প্রথম বাক্য তৈরি হলেই কথা বলা শুরু করে"
                                            AppLanguage.ENGLISH -> "Starts speaking as soon as the first sentence arrives"
                                            AppLanguage.ARABIC -> "يبدأ التحدث فور اكتمال الجملة الأولى"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoSpeak,
                                    onCheckedChange = { viewModel.setAutoSpeak(it) },
                                    modifier = Modifier.testTag("voice_auto_speak_switch")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.voiceContinuousMode, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = when (lang) {
                                            AppLanguage.BENGALI -> "উত্তর বলা শেষে স্বয়ংক্রিয়ভাবে আবার শুনবে (শুধু এই স্ক্রিনে)"
                                            AppLanguage.ENGLISH -> "Automatically listens again after finishing each reply"
                                            AppLanguage.ARABIC -> "يستمع تلقائيًا من جديد بعد إنهاء كل إجابة"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = preferences.continuousVoiceMode,
                                    onCheckedChange = { viewModel.setContinuousVoiceMode(it) },
                                    modifier = Modifier.testTag("voice_continuous_mode_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${strings.voiceSpeechSpeed}: ${String.format(Locale.US, "%.2fx", preferences.voiceSpeedMultiplier)} • ${strings.voiceSpeechPitch}: ${String.format(Locale.US, "%.2fx", preferences.voicePitchMultiplier)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = extended.goldLight
                            )
                            Slider(
                                value = preferences.voiceSpeedMultiplier,
                                onValueChange = { viewModel.updateVoiceTuning(it, preferences.voicePitchMultiplier) },
                                valueRange = 0.7f..1.4f,
                                colors = SliderDefaults.colors(
                                    thumbColor = extended.goldLight,
                                    activeTrackColor = extended.gold
                                ),
                                modifier = Modifier.testTag("voice_speed_slider")
                            )
                            Slider(
                                value = preferences.voicePitchMultiplier,
                                onValueChange = { viewModel.updateVoiceTuning(preferences.voiceSpeedMultiplier, it) },
                                valueRange = 0.75f..1.35f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.secondary,
                                    activeTrackColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("voice_pitch_slider")
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.aiResponseLangTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.align(Alignment.Start)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                AppLanguage.entries.forEach { targetLang ->
                                    val selected = targetLang == preferences.aiResponseLanguage
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.setAiResponseLanguage(targetLang) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extended.gold.copy(alpha = 0.22f),
                                            selectedLabelColor = extended.goldLight
                                        ),
                                        label = { Text(targetLang.nativeName) },
                                        modifier = Modifier.testTag("voice_ai_lang_${targetLang.code}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.voiceSampleCommandsTitle,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.align(Alignment.Start)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickCommands = when (lang) {
                                    AppLanguage.BENGALI -> listOf(
                                        "হোয়াটসঅ্যাপ খোলো",
                                        "Game Mode চালু করো",
                                        "ওয়াইফাই সেটিংস খোলো",
                                        "ফেসবুক পোস্ট বানাও",
                                        "স্ক্রিনে কী আছে বলো"
                                    )
                                    AppLanguage.ENGLISH -> listOf(
                                        "Open WhatsApp",
                                        "Start Game Mode",
                                        "Open WiFi settings",
                                        "Create a Facebook post",
                                        "Analyze screen"
                                    )
                                    AppLanguage.ARABIC -> listOf(
                                        "افتح واتساب",
                                        "شغل وضع الألعاب",
                                        "افتح إعدادات واي فاي",
                                        "اصنع منشور فيسبوك",
                                        "اشرح الشاشة"
                                    )
                                }
                                items(quickCommands) { cmd ->
                                    AssistChip(
                                        onClick = { viewModel.submitVoiceQuery(cmd) },
                                        shape = RoundedCornerShape(16.dp),
                                        border = AssistChipDefaults.assistChipBorder(
                                            enabled = true,
                                            borderColor = extended.gold.copy(alpha = 0.35f)
                                        ),
                                        label = { Text(cmd) }
                                    )
                                }
                            }
                        }
                    }
                }

                // V5.0 Hello ARIYA Wake Word Engine Card (honest state: never fake LISTENING)
                item {
                    val isWakeTrulyListening = wakeEngineState == WakeEngineState.LISTENING
                    val isWakeFailed = wakeEngineState == WakeEngineState.FAILED || wakeErrorAfterRetries != null
                    val isWakeActiveSwitch = preferences.wakeWordEnabled && wakeEngineState != WakeEngineState.STOPPED && !isWakeFailed
                    FuturisticCard(
                        accentBorder = isWakeTrulyListening,
                        cornerRadius = 24.dp,
                        contentPadding = 18.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Hearing,
                                    contentDescription = null,
                                    tint = if (isWakeTrulyListening) MaterialTheme.colorScheme.secondary else extended.goldLight
                                )
                                Column {
                                    Text(strings.wakeWordTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(strings.wakeWordSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = isWakeActiveSwitch,
                                onCheckedChange = ::handleWakeWordToggle,
                                modifier = Modifier.testTag("voice_wake_word_switch")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val badgeText = when {
                                isWakeFailed -> strings.wakeWordFailedBadge
                                wakeEngineState == WakeEngineState.RECONNECTING || isWakeReconnecting -> strings.wakeWordReconnecting
                                wakeEngineState == WakeEngineState.LISTENING -> "${strings.wakeWordActiveBadge} ($wakeCount)"
                                wakeEngineState == WakeEngineState.STARTING || isWakeRunning -> strings.wakeWordStartingBadge
                                else -> strings.wakeWordStandbyBadge
                            }
                            StatusBadge(
                                text = badgeText,
                                active = isWakeTrulyListening
                            )
                            if (isWakeFailed) {
                                OutlinedButton(
                                    onClick = { AriyaWakeWordService.retry(context) },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = AriyaTheme.colors.gold
                                    ),
                                    border = BorderStroke(1.dp, AriyaTheme.colors.gold),
                                    modifier = Modifier.testTag("voice_wake_word_retry_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = strings.retry, tint = AriyaTheme.colors.gold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.retry, color = AriyaTheme.colors.gold)
                                }
                            } else if (isWakeRunning || wakeEngineState != WakeEngineState.STOPPED) {
                                OutlinedButton(
                                    onClick = { handleWakeWordToggle(false) },
                                    modifier = Modifier.testTag("voice_wake_word_stop_button")
                                ) {
                                    Text(strings.wakeWordStopBtn)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.wakeWordLimitationNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isLowBatteryPaused) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${ext.lowBatteryPausedWarning} ($batteryPercent%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonError,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("voice_low_battery_warning")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ext.lowBatteryPauseLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(ext.lowBatteryPauseDesc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = preferences.lowBatteryAutoPauseWakeWord,
                                onCheckedChange = { viewModel.setLowBatteryAutoPause(it) },
                                modifier = Modifier.testTag("voice_low_battery_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = extended.goldLight, modifier = Modifier.size(18.dp))
                            Text(ext.porcupineSlotTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (porcupineConfig.isReadyForPicovoice) ext.porcupineStatusReady else ext.porcupineStatusFallback,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (porcupineConfig.isReadyForPicovoice) EmeraldSuccess else MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = ext.porcupineSlotDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = porcupineKeyDraft,
                                onValueChange = { porcupineKeyDraft = it },
                                label = { Text(ext.porcupineKeyLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_porcupine_key_input")
                            )
                            Button(
                                onClick = {
                                    if (porcupineKeyDraft.isNotBlank()) {
                                        viewModel.savePorcupineAccessKey(porcupineKeyDraft)
                                        porcupineKeyDraft = ""
                                    }
                                },
                                enabled = porcupineKeyDraft.isNotBlank(),
                                modifier = Modifier.testTag("voice_porcupine_save_btn")
                            ) {
                                Text(ext.porcupineSaveKeyBtn)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { ppnPickerLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_porcupine_pick_ppn")
                            ) {
                                Text(ext.porcupinePickPpnBtn)
                            }
                            if (porcupineConfig.hasAccessKey || porcupineConfig.ppnFilePath.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { viewModel.clearPorcupineConfig() },
                                    modifier = Modifier.testTag("voice_porcupine_clear")
                                ) {
                                    Text(strings.clearChat)
                                }
                            }
                        }
                    }
                }

                val isReconnectingNow = (isSpeechReconnecting && speechError == null) ||
                    (wakeEngineState == WakeEngineState.RECONNECTING && wakeErrorAfterRetries == null)
                if (isReconnectingNow) {
                    item {
                        FuturisticCard(cornerRadius = 24.dp) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.testTag("voice_reconnecting_banner")
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = strings.wakeWordReconnecting,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val resolvedErrorType = activeErrorType
                    ?: speechErrorType
                    ?: if (wakeErrorAfterRetries != null) ErrorType.WAKE_ENGINE_DISCONNECTED else null
                val resolvedErrorPres = resolvedErrorType?.let { ErrorCatalog.resolve(it, lang) }
                val activeErrorMessage = resolvedErrorPres?.message ?: when {
                    !speechError.isNullOrBlank() -> speechError.orEmpty()
                    wakeErrorAfterRetries != null -> "${strings.wakeWordReconnectFailed} (code $wakeErrorAfterRetries)"
                    else -> null
                }
                if (!activeErrorMessage.isNullOrBlank()) {
                    item {
                        FuturisticCard(cornerRadius = 24.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = activeErrorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("voice_error_text")
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (resolvedErrorPres != null) {
                                            handleErrorActionTarget(resolvedErrorPres.actionTarget)
                                        } else {
                                            if (wakeErrorAfterRetries != null) {
                                                AriyaWakeWordService.retryNow(context)
                                            }
                                            if (!speechError.isNullOrBlank()) {
                                                viewModel.speechManager.retryListening(preferences.aiResponseLanguage)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("voice_retry_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Refresh,
                                        contentDescription = resolvedErrorPres?.actionLabel ?: strings.retry,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(resolvedErrorPres?.actionLabel ?: strings.retry)
                                }
                            }
                        }
                    }
                }

                when (val state = uiState) {
                    is VoiceUiState.Streaming -> {
                        item {
                            FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                                Text(
                                    text = "${preferences.voicePersona.displayName(lang)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.goldLight
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(state.reply, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    is VoiceUiState.Ready -> {
                        item {
                            FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${preferences.voicePersona.displayName(lang)}:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = extended.goldLight
                                    )
                                    IconButton(onClick = { viewModel.speakText(state.reply) }) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = strings.speakNow,
                                            tint = extended.goldLight
                                        )
                                    }
                                }
                                Text(state.reply, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    is VoiceUiState.BlockedNotice -> {
                        item {
                            FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                                Text(
                                    text = state.titleBn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = extended.goldLight
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(state.messageBn, style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    when (state.suggestedAction) {
                                        SuggestedActionType.SWITCH_TO_ADVANCED_MODE -> {
                                            Button(onClick = { viewModel.switchToAdvancedMode() }) {
                                                Text(
                                                    when (lang) {
                                                        AppLanguage.BENGALI -> "Advanced Mode চালু করুন"
                                                        AppLanguage.ENGLISH -> "Enable Advanced Mode"
                                                        AppLanguage.ARABIC -> "تفعيل الوضع المتقدم"
                                                    }
                                                )
                                            }
                                        }
                                        SuggestedActionType.OPEN_SCREEN_INTELLIGENCE -> {
                                            Button(onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) }) {
                                                Text(strings.tileScreenControl)
                                            }
                                        }
                                        SuggestedActionType.OPEN_ACCESSIBILITY_SETTINGS -> {
                                            Button(onClick = { viewModel.actionEngine.openSystemSettings("accessibility", lang) }) {
                                                Text(
                                                    when (lang) {
                                                        AppLanguage.BENGALI -> "অ্যাক্সেসিবিলিটি সেটিংস"
                                                        AppLanguage.ENGLISH -> "Accessibility Settings"
                                                        AppLanguage.ARABIC -> "إعدادات إمكانية الوصول"
                                                    }
                                                )
                                            }
                                        }
                                        else -> {
                                            Button(onClick = { onNavigate(AriyaRoutes.PERMISSIONS_DASHBOARD) }) {
                                                Text(strings.voiceGoToPermissions)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is VoiceUiState.Error -> {
                        item {
                            FuturisticCard(cornerRadius = 24.dp) {
                                Text(state.message, color = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { viewModel.submitVoiceQuery(state.lastPrompt) }) {
                                    Text(strings.retry)
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Text interaction fallback pill bar
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(26.dp),
                color = extended.glassBottom.copy(alpha = 0.92f),
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, extended.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = textFallback,
                        onValueChange = { textFallback = it },
                        placeholder = { Text(strings.tapToSpeak) },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = extended.goldLight.copy(alpha = 0.85f),
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_text_input")
                    )
                    IconButton(
                        onClick = {
                            if (textFallback.isNotBlank()) {
                                val q = textFallback
                                textFallback = ""
                                viewModel.submitVoiceQuery(q)
                            }
                        },
                        modifier = Modifier
                            .size(50.dp)
                            .shadow(8.dp, RoundedCornerShape(18.dp), ambientColor = extended.gold)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        extended.gold
                                    )
                                )
                            )
                            .testTag("voice_text_send")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = Color.White)
                    }
                }
            }
        }
    }

    when (val confirm = pendingConfirmation) {
        is PendingActionConfirmation.CallConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                icon = { Icon(Icons.Filled.Call, contentDescription = null) },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(confirm.summaryBn)
                        if (confirm.candidate != null) {
                            Text(
                                text = "${confirm.candidate.name}\n${confirm.candidate.phoneNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Icon(Icons.Filled.Contacts, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when (lang) {
                                    AppLanguage.BENGALI -> "কন্টাক্ট থেকে বাছুন"
                                    AppLanguage.ENGLISH -> "Pick Contact"
                                    AppLanguage.ARABIC -> "اختر جهة اتصال"
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !confirm.candidate?.phoneNumber.isNullOrBlank(),
                        onClick = {
                            if (viewModel.actionEngine.hasCallPhonePermission()) {
                                viewModel.confirmPendingAction(useDirectCall = true)
                            } else {
                                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                            }
                        }
                    ) {
                        Text(
                            when (lang) {
                                AppLanguage.BENGALI -> "কল করুন"
                                AppLanguage.ENGLISH -> "Call Now"
                                AppLanguage.ARABIC -> "اتصل الآن"
                            }
                        )
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { viewModel.confirmPendingAction(useDirectCall = false) }) {
                            Text(
                                when (lang) {
                                    AppLanguage.BENGALI -> "ডায়ালার খুলুন"
                                    AppLanguage.ENGLISH -> "Open Dialer"
                                    AppLanguage.ARABIC -> "فتح لوحة الاتصال"
                                }
                            )
                        }
                        TextButton(onClick = { viewModel.dismissPendingConfirmation() }) {
                            Text(strings.cancel)
                        }
                    }
                }
            )
        }
        is PendingActionConfirmation.WhatsAppConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${confirm.candidate?.name ?: confirm.targetQuery}")
                        if (!confirm.candidate?.phoneNumber.isNullOrBlank()) {
                            Text(confirm.candidate?.phoneNumber.orEmpty(), color = MaterialTheme.colorScheme.secondary)
                        }
                        Text("\"${confirm.messageBody}\"")
                        OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Text(
                                when (lang) {
                                    AppLanguage.BENGALI -> "কন্টাক্ট বাছুন"
                                    AppLanguage.ENGLISH -> "Pick Contact"
                                    AppLanguage.ARABIC -> "اختر جهة اتصال"
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) {
                        Text(strings.confirm)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text(strings.cancel) }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityClickConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(confirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text(strings.cancel) }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(confirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text(strings.cancel) }
                }
            )
        }
        null -> Unit
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            title = { Text(strings.voiceBlockedFeatureTitle) },
            text = { Text(strings.voiceMicPermissionNeeded) },
            confirmButton = {
                TextButton(onClick = { showMicRationale = false }) { Text(strings.confirm) }
            }
        )
    }

    if (showBatteryOptDialog) {
        AlertDialog(
            onDismissRequest = {
                viewModel.markBatteryOptPromptShown()
                showBatteryOptDialog = false
            },
            icon = {
                Icon(
                    Icons.Filled.BatteryChargingFull,
                    contentDescription = null,
                    tint = extended.goldLight
                )
            },
            title = { Text(strings.batteryOptDialogTitle) },
            text = { Text(strings.batteryOptDialogBody) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markBatteryOptPromptShown()
                        showBatteryOptDialog = false
                        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        val opened = runCatching {
                            context.startActivity(directIntent)
                            true
                        }.getOrDefault(false)
                        if (!opened) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        }
                    },
                    modifier = Modifier.testTag("battery_opt_allow_button")
                ) {
                    Text(strings.batteryOptAllowBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.markBatteryOptPromptShown()
                        showBatteryOptDialog = false
                    },
                    modifier = Modifier.testTag("battery_opt_skip_button")
                ) {
                    Text(strings.batteryOptSkipBtn)
                }
            }
        )
    }
}
