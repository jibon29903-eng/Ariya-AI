package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.PendingActionConfirmation
import com.example.domain.model.ErrorCatalog
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import com.example.model.ControlMode
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.ScreenIntelligenceViewModel

@Composable
fun ScreenIntelligenceScreen(
    preferences: UserPreferences,
    viewModel: ScreenIntelligenceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val isSharing by viewModel.isSharing.collectAsStateWithLifecycle()
    val latestScreenshot by viewModel.latestScreenshot.collectAsStateWithLifecycle()
    val captureError by viewModel.captureError.collectAsStateWithLifecycle()
    val isSecureScreenBlocked by viewModel.isSecureScreenBlocked.collectAsStateWithLifecycle()
    val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isEmergencyStopped by viewModel.isEmergencyStopped.collectAsStateWithLifecycle()
    val inspectedNodes by viewModel.inspectedNodes.collectAsStateWithLifecycle()
    val analysisOutput by viewModel.analysisOutput.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()
    val analysisError by viewModel.analysisError.collectAsStateWithLifecycle()
    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val liveGuideEnabled by viewModel.liveGuideEnabled.collectAsStateWithLifecycle()
    val liveCountdownSec by viewModel.liveCountdownSec.collectAsStateWithLifecycle()

    var screenQuestion by remember { mutableStateOf("") }
    var textEntryTarget by remember { mutableStateOf("") }
    var textEntryBody by remember { mutableStateOf("") }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startScreenSharing(context, result.resultCode, result.data!!)
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    fun launchScreenShareConsent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.screenControlTitle,
            subtitle = "MediaProjection & Accessibility",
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
                Button(
                    onClick = { viewModel.triggerEmergencyStop(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("screen_emergency_stop_button")
                ) {
                    Icon(Icons.Filled.Emergency, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.emergencyStopLabel)
                }
            }

            if (preferences.controlMode != ControlMode.ADVANCED) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Text(ControlMode.ADVANCED.label(lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (lang) {
                                AppLanguage.BENGALI -> "স্ক্রিন বিশ্লেষণ ও অ্যাক্সেসিবিলিটি ব্যবহার করতে Advanced Mode চালু করুন। সবসময় আপনার স্পষ্ট অনুমোদন প্রদর্শিত হবে।"
                                AppLanguage.ENGLISH -> "Enable Advanced Mode for consented screen vision and assistive accessibility actions."
                                AppLanguage.ARABIC -> "قم بتفعيل الوضع المتقدم لرؤية الشاشة وإجراءات المساعدة بموافقتك."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.enableAdvancedMode() }) {
                            Text(ControlMode.ADVANCED.label(lang))
                        }
                    }
                }
            }

            // Screen View (MediaProjection)
            item {
                FuturisticCard(accentBorder = isSharing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = if (isSharing) EmeraldSuccess else MaterialTheme.colorScheme.secondary
                            )
                            Text(strings.screenControlTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (isSharing) ext.screenShareActive else ext.screenShareInactive,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSharing) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.BENGALI -> "স্ক্রিন শেয়ারিং কেবল আপনার স্পষ্ট সম্মতিতেই শুরু হয় এবং নোটিফিকেশন ও এখানে Stop বাটন সবসময় দৃশ্যমান থাকে।"
                            AppLanguage.ENGLISH -> "Screen sharing only runs with your explicit consent and always keeps a visible Stop notification."
                            AppLanguage.ARABIC -> "تعمل مشاركة الشاشة فقط بموافقتك الصريحة مع وجود زر إيقاف واضح دائمًا."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (isSharing) viewModel.stopScreenSharing(context) else launchScreenShareConsent()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSharing) CrimsonError else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("screen_share_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isSharing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSharing) ext.screenStopShareBtn else ext.screenStartShareBtn)
                    }

                    if (isSecureScreenBlocked) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val securePres = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, lang)
                        Text(
                            text = securePres.message,
                            color = CrimsonError,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("screen_secure_blocked_banner")
                        )
                    } else if (!captureError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(captureError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    latestScreenshot?.let { bmp ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Captured screen preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = screenQuestion,
                        onValueChange = { screenQuestion = it },
                        label = { Text(ext.cameraPromptLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.analyzeCurrentScreen(screenQuestion, translateArabicOnly = false) },
                            enabled = isSharing && !isAnalyzing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("screen_explain_button")
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            } else {
                                Text(ext.screenAnalyzeBtn)
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.analyzeCurrentScreen("", translateArabicOnly = true) },
                            enabled = isSharing && !isAnalyzing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("screen_translate_arabic_button")
                        ) {
                            Icon(Icons.Filled.Translate, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.screenTranslateArabicBtn)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.BENGALI -> "লাইভ স্ক্রিন গাইড (৭ সেকেন্ড অটো-রিফ্রেশ)"
                                    AppLanguage.ENGLISH -> "Live Screen Guide (7s auto-refresh)"
                                    AppLanguage.ARABIC -> "دليل الشاشة المباشر (كل ٧ ثوانٍ)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (liveGuideEnabled) "${liveCountdownSec}s" else ext.screenShareInactive,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (liveGuideEnabled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = liveGuideEnabled,
                            enabled = isSharing,
                            onCheckedChange = { viewModel.toggleLiveGuide(it) },
                            modifier = Modifier.testTag("screen_live_guide_switch")
                        )
                    }
                }
            }

            if (!analysisError.isNullOrBlank()) {
                item {
                    FuturisticCard {
                        Text(analysisError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (analysisOutput.isNotBlank()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ext.cameraResultTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            IconButton(onClick = { viewModel.speakAnalysisResult() }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = strings.speakNow)
                            }
                        }
                        Text(analysisOutput, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Optional Accessibility Assistive Service Section
            item {
                FuturisticCard(accentBorder = isAccessibilityConnected && !isEmergencyStopped) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(ext.screenAssistiveTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = when {
                                isEmergencyStopped -> strings.emergencyStopLabel
                                isAccessibilityConnected -> strings.activeSuffix
                                else -> ext.screenShareInactive
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isEmergencyStopped -> CrimsonError
                                isAccessibilityConnected -> EmeraldSuccess
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.actionEngine.openSystemSettings("accessibility", lang) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(ext.screenAccessibilityOpenBtn)
                        }
                        if (isEmergencyStopped) {
                            Button(
                                onClick = { viewModel.resetEmergencyStop() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.retry)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.inspectUiNodes() },
                                enabled = isAccessibilityConnected,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(ext.screenInspectNodesBtn)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.scrollScreen(scrollDown = false) },
                            enabled = isAccessibilityConnected && !isEmergencyStopped,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.screenScrollUpBtn)
                        }
                        OutlinedButton(
                            onClick = { viewModel.scrollScreen(scrollDown = true) },
                            enabled = isAccessibilityConnected && !isEmergencyStopped,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ext.screenScrollDownBtn)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = textEntryTarget,
                        onValueChange = { textEntryTarget = it },
                        label = { Text(ext.shortcutsTargetLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = textEntryBody,
                        onValueChange = { textEntryBody = it },
                        label = { Text(ext.shortcutsPayloadLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.requestTextEntryConfirmation(textEntryTarget, textEntryBody) },
                        enabled = isAccessibilityConnected && !isEmergencyStopped && textEntryBody.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.confirm)
                    }

                    if (!actionFeedback.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(actionFeedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            if (inspectedNodes.isNotEmpty()) {
                items(inspectedNodes.take(20)) { node ->
                    FuturisticCard(
                        onClick = {
                            if (node.isClickable) {
                                viewModel.requestClickConfirmation(node.label)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(node.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${node.className} • ${if (node.isClickable) "Clickable" else ""}${if (node.isEditable) " Editable" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (node.isClickable) {
                                Text("${strings.open} →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }

    when (val confirm = pendingConfirmation) {
        is PendingActionConfirmation.AccessibilityClickConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(confirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingNodeAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text(strings.cancel) }
                }
            )
        }
        is PendingActionConfirmation.AccessibilityTextEntryConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissPendingConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = { Text(confirm.explanationBn) },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingNodeAction() }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingConfirmation() }) { Text(strings.cancel) }
                }
            )
        }
        else -> Unit
    }
}
