package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MemoryEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.viewmodel.MemoryViewModel

@Composable
fun MemoryScreen(
    preferences: UserPreferences,
    viewModel: MemoryViewModel,
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var showAddOrEditDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        containerColor = Color.Transparent,
        topBar = {
            AriyaTopBar(
                title = strings.memoryTitle,
                subtitle = ext.memorySubtitle,
                onBack = onBack,
                actions = {
                    if (memories.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("memory_clear_all_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = ext.memoryClearAllBtn)
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMemory = null
                    showAddOrEditDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("memory_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = ext.memoryAddTitle)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = loc("চ্যাটে মেমোরি ব্যবহার করুন", "Use Memory in AI Chats", "استخدام الذاكرة في المحادثات"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = loc(
                                        "চালু থাকলে আরিয়া আপনার পছন্দ মনে রেখে উত্তর দেবে",
                                        "When enabled, ARIYA personalizes answers using your saved notes",
                                        "عند التفعيل، تتذكر أريا تفضيلاتك لتحسين الردود"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.memoryEnabled,
                                onCheckedChange = onToggleMemoryEnabled,
                                modifier = Modifier.testTag("memory_enabled_switch")
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = loc(
                                    "নিরাপত্তা নীতি: পাসওয়ার্ড, পিন, OTP বা API Key কখনোই মেমোরিতে সেভ হয় না।",
                                    "Safety Rule: Passwords, PINs, OTPs, and API keys are never saved to Memory.",
                                    "سياسة الأمان: يُمنع حفظ كلمات المرور أو رموز OTP أو مفاتيح API في الذاكرة."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                if (!feedback.isNullOrBlank()) {
                    item {
                        FuturisticCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = feedback.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.dismissFeedback() }) {
                                    Text(strings.confirm)
                                }
                            }
                        }
                    }
                }

                if (memories.isEmpty()) {
                    item {
                        FuturisticCard {
                            Text(
                                text = ext.memoryEmptyLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = loc(
                                    "নিচের + বাটনে চাপ দিয়ে আপনার পছন্দ, পেশা বা শেখার লক্ষ্য যোগ করুন।",
                                    "Tap the + button below to save your preferences, job role, or study goals.",
                                    "اضغط على زر + بالأسفل لحفظ تفضيلاتك أو عملك أو أهدافك."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(memories, key = { it.id }) { mem ->
                        FuturisticCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mem.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = mem.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = mem.content,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingMemory = mem
                                        showAddOrEditDialog = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                    }
                                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddOrEditDialog) {
        MemoryEditorDialog(
            language = lang,
            initial = editingMemory,
            onDismiss = { showAddOrEditDialog = false },
            onSave = { title, content, category ->
                val target = editingMemory
                if (target == null) {
                    viewModel.addMemory(title, content, category)
                } else {
                    viewModel.updateMemory(target, title, content, category)
                }
                showAddOrEditDialog = false
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(ext.memoryClearAllBtn) },
            text = {
                Text(
                    loc(
                        "সংরক্ষিত সব মেমোরি স্থায়ীভাবে মুছে যাবে।",
                        "All saved memories will be permanently removed.",
                        "سيتم حذف جميع الذكريات المحفوظة نهائيًا."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    viewModel.clearAllMemories()
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    language: AppLanguage,
    initial: MemoryEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val strings = LocalizedStrings.forLanguage(language)
    val ext = ExtendedLocalizedStrings.forLanguage(language)
    val categories = when (language) {
        AppLanguage.BENGALI -> listOf("পছন্দ", "কাজ", "শেখা", "ভ্রমণ")
        AppLanguage.ENGLISH -> listOf("Preferences", "Work", "Learning", "Travel")
        AppLanguage.ARABIC -> listOf("تفضيلات", "عمل", "تعلّم", "سفر")
    }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: categories.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) ext.memoryAddTitle
                else when (language) {
                    AppLanguage.BENGALI -> "মেমোরি সম্পাদনা"
                    AppLanguage.ENGLISH -> "Edit Memory"
                    AppLanguage.ARABIC -> "تعديل الذاكرة"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(ext.memoryKeyLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("memory_dialog_title")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(ext.memoryValueLabel) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("memory_dialog_content")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, category) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier.testTag("memory_dialog_save")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
