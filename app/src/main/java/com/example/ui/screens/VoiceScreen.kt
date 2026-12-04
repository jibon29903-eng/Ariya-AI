package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.VoicePersona
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.viewmodel.VoiceUiState
import com.example.ui.viewmodel.VoiceViewModel

@Composable
fun VoiceScreen(
    preferences: UserPreferences,
    viewModel: VoiceViewModel,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalizedStrings.forLanguage(preferences.language)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeakReplies.collectAsStateWithLifecycle()
    val history by viewModel.voiceHistory.collectAsStateWithLifecycle()
    val isListening by viewModel.speechManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.speechManager.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.speechManager.partialTranscript.collectAsStateWithLifecycle()
    val speechError by viewModel.speechManager.speechError.collectAsStateWithLifecycle()

    var showMicRationale by remember { mutableStateOf(false) }
    var textFallback by remember { mutableStateOf("") }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = "Voice AI • ${preferences.voicePersona.bengaliName}",
            subtitle = preferences.voicePersona.subtitleBn,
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Persona selector
            item {
                Text(
                    text = strings.voicePersonaTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VoicePersona.entries) { persona ->
                        val selected = persona == preferences.voicePersona
                        FuturisticCard(
                            accentBorder = selected,
                            onClick = { viewModel.selectPersona(persona) },
                            modifier = Modifier.testTag("voice_persona_${persona.id}")
                        ) {
                            Text(
                                text = "${persona.bengaliName} (${persona.englishName})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = persona.subtitleBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Orb + Mic control card
            item {
                FuturisticCard(accentBorder = isListening || isSpeaking) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val orbStatus = when {
                            isListening -> "শুনছি..."
                            uiState is VoiceUiState.Thinking -> "চিন্তা করছি..."
                            isSpeaking -> "${preferences.voicePersona.bengaliName} কথা বলছে..."
                            else -> "প্রস্তুত (${preferences.language.nativeName})"
                        }
                        AriyaOrbAvatar(
                            size = 136.dp,
                            isActive = isListening || isSpeaking || uiState is VoiceUiState.Thinking,
                            statusLabel = orbStatus
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        if (partialTranscript.isNotBlank()) {
                            Text(
                                text = "\"$partialTranscript\"",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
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
                                    .height(54.dp)
                                    .testTag("voice_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = strings.speakNow
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isListening) strings.stopSpeaking else strings.speakNow)
                            }

                            if (isSpeaking) {
                                Button(
                                    onClick = { viewModel.speechManager.stopSpeaking() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("voice_stop_tts_button")
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = strings.stopSpeaking)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("কণ্ঠ থামান")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "উত্তর মুখে শোনান (TTS)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Switch(
                                checked = autoSpeak,
                                onCheckedChange = { viewModel.setAutoSpeak(it) },
                                modifier = Modifier.testTag("voice_auto_speak_switch")
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = lang == preferences.language,
                                    onClick = { onLanguageChange(lang) },
                                    label = { Text(lang.nativeName) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "গোপনীয়তা: আপনার অনুমতি ছাড়া মাইক্রোফোন কখনোই চালু হয় না।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!speechError.isNullOrBlank()) {
                item {
                    FuturisticCard {
                        Text(
                            text = speechError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Latest AI Voice Output / Error
            when (val state = uiState) {
                is VoiceUiState.Streaming -> {
                    item {
                        FuturisticCard(accentBorder = true) {
                            Text(
                                text = preferences.voicePersona.bengaliName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.reply, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                is VoiceUiState.Ready -> {
                    item {
                        FuturisticCard(accentBorder = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${preferences.voicePersona.bengaliName} বলছে:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                IconButton(onClick = { viewModel.speakText(state.reply) }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Replay voice",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Text(state.reply, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                is VoiceUiState.Error -> {
                    item {
                        FuturisticCard {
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

        // Text interaction fallback bar
        Row(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = textFallback,
                onValueChange = { textFallback = it },
                placeholder = { Text(strings.tapToSpeak) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    )
                    .testTag("voice_text_send")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = Color.White)
            }
        }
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
