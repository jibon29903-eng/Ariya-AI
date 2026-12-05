package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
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
import com.example.domain.PendingActionConfirmation
import com.example.domain.SuggestedActionType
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
            viewModel.speechManager.startListening(preferences.language) { spoken ->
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
            title = "মোবাইল কন্ট্রোল ও কমান্ড",
            subtitle = preferences.controlMode.labelBn,
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) },
                    modifier = Modifier.testTag("mobile_open_screen_intel")
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = "Screen Intelligence")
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
                        text = "কন্ট্রোল মোড নির্বাচন করুন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ControlMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.controlMode == mode,
                                onClick = { viewModel.setControlMode(mode) },
                                label = { Text(if (mode == ControlMode.BASIC) "Basic Mode" else "Advanced Mode") },
                                modifier = Modifier.testTag("mobile_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (preferences.controlMode == ControlMode.BASIC) {
                            "Basic Mode: নিরাপদভাবে অ্যাপ, সেটিংস, ক্যামেরা, কল ও হোয়াটসঅ্যাপ খোলে।"
                        } else {
                            "Advanced Mode: Basic + অনুমোদিত স্ক্রিন বিশ্লেষণ ও অ্যাক্সেসিবিলিটি সহায়ক অ্যাকশন।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Natural Bengali Command Router Input
            item {
                FuturisticCard {
                    Text(
                        text = "বাংলা ভয়েস/টেক্সট কমান্ড দিন",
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
                            placeholder = { Text("যেমন: হোয়াটসঅ্যাপ খোলো / আব্বুকে কল দাও") },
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
                                        viewModel.speechManager.startListening(preferences.language) { spoken ->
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
                                contentDescription = "Voice Command",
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
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run Command")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val samples = listOf(
                            "হোয়াটসঅ্যাপ খোলো",
                            "ওয়াইফাই সেটিংস খোলো",
                            "আব্বুকে কল দাও",
                            "রহিমকে হোয়াটসঅ্যাপে মেসেজ লিখো আমি আসছি",
                            "স্ক্রিনে কী আছে বলো"
                        )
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
                                        Text("Advanced Mode চালু")
                                    }
                                }
                                SuggestedActionType.OPEN_SCREEN_INTELLIGENCE -> {
                                    Button(onClick = { onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE) }) {
                                        Text("স্ক্রিন ইন্টেলিজেন্স")
                                    }
                                }
                                SuggestedActionType.OPEN_ACCESSIBILITY_SETTINGS -> {
                                    Button(onClick = { viewModel.openSystemSetting("accessibility") }) {
                                        Text("অ্যাক্সেসিবিলিটি সেটিংস")
                                    }
                                }
                                else -> {
                                    Button(onClick = { onNavigate(AriyaRoutes.PERMISSIONS_DASHBOARD) }) {
                                        Text("পারমিশন ড্যাশবোর্ড")
                                    }
                                }
                            }
                            TextButton(onClick = { viewModel.dismissBlockedNotice() }) {
                                Text("বন্ধ করুন")
                            }
                        }
                    }
                }
            }

            // Quick OS & App Shortcuts
            item {
                FuturisticCard {
                    Text("দ্রুত সিস্টেম ও অ্যাপ শর্টকাট", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                            OutlinedButton(onClick = { viewModel.openShortcutApp("youtube") }) {
                                Icon(Icons.Filled.Apps, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("YouTube")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openShortcutApp("camera") }) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Camera")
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
                            OutlinedButton(onClick = { viewModel.openShortcutApp("contacts") }) {
                                Icon(Icons.Filled.Contacts, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Contacts")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openSystemSetting("wifi") }) {
                                Icon(Icons.Filled.Settings, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Wi-Fi Settings")
                            }
                        }
                        item {
                            OutlinedButton(onClick = { viewModel.openSystemSetting("main") }) {
                                Icon(Icons.Filled.Settings, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Settings")
                            }
                        }
                    }
                }
            }

            // Call Assistant Section
            item {
                FuturisticCard {
                    Text("কল অ্যাসিস্ট্যান্ট (কনফার্মেশনসহ)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "কখনোই গোপনে কল করা হবে না — প্রতিটি কলের আগে নাম ও নম্বর দেখে নিশ্চিত করতে হবে।",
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
                        label = { Text("নাম বা ফোন নম্বর লিখুন (যেমন: আব্বু বা 017...)") },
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
                            Text("কন্টাক্ট বাছুন")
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
                            Text("কল প্রস্তুত করুন")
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
                    Text("হোয়াটসঅ্যাপ অ্যাসিস্ট্যান্ট", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "মেসেজ প্রস্তুত করে হোয়াটসঅ্যাপে খোলা হবে — পাঠানোর আগে আপনিই চূড়ান্ত অনুমোদন দেবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = waRecipientInput,
                        onValueChange = { waRecipientInput = it },
                        label = { Text("প্রাপকের নাম বা দেশ কোডসহ নম্বর (+880...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = waMessageInput,
                        onValueChange = { waMessageInput = it },
                        label = { Text("বার্তা লিখুন") },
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
                        Text("হোয়াটসঅ্যাপে মেসেজ প্রস্তুত করুন")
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
                        Text("ইনস্টল করা অ্যাপস (${installedApps.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { viewModel.refreshInstalledApps() }) { Text("রিফ্রেশ") }
                    }
                    OutlinedTextField(
                        value = appFilterQuery,
                        onValueChange = { appFilterQuery = it },
                        label = { Text("অ্যাপ খুঁজুন...") },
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
                        Text("খুলুন →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    when (val confirm = pendingConfirmation) {
        is PendingActionConfirmation.CallConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissConfirmation() },
                title = { Text("কল নিশ্চিত করুন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(confirm.summaryBn)
                        confirm.candidate?.let {
                            Text("${it.name} • ${it.phoneNumber}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        }
                        OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) {
                            Text("কন্টাক্ট থেকে বদলান")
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
                    ) { Text("কল করুন") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { viewModel.confirmPendingAction(useDirectCall = false) }) {
                            Text("ডায়ালার")
                        }
                        TextButton(onClick = { viewModel.dismissConfirmation() }) {
                            Text("বাতিল")
                        }
                    }
                }
            )
        }
        is PendingActionConfirmation.WhatsAppConfirmation -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissConfirmation() },
                title = { Text("হোয়াটসঅ্যাপ নিশ্চিত করুন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("প্রাপক: ${confirm.candidate?.name ?: confirm.targetQuery.ifBlank { "হোয়াটসঅ্যাপে বাছবেন" }}")
                        Text("বার্তা: \"${confirm.messageBody}\"")
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.confirmPendingAction() }) { Text("হোয়াটসঅ্যাপ খুলুন") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissConfirmation() }) { Text("বাতিল") }
                }
            )
        }
        else -> Unit
    }
}
