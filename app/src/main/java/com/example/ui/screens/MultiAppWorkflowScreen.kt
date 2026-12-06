package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.WorkflowStepStatus
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.AutomationViewModel
import com.example.ui.viewmodel.WorkflowPreset

@Composable
fun MultiAppWorkflowScreen(
    preferences: UserPreferences,
    viewModel: AutomationViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val activeWorkflow by viewModel.activeWorkflow.collectAsStateWithLifecycle()
    val pickedMediaLabel by viewModel.pickedMediaLabel.collectAsStateWithLifecycle()
    val workflowTopic by viewModel.workflowTopic.collectAsStateWithLifecycle()
    val generatedDraft by viewModel.generatedDraft.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingWorkflow.collectAsStateWithLifecycle()
    val selectedTargetApp by viewModel.selectedTargetApp.collectAsStateWithLifecycle()
    val workflowSteps by viewModel.workflowSteps.collectAsStateWithLifecycle()
    val workflowStatus by viewModel.workflowStatus.collectAsStateWithLifecycle()
    val workflowError by viewModel.workflowError.collectAsStateWithLifecycle()

    var showShareConfirmation by remember { mutableStateOf(false) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.onMediaPicked(context, uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = ext.multiAppWorkflowTitle,
            subtitle = ext.quickSocialAppsTitle,
            onBack = onBack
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
                    Text(
                        text = ext.multiAppWorkflowTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WorkflowPreset.entries) { preset ->
                            FilterChip(
                                selected = preset == activeWorkflow,
                                onClick = { viewModel.selectWorkflow(preset) },
                                label = { Text(preset.title(lang)) },
                                modifier = Modifier.testTag("workflow_preset_${preset.name}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activeWorkflow.subtitle(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (workflowSteps.isNotEmpty()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Text(
                            text = ext.workflowStepProgressTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            workflowSteps.forEach { step ->
                                val (icon, tint) = when (step.status) {
                                    WorkflowStepStatus.COMPLETED -> Icons.Filled.CheckCircle to EmeraldSuccess
                                    WorkflowStepStatus.RUNNING -> Icons.Filled.HourglassTop to MaterialTheme.colorScheme.secondary
                                    WorkflowStepStatus.WAITING_FOR_USER -> Icons.Filled.HourglassTop to AmberWarning
                                    WorkflowStepStatus.FAILED -> Icons.Filled.Cancel to CrimsonError
                                    WorkflowStepStatus.PENDING -> Icons.Filled.RadioButtonUnchecked to MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("${step.stepIndex}. ${step.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        if (step.detail.isNotBlank()) {
                                            Text(step.detail, style = MaterialTheme.typography.labelSmall, color = tint)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!workflowStatus.isNullOrBlank()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Text(workflowStatus.orEmpty(), color = EmeraldSuccess, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (!workflowError.isNullOrBlank()) {
                item {
                    FuturisticCard {
                        Text(workflowError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Step 1: Pick media / source input
            item {
                FuturisticCard {
                    Text(
                        text = ext.workflowTopicLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (activeWorkflow == WorkflowPreset.FACEBOOK_POST_FLOW ||
                        activeWorkflow == WorkflowPreset.INSTAGRAM_REEL_FLOW ||
                        activeWorkflow == WorkflowPreset.MEDIA_CAPTION_SHARE
                    ) {
                        val pickMode = if (activeWorkflow == WorkflowPreset.INSTAGRAM_REEL_FLOW) {
                            ActivityResultContracts.PickVisualMedia.VideoOnly
                        } else {
                            ActivityResultContracts.PickVisualMedia.ImageAndVideo
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    mediaPickerLauncher.launch(PickVisualMediaRequest(pickMode))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("workflow_pick_media_button")
                            ) {
                                Icon(Icons.Filled.PermMedia, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(ext.pickMediaVideoBtn)
                            }
                            if (pickedMediaLabel.isNotBlank()) {
                                TextButton(onClick = { viewModel.clearPickedMedia() }) {
                                    Text(strings.delete)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (pickedMediaLabel.isNotBlank()) {
                                "${ext.mediaSelectedLabel}: $pickedMediaLabel"
                            } else {
                                ext.mediaNotSelectedLabel
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pickedMediaLabel.isNotBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = workflowTopic,
                        onValueChange = viewModel::updateWorkflowTopic,
                        label = { Text(ext.workflowTopicPlaceholder) },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_topic_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.runWorkflowStepGenerate() },
                            enabled = !isGenerating,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("workflow_generate_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(ext.studioGeneratingLabel)
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(ext.workflowRunBtn)
                            }
                        }
                        if (isGenerating || workflowSteps.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { viewModel.cancelWorkflow() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("workflow_cancel_button")
                            ) {
                                Text(ext.workflowCancelBtn)
                            }
                        }
                    }
                }
            }

            // Step 2 & 3: Review, Edit, Target App, Confirm Share
            item {
                FuturisticCard(accentBorder = generatedDraft.isNotBlank()) {
                    Text(
                        text = ext.studioReadyDraftLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = generatedDraft,
                        onValueChange = viewModel::updateGeneratedDraft,
                        label = { Text(ext.studioReadyDraftLabel) },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_draft_editor")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BENGALI -> "টার্গেট অ্যাপ নির্বাচন করুন:"
                            AppLanguage.ENGLISH -> "Select Target App:"
                            AppLanguage.ARABIC -> "اختر التطبيق المستهدف:"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Facebook", "Instagram", "WhatsApp", "YouTube", "Share Sheet")) { app ->
                            FilterChip(
                                selected = selectedTargetApp == app,
                                onClick = { viewModel.selectTargetApp(app) },
                                label = { Text(app) },
                                modifier = Modifier.testTag("workflow_target_$app")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showShareConfirmation = true },
                        enabled = generatedDraft.isNotBlank() || pickedMediaLabel.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("workflow_share_confirm_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${ext.workflowPrepareAppBtn} ($selectedTargetApp)")
                    }
                }
            }
        }
    }

    if (showShareConfirmation) {
        AlertDialog(
            onDismissRequest = { showShareConfirmation = false },
            title = { Text(ext.workflowConfirmPublishTitle) },
            text = { Text("${ext.workflowConfirmPublishBody}\n\nTarget: $selectedTargetApp") },
            confirmButton = {
                Button(onClick = {
                    showShareConfirmation = false
                    viewModel.executeConfirmedShare(context)
                }) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showShareConfirmation = false }) { Text(strings.cancel) }
            }
        )
    }
}
