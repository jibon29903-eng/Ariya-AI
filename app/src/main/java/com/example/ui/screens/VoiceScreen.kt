package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import com.example.domain.LocalizedStrings
import com.example.domain.PendingActionConfirmation
import com.example.domain.SuggestedActionType
import com.example.model.AppLanguage
import com.example.model.VoicePersona
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.AriyaTheme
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
    val strings = LocalizedStrings.forLanguage(preferences.language)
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

    var showMicRationale by remember { mutableStateOf(false) }
    var textFallback by remember { mutableStateOf("") }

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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.speechManager.startListening(preferences.language) { spokenText ->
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
            viewModel.speechManager.startListening(preferences.language) { spokenText ->
                viewModel.submitVoiceQuery(spokenText)
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(autoListenOnEntry) {
        if (autoListenOnEntry) {
            onConsumeAutoListen()
            handleMicTap()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.restartListeningSignal.collect { lang ->
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm && !viewModel.speechManager.isListening.value && !viewModel.speechManager.isSpeaking.value) {
                viewModel.speechManager.startListening(lang) { spokenText ->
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
                title = "Voice AI V3.1 • ${preferences.voicePersona.bengaliName}",
                subtitle = "${preferences.voicePersona.subtitleBn} • ${preferences.controlMode.labelBn}",
                actions = {
                    if (history.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearVoiceConversation() },
                            modifier = Modifier.testTag("voice_clear_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear Voice History")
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
                                    text = "${persona.bengaliName} (${persona.englishName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) extended.goldLight else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = persona.subtitleBn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Bigger Glowing Orb + Pulsing Ring + Waveform + Mic & Interrupt controls
                item {
                    val isThinkingOrStreaming = uiState is VoiceUiState.Thinking || uiState is VoiceUiState.Streaming
                    val orbActive = isListening || isSpeaking || isThinkingOrStreaming
                    FuturisticCard(
                        accentBorder = orbActive || true,
                        cornerRadius = 28.dp,
                        contentPadding = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val orbStatus = when {
                                isListening -> "শুনছি..."
                                uiState is VoiceUiState.Thinking -> "কমান্ড ও উত্তর তৈরি হচ্ছে..."
                                uiState is VoiceUiState.Streaming -> "লাইভ উত্তর..."
                                isSpeaking -> "${preferences.voicePersona.bengaliName} কথা বলছে..."
                                else -> "প্রস্তুত (${preferences.language.nativeName})"
                            }
                            AriyaOrbAvatar(
                                size = 164.dp,
                                isActive = orbActive,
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
                                        Text("থামান")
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
                                    Text("ভয়েস কমান্ড রাউটার (মোবাইল কন্ট্রোল)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text("যেমন: 'হোয়াটসঅ্যাপ খোলো', 'আব্বুকে কল দাও'", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    Text("উত্তর মুখে শোনান (বাক্য-ভিত্তিক TTS)", style = MaterialTheme.typography.bodySmall)
                                    Text("প্রথম বাক্য তৈরি হলেই কথা বলা শুরু করে", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    Text("ধারাবাহিক কথোপকথন (Continuous Mode)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text("উত্তর বলা শেষে স্বয়ংক্রিয়ভাবে আবার শুনবে (শুধু এই স্ক্রিনে)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = preferences.continuousVoiceMode,
                                    onCheckedChange = { viewModel.setContinuousVoiceMode(it) },
                                    modifier = Modifier.testTag("voice_continuous_mode_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "কণ্ঠের গতি: ${String.format(Locale.US, "%.2fx", preferences.voiceSpeedMultiplier)} • পিচ: ${String.format(Locale.US, "%.2fx", preferences.voicePitchMultiplier)}",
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

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    val selected = lang == preferences.language
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onLanguageChange(lang) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extended.gold.copy(alpha = 0.22f),
                                            selectedLabelColor = extended.goldLight
                                        ),
                                        label = { Text(lang.nativeName) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickCommands = listOf(
                                    "হোয়াটসঅ্যাপ খোলো",
                                    "ওয়াইফাই সেটিংস খোলো",
                                    "আব্বুকে কল দাও",
                                    "স্ক্রিনে কী আছে বলো"
                                )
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

                if (!speechError.isNullOrBlank()) {
                    item {
                        FuturisticCard(cornerRadius = 24.dp) {
                            Text(
                                text = speechError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                when (val state = uiState) {
                    is VoiceUiState.Streaming -> {
                        item {
                            FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                                Text(
                                    text = "${preferences.voicePersona.bengaliName} (লাইভ)...",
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
                                        text = "${preferences.voicePersona.bengaliName} বলছে:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = extended.goldLight
                                    )
                                    IconButton(onClick = { viewModel.speakText(state.reply) }) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Replay voice",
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
                                                Text("Advanced Mode চালু করুন")
                                            }
                                        }
                                        SuggestedActionType.OPEN_SCREEN_INTELLIGENCE -> {
                                            Button(onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) }) {
                                                Text("স্ক্রিন ইন্টেলিজেন্স খুলুন")
                                            }
                                        }
                                        SuggestedActionType.OPEN_ACCESSIBILITY_SETTINGS -> {
                                            Button(onClick = { viewModel.actionEngine.openSystemSettings("accessibility") }) {
                                                Text("অ্যাক্সেসিবিলিটি সেটিংস")
                                            }
                                        }
                                        else -> {
                                            Button(onClick = { onNavigate(AriyaRoutes.PERMISSIONS_DASHBOARD) }) {
                                                Text("পারমিশন ড্যাশবোর্ড")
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

    // Sensitive Action Confirmation Dialog (Calls / WhatsApp / Accessibility)
    when (val confirm = pendingConfirmation) {
        is PendingActionConfirmation.CallConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                icon = { Icon(Icons.Filled.Call, contentDescription = null) },
                title = { Text("কল নিশ্চিত করুন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(confirm.summaryBn)
                        if (confirm.candidate != null) {
                            Text(
                                text = "নাম: ${confirm.candidate.name}\nনম্বর: ${confirm.candidate.phoneNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Icon(Icons.Filled.Contacts, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("কন্টাক্ট থেকে বাছুন")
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
                        Text("কল করুন")
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { viewModel.confirmPendingAction(useDirectCall = false) }) {
                            Text("ডায়ালার খুলুন")
                        }
                        TextButton(onClick = { viewModel.dismissPendingConfirmation() }) {
                            Text("বাতিল")
                        }
                    }
                }
            )
        }
        is PendingActionConfirmation.WhatsAppConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text("হোয়াটসঅ্যাপ মেসেজ নিশ্চিত করুন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("প্রাপক: ${confirm.candidate?.name ?: confirm.targetQuery.ifBlank { "হোয়াটসঅ্যাপে বাছবেন" }}")
                        if (!confirm.candidate?.phoneNumber.isNullOrBlank()) {
                            Text("নম্বর: ${confirm.candidate?.phoneNumber}", color = MaterialTheme.colorScheme.secondary)
                        }
                        Text("বার্তা: \"${confirm.messageBody}\"")
                        OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Text("কন্টাক্ট বাছুন")
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) {
                        Text("হোয়াটসঅ্যাপে প্রস্তুত করুন")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text("বাতিল") }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityClickConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text("স্ক্রিন অ্যাকশন নিশ্চিত করুন") },
                text = { Text(confirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text("ক্লিক করুন") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text("বাতিল") }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text("টেক্সট এন্ট্রি নিশ্চিত করুন") },
                text = { Text(confirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text("বসিয়ে দিন") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text("বাতিল") }
                }
            )
        }
        null -> Unit
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            title = { Text("মাইক্রোফোন অনুমতি প্রয়োজন") },
            text = {
                Text("ভয়েস অ্যাসিস্ট্যান্টের মাধ্যমে কথা বলার জন্য মাইক্রোফোন ব্যবহারের অনুমতি দিন। আপনি চাইলে নিচের টেক্সট বক্সে লিখেও ভয়েস উত্তর শুনতে পারেন।")
            },
            confirmButton = {
                TextButton(onClick = { showMicRationale = false }) { Text("ঠিক আছে") }
            }
        )
    }
}
