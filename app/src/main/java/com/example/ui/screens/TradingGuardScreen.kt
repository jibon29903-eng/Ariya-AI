package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.TradingGuardViewModel
import java.util.Locale

@Composable
fun TradingGuardScreen(
    viewModel: TradingGuardViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedMarket by remember { mutableStateOf("REAL") }
    var assetInput by remember { mutableStateOf("EUR/USD") }
    var direction by remember { mutableStateOf("CALL") }
    var stakeInput by remember { mutableStateOf("10") }
    var payoutInput by remember { mutableStateOf("85") }
    var notesInput by remember { mutableStateOf("") }

    var limitInput by remember(state.dailyLossLimit) { mutableStateOf(state.dailyLossLimit.toInt().toString()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = "Trading Guard (শিক্ষামূলক)",
            subtitle = "Quotex Real Market • Strict Mode",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Educational disclaimer
            item {
                FuturisticCard(accentBorder = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text(
                                text = "শুধুমাত্র শিক্ষামূলক অনুশীলন ও রিস্ক ডিসিপ্লিন",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "এই মডিউল কোনো রিয়েল ট্রেড এক্সিকিউট করে না এবং কোনো ট্রেডিং অ্যাকাউন্টে সংযুক্ত হয় না।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Daily status metrics
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FuturisticCard(modifier = Modifier.weight(1f)) {
                        Text("আজকের এন্ট্রি", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${state.todayEntries.size} / ${state.maxEntriesPerDay}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isLockedByEntryCap) CrimsonError else MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "বাকি: ${state.entriesRemaining}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    FuturisticCard(modifier = Modifier.weight(1f)) {
                        Text("দৈনিক লস সীমা", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "$%.1f / $%.0f", state.todayLossTotal, state.dailyLossLimit),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isLockedByLossLimit) CrimsonError else EmeraldSuccess
                        )
                        Text(
                            text = String.format(Locale.US, "Net: %+.2f", state.todayNetPnl),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (!state.guardMessage.isNullOrBlank()) {
                item {
                    FuturisticCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.guardMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.dismissMessage() }) { Text("OK") }
                        }
                    }
                }
            }

            // Risk controls & Strict mode settings
            item {
                FuturisticCard {
                    Text(
                        text = "ঝুঁকি নিয়ন্ত্রণ সেটিংস",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict Mode (ডিফল্ট ON)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "সীমা পূর্ণ হলে নতুন অনুশীলন এন্ট্রি ব্লক করে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.strictMode,
                            onCheckedChange = { checked ->
                                viewModel.updateRiskSettings(
                                    state.dailyLossLimit,
                                    checked,
                                    state.otcEnabled,
                                    state.maxEntriesPerDay
                                )
                            },
                            modifier = Modifier.testTag("trading_strict_mode_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("OTC মার্কেট অনুশীলন অনুমতি", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "ডিফল্ট বন্ধ — শুধুমাত্র Quotex Real Market চালু থাকে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.otcEnabled,
                            onCheckedChange = { checked ->
                                if (!checked) selectedMarket = "REAL"
                                viewModel.updateRiskSettings(
                                    state.dailyLossLimit,
                                    state.strictMode,
                                    checked,
                                    state.maxEntriesPerDay
                                )
                            },
                            modifier = Modifier.testTag("trading_otc_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = limitInput,
                            onValueChange = { limitInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Daily Loss Limit ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val parsed = limitInput.toDoubleOrNull() ?: 50.0
                                viewModel.updateRiskSettings(
                                    parsed,
                                    state.strictMode,
                                    state.otcEnabled,
                                    state.maxEntriesPerDay
                                )
                            },
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("আপডেট")
                        }
                    }
                }
            }

            // Practice entry logger
            item {
                val locked = state.strictMode && (state.isLockedByEntryCap || state.isLockedByLossLimit)
                FuturisticCard(accentBorder = !locked) {
                    Text(
                        text = "অনুশীলন এন্ট্রি লগ করুন",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (locked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = CrimsonError)
                            Text(
                                text = "Strict Mode লক সক্রিয়: আজকের জন্য অনুশীলন সম্পন্ন। অযথা ওভারট্রেডিং এড়িয়ে বিরতি নিন।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonError
                            )
                        }
                    } else {
                        // Market separation
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedMarket == "REAL",
                                onClick = { selectedMarket = "REAL" },
                                label = { Text("Quotex Real Market") }
                            )
                            FilterChip(
                                selected = selectedMarket == "OTC",
                                onClick = { selectedMarket = "OTC" },
                                label = { Text("OTC (সতর্কতা সহ)") }
                            )
                        }

                        if (selectedMarket == "OTC") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = AmberWarning)
                                Text(
                                    text = if (state.otcEnabled) "OTC মার্কেটে অ্যালগরিদমিক ভোলাটিলিটি বেশি — সতর্ক থাকুন।"
                                    else "OTC মার্কেট বন্ধ আছে। ব্যবহার করতে চাইলে উপরের সুইচ চালু করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberWarning
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = assetInput,
                                onValueChange = { assetInput = it },
                                label = { Text("অ্যাসেট (EUR/USD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = stakeInput,
                                onValueChange = { stakeInput = it },
                                label = { Text("স্টেক ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = direction == "CALL",
                                onClick = { direction = "CALL" },
                                label = { Text("CALL (Up)") }
                            )
                            FilterChip(
                                selected = direction == "PUT",
                                onClick = { direction = "PUT" },
                                label = { Text("PUT (Down)") }
                            )
                            OutlinedTextField(
                                value = payoutInput,
                                onValueChange = { payoutInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Payout %") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("কেন এই এন্ট্রি নিলেন? (শিক্ষামূলক নোট)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    viewModel.logPracticeEntry(
                                        assetName = assetInput,
                                        marketType = selectedMarket,
                                        direction = direction,
                                        stakeAmount = stakeInput.toDoubleOrNull() ?: 10.0,
                                        isWin = true,
                                        payoutPercent = payoutInput.toDoubleOrNull() ?: 85.0,
                                        notes = notesInput
                                    )
                                    notesInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("trading_log_win_button")
                            ) {
                                Text("Log WIN")
                            }
                            Button(
                                onClick = {
                                    viewModel.logPracticeEntry(
                                        assetName = assetInput,
                                        marketType = selectedMarket,
                                        direction = direction,
                                        stakeAmount = stakeInput.toDoubleOrNull() ?: 10.0,
                                        isWin = false,
                                        payoutPercent = payoutInput.toDoubleOrNull() ?: 85.0,
                                        notes = notesInput
                                    )
                                    notesInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("trading_log_loss_button")
                            ) {
                                Text("Log LOSS")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "আজকের অনুশীলন লগ (${state.todayEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(state.todayEntries, key = { it.id }) { entry ->
                FuturisticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.assetName} • ${entry.marketType} • ${entry.direction}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "Stake: $%.1f | PnL: %+.2f", entry.stakeAmount, entry.pnlAmount),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entry.outcome == "WIN") EmeraldSuccess else CrimsonError
                            )
                            if (entry.notes.isNotBlank()) {
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.deleteEntry(entry.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete entry")
                        }
                    }
                }
            }
        }
    }
}
