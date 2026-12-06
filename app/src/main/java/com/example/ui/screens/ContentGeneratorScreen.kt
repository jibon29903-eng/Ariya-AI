package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.ContentLengthOption
import com.example.model.ContentToneOption
import com.example.model.ContentTypeOption
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.ContentGeneratorViewModel

@Composable
fun ContentGeneratorScreen(
    preferences: UserPreferences,
    viewModel: ContentGeneratorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val contentType by viewModel.contentType.collectAsStateWithLifecycle()
    val targetLanguage by viewModel.targetLanguage.collectAsStateWithLifecycle()
    val tone by viewModel.tone.collectAsStateWithLifecycle()
    val length by viewModel.length.collectAsStateWithLifecycle()
    val styleNote by viewModel.styleNote.collectAsStateWithLifecycle()
    val topicInput by viewModel.topicInput.collectAsStateWithLifecycle()
    val generatedText by viewModel.generatedText.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val saveFeedback by viewModel.saveFeedback.collectAsStateWithLifecycle()

    var isEditMode by remember { mutableStateOf(false) }

    LaunchedEffect(saveFeedback) {
        val msg = saveFeedback ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.dismissSaveFeedback()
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
            title = strings.contentStudioTitle,
            subtitle = ext.studioSubtitle,
            onBack = onBack,
            actions = {
                if (generatedText.isNotBlank()) {
                    IconButton(
                        onClick = { viewModel.clearOutput() },
                        modifier = Modifier.testTag("content_clear_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = strings.clearChat)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FuturisticCard(accentBorder = true) {
                    Text(ext.studioTypeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ContentTypeOption.entries) { option ->
                            FilterChip(
                                selected = option == contentType,
                                onClick = { viewModel.selectContentType(option) },
                                label = { Text(option.label(lang)) },
                                modifier = Modifier.testTag("content_type_${option.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "${ext.studioOutputLangLabel} • ${ext.studioToneLabel} • ${ext.studioLengthLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { langOpt ->
                            FilterChip(
                                selected = langOpt == targetLanguage,
                                onClick = { viewModel.selectTargetLanguage(langOpt) },
                                label = { Text(langOpt.nativeName) },
                                modifier = Modifier.testTag("content_lang_${langOpt.code}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ContentToneOption.entries) { toneOpt ->
                            FilterChip(
                                selected = toneOpt == tone,
                                onClick = { viewModel.selectTone(toneOpt) },
                                label = { Text(toneOpt.label(lang)) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ContentLengthOption.entries) { lenOpt ->
                            FilterChip(
                                selected = lenOpt == length,
                                onClick = { viewModel.selectLength(lenOpt) },
                                label = { Text(lenOpt.label(lang)) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = viewModel::updateTopicInput,
                        label = { Text(ext.studioTopicLabel) },
                        placeholder = { Text(ext.studioTopicPlaceholder) },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("content_topic_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = styleNote,
                        onValueChange = viewModel::updateStyleNote,
                        label = {
                            Text(
                                loc(
                                    "বিশেষ স্টাইল নির্দেশনা (ঐচ্ছিক, যেমন: ইমোজি সহ / ভদ্র)",
                                    "Custom style note (optional, e.g. with emojis / formal)",
                                    "ملاحظة أسلوب اختيارية (مثل: مع رموز تعبيرية / رسمي)"
                                )
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("content_style_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            isEditMode = false
                            viewModel.generateContent()
                        },
                        enabled = !isGenerating && topicInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("content_generate_button")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(ext.studioGeneratingLabel)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(ext.studioGenerateBtn)
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    FuturisticCard {
                        Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (generatedText.isNotBlank()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ext.studioReadyDraftLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { isEditMode = !isEditMode },
                                modifier = Modifier.testTag("content_edit_toggle")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEditMode) loc("প্রিভিউ", "Preview", "معاينة") else strings.edit)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (isEditMode) {
                            OutlinedTextField(
                                value = generatedText,
                                onValueChange = viewModel::updateGeneratedText,
                                minLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("content_editable_output")
                            )
                        } else {
                            Text(generatedText, style = MaterialTheme.typography.bodyLarge)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    isEditMode = false
                                    viewModel.generateContent()
                                },
                                enabled = !isGenerating,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("content_regenerate_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.regenerate, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { viewModel.saveDraftToMemory() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("content_save_memory_button")
                            ) {
                                Icon(Icons.Filled.BookmarkAdd, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.saveToMemory, maxLines = 1)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ARIYA Content", generatedText))
                                    Toast.makeText(context, strings.copiedMsg, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("content_copy_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.copy)
                            }
                            OutlinedButton(
                                onClick = { viewModel.speakGenerated() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("content_speak_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(ext.studioSpeakBtn)
                            }
                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, generatedText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, ext.studioShareBtn))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("content_share_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(ext.studioShareBtn)
                            }
                        }
                    }
                }
            }
        }
    }
}
