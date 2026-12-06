package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.domain.PendingActionConfirmation
import com.example.domain.SuggestedActionType
import com.example.model.AppLanguage
import com.example.model.ControlMode
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.MobileControlViewModel

@Composable
fun MobileControlScreen(
    preferences: UserPreferences,
    viewModel: MobileControlViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val lastIntent by viewModel.lastIntent.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val blockedNotice by viewModel.blockedNotice.collectAsStateWithLifecycle()
    val pendingRoute by viewModel.pendingRoute.collectAsStateWithLifecycle()
    val contactSearchResults by viewModel.contactSearchResults.collectAsStateWithLifecycle()
    val selectedContact by viewModel.selectedContact.collectAsStateWithLifecycle()
    val isListening by viewModel.speechManager.isListening.collectAsStateWithLifecycle()

    var commandInput by remember { mutableStateOf("") }
    var callTargetInput by remember { mutableStateOf("") }
    var waRecipientInput by remember { mutableStateOf("") }
    var waMessageInput by remember { mutableStateOf("") }
    var appFilterQuery by remember { mutableStateOf("") }

    LaunchedEffect(pendingRoute) {
        val route = pendingRoute
        if (route != null) {
            viewModel.consumePendingRoute()
            onNavigate(route)
        }
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri != null) {
            viewModel.selectContactFromUri(uri)
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && callTargetInput.isNotBlank()) {
            viewModel.searchContacts(callTargetInput)
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.confirmPendingAction(useDirectCall = granted)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.speechManager.startListening(preferences.aiResponseLanguage) { spoken ->
                commandInput = spoken
                viewModel.executeNaturalCommand(spoken)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.mobileControlTitle,
            subtitle = preferences.controlMode.label(lang),
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) },
                    modifier = Modifier.testTag("mobile_open_screen_intel")
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = strings.tileScreenControl)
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
            // Dual Control Mode Selector
            item {
                FuturisticCard(accentBorder = true) {
                    Text(
                        text = ext.mobileModeTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ControlMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.controlMode == mode,
                                onClick = { viewModel.setControlMode(mode) },
                                label = { Text(mode.label(lang)) },
                                modifier = Modifier.testTag("mobile_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (preferences.controlMode == ControlMode.BASIC) {
                            when (lang) {
                                AppLanguage.BENGALI -> "Basic Mode: নিরাপদভাবে অ্যাপ, সেটিংস, ক্যামেরা, কল ও হোয়াটসঅ্যাপ খোলে।"
                                AppLanguage.ENGLISH -> "Basic Mode: Safely launches apps, settings, camera, calls, and WhatsApp."
                                AppLanguage.ARABIC -> "الوضع الأساسي: يفتح التطبيقات والإعدادات والكاميرا والمكالمات بأمان."
                            }
                        } else {
                            when (lang) {
                                AppLanguage.BENGALI -> "Advanced Mode: Basic + অনুমোদিত স্ক্রিন বিশ্লেষণ ও অ্যাক্সেসিবিলিটি সহায়ক অ্যাকশন।"
                                AppLanguage.ENGLISH -> "Advanced Mode: Basic + consented screen vision & assistive accessibility actions."
                                AppLanguage.ARABIC -> "الوضع المتقدم: تحليل الشاشة بموافقتك وإجراءات إمكانية الوصول المساعدة."
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Natural Command Router Input
            item {
                FuturisticCard {
                    Text(
                        text = when (lang) {
                            AppLanguage.BENGALI -> "ভয়েস বা টেক্সট কমান্ড দিন"
                            AppLanguage.ENGLISH -> "Run Voice or Text Command"
                            AppLanguage.ARABIC -> "نفّذ أمرًا صوتيًا أو نصيًا"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = commandInput,
                            onValueChange = { commandInput = it },
                            placeholder = { Text(strings.askAriyaHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mobile_command_input")
                        )
                        IconButton(
                            onClick = {
                                if (isListening) {
                                    viewModel.speechManager.stopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.speechManager.startListening(preferences.aiResponseLanguage) { spoken ->
                                            commandInput = spoken
                                            viewModel.executeNaturalCommand(spoken)
                                        }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mobile_command_mic")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = strings.speakNow,
                                tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.executeNaturalCommand(commandInput) },
                            enabled = commandInput.isNotBlank() && !isProcessing,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mobile_command_send")
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.runAction)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val samples = when (lang) {
                            AppLanguage.BENGALI -> listOf(
                                "হোয়াটসঅ্যাপ খোলো",
                                "ফেসবুক খোলো",
                                "ওয়াইফাই সেটিংস খোলো",
                                "স্ক্রিনে কী আছে বলো"
                            )
                            AppLanguage.ENGLISH -> listOf(
                                "Open WhatsApp",
                                "Open Facebook",
                                "Open WiFi settings",
                                "Analyze screen"
                            )
                            AppLanguage.ARABIC -> listOf(
                                "افتح واتساب",
                                "افتح فيسبوك",
                                "افتح إعدادات واي فاي",
                                "اشرح الشاشة"
                            )
                        }
                        items(samples) { sample ->
                            AssistChip(
                                onClick = {
                                    commandInput = sample
                                    viewModel.executeNaturalCommand(sample)
                                },
                                label = { Text(sample) }
                            )
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${lastIntent?.let { "[${it.intentType.name}] " }.orEmpty()}${statusMessage.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSuccess
                        )
                    }
                }
            }

            blockedNotice?.let { notice ->
                item {
                    FuturisticCard(accentBorder = true) {
                        Text(notice.titleBn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(notice.messageBn, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (notice.suggestedAction) {
                                SuggestedActionType.SWITCH_TO_ADVANCED_MODE -> {
                                    Button(onClick = { viewModel.setControlMode(ControlMode.ADVANCED) }) {
                                        Text(ControlMode.ADVANCED.label(lang))
                                    }
                                }
                                SuggestedActionType.OPEN_SCREEN_INTELLIGENCE -> {
                                    Button(onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) }) {
                                        Text(strings.tileScreenControl)
                                    }
                                }
                                SuggestedActionType.OPEN_ACCESSIBILITY_SETTINGS -> {
                                    Button(onClick = { viewModel.openSystemSetting("accessibility") }) {
                                        Text(ext.screenAccessibilityOpenBtn)
                                    }
                                }
                                else -> {
                                    Button(onClick = { onNavigate(AriyaRoutes.PERMISSIONS_DASHBOARD) }) {
                                        Text(strings.voiceGoToPermissions)
                                    }
                                }
                            }
                            TextButton(onClick = { viewModel.dismissBlockedNotice() }) {
                                Text(strings.close)
                            }
                        }
                    }
                }
            }

            // Quick OS & Social App Shortcuts
            item {
                FuturisticCard {
                    Text(ext.mobileQuickSettingsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            OutlinedButton(onClick = { viewModel.openShortcutApp("whatsapp") }) {
                                Icon(Icons.Filled.Chat, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("WhatsApp")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openShortcutApp("facebook") }) {
                                Icon(Icons.Filled.Public, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Facebook")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openShortcutApp("instagram") }) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Instagram")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openShortcutApp("youtube") }) {
                                Icon(Icons.Filled.Apps, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("YouTube")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openShortcutApp("gallery") }) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gallery")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openSystemSetting("wifi") }) {
                                Icon(Icons.Filled.Settings, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Wi-Fi")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openSystemSetting("main") }) {
                                Icon(Icons.Filled.Settings, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.navSettings)
                            }
                        }
                    }
                }
            }

            // Call Assistant Section
            item {
                FuturisticCard {
                    Text(ext.mobileContactsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = ext.mobileSmsEmailNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = callTargetInput,
                        onValueChange = {
                            callTargetInput = it
                            if (viewModel.actionEngine.hasContactsPermission()) {
                                viewModel.searchContacts(it)
                            }
                        },
                        label = {
                            Text(
                                when (lang) {
                                    AppLanguage.BENGALI -> "নাম বা ফোন নম্বর লিখুন"
                                    AppLanguage.ENGLISH -> "Contact name or phone number"
                                    AppLanguage.ARABIC -> "اسم جهة الاتصال أو الرقم"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mobile_call_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (viewModel.actionEngine.hasContactsPermission()) {
                                    contactPickerLauncher.launch(null)
                                } else {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.Contacts, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(ext.mobileContactsPermissionBtn)
                        }
                        Button(
                            onClick = {
                                viewModel.requestCallConfirmation(selectedContact, callTargetInput)
                            },
                            enabled = selectedContact != null || callTargetInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("mobile_call_prepare_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.confirm)
                        }
                    }

                    if (contactSearchResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(contactSearchResults) { contact ->
                                FilterChip(
                                    selected = selectedContact?.phoneNumber == contact.phoneNumber,
                                    onClick = {
                                        viewModel.selectContact(contact)
                                        callTargetInput = contact.name
                                    },
                                    label = { Text("${contact.name} (${contact.phoneNumber})") }
                                )
                            }
                        }
                    }
                }
            }

            // WhatsApp Assistant Section
            item {
                FuturisticCard {
                    Text("WhatsApp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = waRecipientInput,
                        onValueChange = { waRecipientInput = it },
                        label = {
                            Text(
                                when (lang) {
                                    AppLanguage.BENGALI -> "প্রাপকের নাম বা নম্বর (+880...)"
                                    AppLanguage.ENGLISH -> "Recipient name or number (+1 / +880...)"
                                    AppLanguage.ARABIC -> "اسم المستلم أو الرقم"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = waMessageInput,
                        onValueChange = { waMessageInput = it },
                        label = {
                            Text(
                                when (lang) {
                                    AppLanguage.BENGALI -> "বার্তা লিখুন"
                                    AppLanguage.ENGLISH -> "Message text"
                                    AppLanguage.ARABIC -> "نص الرسالة"
                                }
                            )
                        },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val candidate = selectedContact?.takeIf {
                                waRecipientInput.isBlank() || it.name.contains(waRecipientInput, ignoreCase = true)
                            } ?: waRecipientInput.trim().takeIf { it.replace(Regex("[^0-9+]"), "").length >= 6 }?.let {
                                com.example.model.ContactCandidate(waRecipientInput.trim(), it)
                            }
                            viewModel.requestWhatsAppConfirmation(candidate, waRecipientInput, waMessageInput)
                        },
                        enabled = waMessageInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("mobile_whatsapp_prepare_button")
                    ) {
                        Icon(Icons.Filled.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(ext.workflowPrepareAppBtn)
                    }
                }
            }

            // Installed Apps Browser
            item {
                FuturisticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${ext.mobileInstalledAppsTitle} (${installedApps.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { viewModel.refreshInstalledApps() }) { Text(strings.retry) }
                    }
                    OutlinedTextField(
                        value = appFilterQuery,
                        onValueChange = { appFilterQuery = it },
                        label = { Text(ext.mobileAppSearchHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val filteredApps = installedApps.filter {
                appFilterQuery.isBlank() || it.label.contains(appFilterQuery, ignoreCase = true)
            }.take(24)

            items(filteredApps, key = { it.packageName }) { app ->
                FuturisticCard(onClick = { viewModel.launchInstalledApp(app) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${strings.open} →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    when (val confirm = pendingConfirmation) {
        is PendingActionConfirmation.CallConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(confirm.summaryBn)
                        confirm.candidate?.let {
                            Text("${it.name} • ${it.phoneNumber}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        }
                        OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Text(ext.mobileContactsPermissionBtn)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !confirm.candidate?.phoneNumber.isNullOrBlank(),
                        onClick = {
                            if (viewModel.actionEngine.hasCallPhonePermission()) {
                                viewModel.confirmPendingAction(useDirectCall = true)
                            } else {
                                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                            }
                        }
                    ) { Text(strings.confirm) }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { viewModel.confirmPendingAction(useDirectCall = false) }) {
                            Text("Dialer")
                        }
                        TextButton(onClick = { viewModel.dismissConfirmation() }) {
                            Text(strings.cancel)
                        }
                    }
                }
            )
        }
        is PendingActionConfirmation.WhatsAppConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissConfirmation() },
                title = { Text(strings.voiceConfirmDialogTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${confirm.candidate?.name ?: confirm.targetQuery}")
                        Text("\"${confirm.messageBody}\"")
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text(strings.open) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissConfirmation() }) { Text(strings.cancel) }
                }
            )
        }
        else -> Unit
    }
}
