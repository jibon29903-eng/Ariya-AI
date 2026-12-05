package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.viewmodel.TranslatorUiState
import com.example.ui.viewmodel.TranslatorViewModel

@Composable
fun TranslatorScreen(
    viewModel: TranslatorViewModel,
    onBack: () -> Unit,
    onSpeakArabicOrBengali: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isArabicToBengali by viewModel.isArabicToBengali.collectAsStateWithLifecycle()
    val saudiWorkplaceMode by viewModel.isSaudiWorkplaceMode.collectAsStateWithLifecycle()
    var sourceInput by remember { mutableStateOf("") }

    val quickSaudiPhrases = if (isArabicToBengali) {
        listOf(
            "السلام عليكم يا مدير، العمل جاهز الآن",
            "لو سمحت، أحتاج إلى مساعدة في هذا العمل",
            "متى وقت الاستراحة اليوم؟",
            "أين موقع المخزن لو سمحت؟",
            "إن شاء الله سأنهي المهمة بسرعة"
        )
    } else {
        listOf(
            "আসসালামু আলাইকুম, কাজটি এখন সম্পূর্ণ হয়েছে",
            "দয়া করে একটু সাহায্য করবেন?",
            "আজকের বেতন বা ওভারটাইম সম্পর্কে জানতে চাই",
            "আমি এখন নামাজের বিরতিতে যাচ্ছি",
            "এই ঠিকানাটি কোথায় একটু বলবেন?"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = "আরবি ↔ বাংলা অনুবাদক",
            subtitle = "সৌদি কর্মক্ষেত্র ও উচ্চারণ সহায়ক",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FuturisticCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabicToBengali) "العربية (Arabic)" else "বাংলা (Bengali)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        IconButton(
                            onClick = { viewModel.toggleDirection() },
                            modifier = Modifier.testTag("translator_swap_button")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap language direction")
                        }
                        Text(
                            text = if (isArabicToBengali) "বাংলা (Bengali)" else "العربية (Saudi Arabic)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "সৌদি কর্মক্ষেত্র মোড",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "প্রবাসী ভাই-বোনদের কাজের ভদ্র ও প্রচলিত ভাষা",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = saudiWorkplaceMode,
                            onCheckedChange = { viewModel.setSaudiWorkplaceMode(it) },
                            modifier = Modifier.testTag("translator_saudi_mode_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = sourceInput,
                        onValueChange = { sourceInput = it },
                        label = {
                            Text(
                                if (isArabicToBengali) "আরবি বাক্য বা শব্দ লিখুন..."
                                else "বাংলা বাক্য লিখুন..."
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("translator_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.translate(sourceInput) },
                        enabled = sourceInput.isNotBlank() && uiState !is TranslatorUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("translator_submit_button")
                    ) {
                        Icon(Icons.Filled.Translate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("অনুবাদ ও উচ্চারণ দেখুন")
                    }
                }
            }

            item {
                Text(
                    text = "দ্রুত সৌদি কর্মক্ষেত্র উদাহরণ:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickSaudiPhrases) { phrase ->
                        AssistChip(
                            onClick = {
                                sourceInput = phrase
                                viewModel.translate(phrase)
                            },
                            label = { Text(phrase, maxLines = 1) }
                        )
                    }
                }
            }

            when (val state = uiState) {
                is TranslatorUiState.Loading -> {
                    item {
                        FuturisticCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                Text("ARIYA অনুবাদ ও বাংলা উচ্চারণ তৈরি করছে...")
                            }
                        }
                    }
                }

                is TranslatorUiState.Success -> {
                    val res = state.result
                    item {
                        FuturisticCard(accentBorder = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "অনুবাদ ফলাফল",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row {
                                    IconButton(onClick = { onSpeakArabicOrBengali(res.translatedText) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak translation")
                                    }
                                    IconButton(onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Translation", res.translatedText))
                                        Toast.makeText(context, "ক্লিপবোর্ডে কপি হয়েছে", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy translation")
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            TranslationSection("মূল লেখা (Original)", res.originalText)
                            TranslationSection("অনুবাদ (Translated)", res.translatedText, highlight = true)
                            TranslationSection("বাংলা উচ্চারণ (Pronunciation)", res.bengaliPronunciation)
                            TranslationSection("সহজ ব্যাখ্যা (Explanation)", res.simpleExplanation)
                            TranslationSection("সৌদি কর্মক্ষেত্র টিপস", res.saudiContextNote)
                        }
                    }
                }

                is TranslatorUiState.Error -> {
                    item {
                        FuturisticCard {
                            Text(state.message, color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.translate(sourceInput) }) {
                                Text("আবার চেষ্টা করুন")
                            }
                        }
                    }
                }

                TranslatorUiState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun TranslationSection(label: String, value: String, highlight: Boolean = false) {
    if (value.isBlank()) return
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
    }
}
