package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.RoutinesViewModel

@Composable
fun RoutinesScreen(
    preferences: UserPreferences,
    viewModel: RoutinesViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)
    val extended = AriyaTheme.colors

    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val executionMessage by viewModel.executionMessage.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var appsCsv by remember { mutableStateOf("") }
    var targetLang by remember { mutableStateOf(lang) }
    var readTimeWeather by remember { mutableStateOf(true) }

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    AriyaScreenBackground(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AriyaTopBar(
                title = ext.routinesTitle,
                subtitle = ext.routinesSubtitle,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!executionMessage.isNullOrBlank()) {
                    item {
                        FuturisticCard(accentBorder = true, cornerRadius = 22.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = executionMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmeraldSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.dismissMessage() }) {
                                    Text(strings.confirm)
                                }
                            }
                        }
                    }
                }

                item {
                    FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                        Text(
                            text = ext.routinesAddBtn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = extended.goldLight
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text(loc("রুটিনের নাম", "Routine title", "عنوان الروتين")) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("routine_title_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = trigger,
                            onValueChange = { trigger = it },
                            label = { Text(ext.routinesTriggerLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("routine_trigger_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = appsCsv,
                            onValueChange = { appsCsv = it },
                            label = { Text(ext.routinesAppsLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("routine_apps_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { option ->
                                FilterChip(
                                    selected = option == targetLang,
                                    onClick = { targetLang = option },
                                    label = { Text(option.nativeName) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ext.routinesTimeWeatherToggle,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = readTimeWeather,
                                onCheckedChange = { readTimeWeather = it }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    viewModel.addRoutine(
                                        title = title,
                                        triggerPhrase = trigger.ifBlank { title },
                                        targetLanguageCode = targetLang.code,
                                        readTimeAndWeatherInfo = readTimeWeather,
                                        appNamesCsv = appsCsv
                                    )
                                    title = ""
                                    trigger = ""
                                    appsCsv = ""
                                }
                            },
                            enabled = title.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("routine_save_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(ext.routinesAddBtn)
                        }
                    }
                }

                if (routines.isEmpty()) {
                    item {
                        FuturisticCard {
                            Text(
                                text = ext.routinesEmptyLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(routines, key = { it.id }) { routine ->
                        FuturisticCard(
                            accentBorder = routine.isEnabled,
                            cornerRadius = 24.dp,
                            modifier = Modifier.testTag("routine_card_${routine.id}")
                        ) {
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
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = extended.goldLight)
                                    Column {
                                        Text(
                                            text = routine.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "\"${routine.triggerPhrase}\" • ${AppLanguage.fromCode(routine.targetLanguageCode).nativeName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        if (routine.appNamesCsv.isNotBlank()) {
                                            Text(
                                                text = routine.appNamesCsv,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Switch(
                                    checked = routine.isEnabled,
                                    onCheckedChange = { viewModel.toggleRoutine(routine.id, it) }
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { viewModel.runRoutine(routine) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("routine_run_${routine.id}")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(ext.routinesRunBtn)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteRoutine(routine.id) },
                                    modifier = Modifier.testTag("routine_delete_${routine.id}")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
