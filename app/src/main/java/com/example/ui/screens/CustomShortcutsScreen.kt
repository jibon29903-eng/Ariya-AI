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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CustomShortcutEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.PendingActionConfirmation
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.AutomationViewModel

@Composable
fun CustomShortcutsScreen(
    preferences: UserPreferences,
    viewModel: AutomationViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val feedback by viewModel.shortcutFeedback.collectAsStateWithLifecycle()
    val pendingShortcutConfirm by viewModel.pendingShortcutConfirm.collectAsStateWithLifecycle()
    val pendingActionConfirm by viewModel.pendingActionConfirm.collectAsStateWithLifecycle()
    val pendingRoute by viewModel.pendingRoute.collectAsStateWithLifecycle()

    var newTitle by remember { mutableStateOf("") }
    var newCommand by remember { mutableStateOf("") }
    var newRequiresConfirm by remember { mutableStateOf(true) }
    var editingShortcut by remember { mutableStateOf<CustomShortcutEntity?>(null) }

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    LaunchedEffect(pendingRoute) {
        val route = pendingRoute
        if (route != null) {
            viewModel.consumePendingRoute()
            onNavigate(route)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.shortcutsTitle,
            subtitle = ext.shortcutsSavedListTitle,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!feedback.isNullOrBlank()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(feedback.orEmpty(), color = EmeraldSuccess, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.dismissFeedback() }) { Text(strings.confirm) }
                        }
                    }
                }
            }

            item {
                FuturisticCard(accentBorder = true) {
                    Text(ext.shortcutsCreateTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text(loc("শর্টকাটের নাম (যেমন: সকালের সূচি)", "Shortcut name (e.g. Morning Routine)", "اسم الاختصار (مثل: روتين الصباح)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shortcut_title_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newCommand,
                        onValueChange = { newCommand = it },
                        label = { Text(ext.shortcutsTriggerLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shortcut_command_input")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            loc("চালানোর আগে কনফার্মেশন চাইবে", "Ask confirmation before running", "طلب التأكيد قبل التشغيل"),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(checked = newRequiresConfirm, onCheckedChange = { newRequiresConfirm = it })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (newTitle.isNotBlank() && newCommand.isNotBlank()) {
                                viewModel.addShortcut(
                                    title = newTitle,
                                    commandText = newCommand,
                                    moduleId = AriyaModuleId.MOBILE_CONTROL.id,
                                    requiresConfirmation = newRequiresConfirm
                                )
                                newTitle = ""
                                newCommand = ""
                            }
                        },
                        enabled = newTitle.isNotBlank() && newCommand.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("shortcut_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(ext.shortcutsCreateBtn)
                    }
                }
            }

            items(shortcuts, key = { it.id }) { shortcut ->
                FuturisticCard(accentBorder = shortcut.isEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(shortcut.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = shortcut.commandText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = loc("ব্যবহৃত হয়েছে: ${shortcut.usageCount} বার", "Used: ${shortcut.usageCount} times", "استُخدم: ${shortcut.usageCount} مرة"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = shortcut.isEnabled,
                            onCheckedChange = { viewModel.toggleShortcutEnabled(shortcut, it) },
                            modifier = Modifier.testTag("shortcut_switch_${shortcut.id}")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { viewModel.requestRunShortcut(shortcut) },
                            enabled = shortcut.isEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("shortcut_run_${shortcut.id}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.shortcutsTestRunBtn)
                        }
                        IconButton(
                            onClick = { editingShortcut = shortcut },
                            modifier = Modifier.testTag("shortcut_edit_${shortcut.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                        }
                        IconButton(
                            onClick = { viewModel.deleteShortcut(shortcut.id) },
                            modifier = Modifier.testTag("shortcut_delete_${shortcut.id}")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete)
                        }
                    }
                }
            }
        }
    }

    val toEdit = editingShortcut
    if (toEdit != null) {
        var editTitle by remember(toEdit.id) { mutableStateOf(toEdit.title) }
        var editCommand by remember(toEdit.id) { mutableStateOf(toEdit.commandText) }
        var editConfirm by remember(toEdit.id) { mutableStateOf(toEdit.requiresConfirmation) }

        AlertDialog(
            onDismissRequest = { editingShortcut = null },
            title = { Text(strings.edit) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text(loc("শর্টকাটের নাম", "Shortcut name", "اسم الاختصار")) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editCommand,
                        onValueChange = { editCommand = it },
                        label = { Text(ext.shortcutsTriggerLabel) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(loc("কনফার্মেশন চাইবে", "Require confirmation", "يتطلب تأكيدًا"), style = MaterialTheme.typography.bodySmall)
                        Switch(checked = editConfirm, onCheckedChange = { editConfirm = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateShortcut(toEdit, editTitle, editCommand, editConfirm)
                    editingShortcut = null
                }) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingShortcut = null }) { Text(strings.cancel) }
            }
        )
    }

    val shortcutConfirm = pendingShortcutConfirm
    if (shortcutConfirm != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissShortcutConfirmation() },
            title = { Text(strings.voiceConfirmDialogTitle) },
            text = { Text("'${shortcutConfirm.title}' (${shortcutConfirm.commandText})") },
            confirmButton = {
                Button(onClick = { viewModel.confirmAndRunPendingShortcut() }) { Text(strings.runAction) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissShortcutConfirmation() }) { Text(strings.cancel) }
            }
        )
    }

    when (val actionConfirm = pendingActionConfirm) {
        is PendingActionConfirmation.CallConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingAction() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(actionConfirm.summaryBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction(useDirectCall = false) }) { Text(strings.open) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingAction() }) { Text(strings.cancel) }
                }
            )
        }
        is PendingActionConfirmation.WhatsAppConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingAction() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text("\"${actionConfirm.messageBody}\"") },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingAction() }) { Text(strings.cancel) }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityClickConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingAction() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(actionConfirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingAction() }) { Text(strings.cancel) }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingAction() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(actionConfirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingAction() }) { Text(strings.cancel) }
                }
            )
        }
        null -> Unit
    }
}
