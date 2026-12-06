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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.viewmodel.PrivacyLogViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PrivacyLogScreen(
    preferences: UserPreferences,
    viewModel: PrivacyLogViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)
    val extended = AriyaTheme.colors
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val formatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()) }

    AriyaScreenBackground(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AriyaTopBar(
                title = ext.privacyLogTitle,
                subtitle = ext.privacyLogSubtitle,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (logs.isNotEmpty()) {
                    item {
                        Button(
                            onClick = { viewModel.clearAllLogs() },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("privacy_log_clear_all_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(ext.privacyLogClearAllBtn)
                        }
                    }
                }

                if (logs.isEmpty()) {
                    item {
                        FuturisticCard(cornerRadius = 24.dp) {
                            Text(
                                text = ext.privacyLogEmptyLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("privacy_log_empty_label")
                            )
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { entry ->
                        val icon = when (entry.sensorType) {
                            "MIC" -> Icons.Filled.Mic
                            "CAMERA" -> Icons.Filled.CameraAlt
                            "SCREEN" -> Icons.Filled.ScreenShare
                            else -> Icons.Filled.Security
                        }
                        FuturisticCard(
                            cornerRadius = 22.dp,
                            modifier = Modifier.testTag("privacy_log_item_${entry.id}")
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
                                    Icon(icon, contentDescription = entry.sensorType, tint = extended.goldLight)
                                    Column {
                                        Text(
                                            text = "[${entry.sensorType}] ${entry.reason}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (entry.detail.isNotBlank()) {
                                            Text(
                                                text = entry.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = formatter.format(Date(entry.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.deleteLog(entry.id) },
                                    modifier = Modifier.testTag("privacy_log_delete_${entry.id}")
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
