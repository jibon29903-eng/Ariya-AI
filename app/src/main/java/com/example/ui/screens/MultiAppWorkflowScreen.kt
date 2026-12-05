package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.AutomationViewModel
import com.example.ui.viewmodel.WorkflowPreset

@Composable
fun MultiAppWorkflowScreen(
    viewModel: AutomationViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeWorkflow by viewModel.activeWorkflow.collectAsStateWithLifecycle()
    val pickedMediaLabel by viewModel.pickedMediaLabel.collectAsStateWithLifecycle()
    val workflowTopic by viewModel.workflowTopic.collectAsStateWithLifecycle()
    val generatedDraft by viewModel.generatedDraft.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingWorkflow.collectAsStateWithLifecycle()
    val selectedTargetApp by viewModel.selectedTargetApp.collectAsStateWithLifecycle()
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
            title = "মাল্টি-অ্যাপ ওয়ার্কফ্লো",
            subtitle = "ধাপে ধাপে নিরাপদ ক্রস-অ্যাপ সহায়তা",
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
                    Text("ওয়ার্কফ্লো নির্বাচন করুন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WorkflowPreset.entries) { preset ->
                            FilterChip(
                                selected = preset == activeWorkflow,
                                onClick = { viewModel.selectWorkflow(preset) },
                                label = { Text(preset.titleBn) },
                                modifier = Modifier.testTag("workflow_preset_${preset.name}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activeWorkflow.subtitleBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    Text("ধাপ ১: ফাইল বা বিষয় বাছাই", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (activeWorkflow == WorkflowPreset.MEDIA_CAPTION_SHARE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    mediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("workflow_pick_media_button")
                            ) {
                                Icon(Icons.Filled.PermMedia, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ভিডিও / ছবি বাছুন")
                            }
                            if (pickedMediaLabel.isNotBlank()) {
                                TextButton(onClick = { viewModel.clearPickedMedia() }) {
                                    Text("সরান")
                                }
                            }
                        }
                        if (pickedMediaLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "সংযুক্ত: $pickedMediaLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = workflowTopic,
                        onValueChange = viewModel::updateWorkflowTopic,
                        label = {
                            Text(
                                when (activeWorkflow) {
                                    WorkflowPreset.MEDIA_CAPTION_SHARE -> "ভিডিও/ছবি কী বিষয়ে? (যেমন: রিয়াদ ভ্রমণ বা পণ্য রিভিউ)"
                                    WorkflowPreset.ARABIC_TO_WHATSAPP -> "আরবি বার্তাটি পেস্ট করুন বা লিখুন"
                                    WorkflowPreset.DAILY_ROUTINE_REPORT -> "অতিরিক্ত নোট (ঐচ্ছিক — প্ল্যানারের কাজ স্বয়ংক্রিয় যুক্ত হবে)"
                                }
                            )
                        },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_topic_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.runWorkflowStepGenerate() },
                        enabled = !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("workflow_generate_button")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ধাপ ২ চলছে: AI খসড়া তৈরি হচ্ছে...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ধাপ ২: ক্যাপশন / উত্তর তৈরি করুন")
                        }
                    }
                }
            }

            // Step 2 & 3: Review, Edit, Target App, Confirm Share
            item {
                FuturisticCard(accentBorder = generatedDraft.isNotBlank()) {
                    Text("ধাপ ৩: পর্যালোচনা, সম্পাদনা ও অ্যাপ নির্বাচন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = generatedDraft,
                        onValueChange = viewModel::updateGeneratedDraft,
                        label = { Text("প্রস্তুত লেখা (শেয়ারের আগে পরিবর্তন করতে পারবেন)") },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_draft_editor")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("কোন অ্যাপে প্রস্তুত করবেন?", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("WhatsApp", "YouTube", "Share Sheet").forEach { app ->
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
                        Text("নিশ্চিত করে $selectedTargetApp-এ খুলুন")
                    }
                }
            }
        }
    }

    if (showShareConfirmation) {
        AlertDialog(
            onDismissRequest = { showShareConfirmation = false },
            title = { Text("শেয়ার নিশ্চিত করুন") },
            text = {
                Text("ARIYA আপনার তৈরি ক্যাপশন${if (pickedMediaLabel.isNotBlank()) " এবং নির্বাচিত ফাইল" else ""} $selectedTargetApp-এ পাঠানোর জন্য Android শেয়ার স্ক্রিন খুলবে। স্বয়ংক্রিয়ভাবে কোথাও পোস্ট হবে না। এগিয়ে যাবেন?")
            },
            confirmButton = {
                Button(onClick = {
                    showShareConfirmation = false
                    viewModel.executeConfirmedShare(context)
                }) {
                    Text("হ্যাঁ, খুলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showShareConfirmation = false }) { Text("বাতিল") }
            }
        )
    }
}
