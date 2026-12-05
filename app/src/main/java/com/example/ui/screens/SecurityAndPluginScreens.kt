package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.model.AriyaPluginSpec
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.SecurityPluginViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityScreen(
    preferences: UserPreferences,
    viewModel: SecurityPluginViewModel,
    onToggleSensitiveGuard: (Boolean) -> Unit,
    onOpenPermissionsDashboard: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val securityLogs by viewModel.securityLogs.collectAsStateWithLifecycle()

    val hasMicPermission = ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
    val hasCameraPermission = ContextCompat.checkSelfPermission(
        context, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    var pendingWipeAction by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinDraft by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = "সিকিউরিটি ও প্রাইভেসি",
            subtitle = "নিরাপদ লোকাল স্টোরেজ ও পারমিশন নিয়ন্ত্রণ",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!banner.isNullOrBlank()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(banner.orEmpty(), color = EmeraldSuccess, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.dismissBanner() }) { Text("OK") }
                        }
                    }
                }
            }

            item {
                FuturisticCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldSuccess)
                        Column {
                            Text("নিরাপত্তা অবস্থা: সুরক্ষিত", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (viewModel.isKeystoreReady)
                                    "Android KeyStore (AES-256-GCM) প্রস্তুত • কোনো API Key বা গোপন তথ্য ক্লায়েন্ট কোডে নেই"
                                else
                                    "লোকাল এনক্রিপশন ও App Check সুরক্ষা সক্রিয়",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sensitive Data Guard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "পাসওয়ার্ড, পিন, OTP, কার্ড বা API Key মেমোরিতে সংরক্ষণ ব্লক করে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.sensitiveDataGuardEnabled,
                            onCheckedChange = onToggleSensitiveGuard,
                            modifier = Modifier.testTag("security_sensitive_guard_switch")
                        )
                    }
                }
            }

            item {
                FuturisticCard {
                    Text("পারমিশন স্বচ্ছতা (Least-Privilege)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionAuditRow(
                        name = "মাইক্রোফোন (RECORD_AUDIO)",
                        granted = hasMicPermission,
                        reason = "শুধুমাত্র ভয়েস বাটন চাপলে কথা শোনার জন্য; ব্যাকগ্রাউন্ডে কখনোই রেকর্ড হয় না।"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionAuditRow(
                        name = "ক্যামেরা (CAMERA)",
                        granted = hasCameraPermission,
                        reason = "শুধুমাত্র ক্যামেরা AI-তে ছবি তোলার সময় ব্যবহৃত হয়; গ্যালারি থেকে ছবি নিতে কোনো অনুমতি লাগে না।"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenPermissionsDashboard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_open_perm_dashboard")
                    ) {
                        Text("সব ৮টি পারমিশন ড্যাশবোর্ড ও ইমার্জেন্সি স্টপ খুলুন")
                    }
                }
            }

            // Optional App Lock (Hashed PIN in SecureVault, never in Memory)
            item {
                FuturisticCard(accentBorder = preferences.appLockEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অ্যাপ লক পিন (ঐচ্ছিক)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "অ্যাপ খোলার সময় ৪+ সংখ্যার পিন চাইবে (SHA-256 হ্যাশড ও KeyStore-এ সুরক্ষিত; মেমোরিতে সংরক্ষিত হয় না)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.appLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    pinDraft = ""
                                    showPinDialog = true
                                } else {
                                    viewModel.disableAppLock()
                                }
                            },
                            modifier = Modifier.testTag("security_app_lock_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            pinDraft = ""
                            showPinDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_set_pin_button")
                    ) {
                        Text(if (viewModel.hasAppLockPin()) "অ্যাপ লক পিন পরিবর্তন করুন" else "৪ সংখ্যার অ্যাপ লক পিন সেট করুন")
                    }
                }
            }

            // Security & Error Audit Logs
            item {
                FuturisticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("অডিট ও ত্রুটি লগ (${securityLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        if (securityLogs.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel.clearSecurityLogs() },
                                modifier = Modifier.testTag("security_clear_logs_button")
                            ) {
                                Text("লগ মুছুন")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (securityLogs.isEmpty()) {
                        Text(
                            text = "এখনো কোনো নিরাপত্তা বা ত্রুটির লগ নেই।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                        securityLogs.take(12).forEach { entry ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "[${entry.category}] ${entry.titleBn} • ${fmt.format(Date(entry.timestamp))}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (entry.category == "ERROR") CrimsonError else MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = entry.detailBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                FuturisticCard {
                    Text("ডেটা মুছে ফেলার নিয়ন্ত্রণ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { pendingWipeAction = "CHAT" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_wipe_chat_button")
                    ) {
                        Text("সব চ্যাট হিস্ট্রি মুছুন")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { pendingWipeAction = "MEMORY" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_wipe_memory_button")
                    ) {
                        Text("সব সংরক্ষিত মেমোরি মুছুন")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { pendingWipeAction = "ALL" },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_wipe_all_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সম্পূর্ণ লোকাল ডেটা রিসেট করুন")
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("অ্যাপ লক পিন সেট করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("কমপক্ষে ৪ সংখ্যার (0-9) পিন দিন। এটি এনক্রিপ্টেড হ্যাশ হিসেবে নিরাপদে থাকবে।")
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { input -> pinDraft = input.filter { it.isDigit() }.take(8) },
                        label = { Text("নতুন পিন") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.testTag("security_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pinDraft.length >= 4,
                    onClick = {
                        if (viewModel.enableAppLockWithPin(pinDraft)) {
                            showPinDialog = false
                            pinDraft = ""
                        }
                    }
                ) {
                    Text("সংরক্ষণ ও চালু")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("বাতিল") }
            }
        )
    }

    if (pendingWipeAction != null) {
        AlertDialog(
            onDismissRequest = { pendingWipeAction = null },
            title = { Text("নিশ্চিত করুন") },
            text = {
                Text(
                    when (pendingWipeAction) {
                        "CHAT" -> "আপনার সমস্ত কথোপকথনের ইতিহাস মুছে যাবে।"
                        "MEMORY" -> "আপনার সংরক্ষিত সব মেমোরি মুছে যাবে।"
                        else -> "অ্যাপের চ্যাট, মেমোরি, টাস্ক, খরচ, ট্রেডিং অনুশীলন এবং সেটিংস সম্পূর্ণভাবে মুছে যাবে।"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    when (pendingWipeAction) {
                        "CHAT" -> viewModel.clearAllChatHistory()
                        "MEMORY" -> viewModel.clearAllMemories()
                        "ALL" -> viewModel.wipeAllLocalData()
                    }
                    pendingWipeAction = null
                }) { Text("নিশ্চিত, মুছুন") }
            },
            dismissButton = {
                TextButton(onClick = { pendingWipeAction = null }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
private fun PermissionAuditRow(name: String, granted: Boolean, reason: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (granted) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (granted) "অনুমোদিত" else "অনুমতি দেওয়া হয়নি",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PluginsScreen(
    viewModel: SecurityPluginViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pluginStates by viewModel.pluginStates.collectAsStateWithLifecycle()
    val stateMap = pluginStates.associateBy { it.pluginId }
    var pendingApprovalSpec by remember { mutableStateOf<AriyaPluginSpec?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = "প্লাগইন স্টোর ও মডিউল",
            subtitle = "নিরাপদ মডিউল নিয়ন্ত্রণ • কোনো অবিশ্বস্ত কোড চলে না",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FuturisticCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = "প্রতিটি প্লাগইন তার প্রয়োজনীয় অনুমতি স্পষ্টভাবে ঘোষণা করে। সংবেদনশীল সক্ষমতা চালু করার আগে আপনার স্পষ্ট সম্মতি প্রয়োজন হয়।",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            items(viewModel.catalog, key = { it.moduleId.id }) { spec ->
                val state = stateMap[spec.moduleId.id]
                val isEnabled = state?.isEnabled ?: true
                val needsApproval = spec.moduleId.requiresSensitivePermission != null &&
                    (state?.permissionApproved != true)

                FuturisticCard(accentBorder = isEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = moduleIcon(spec.moduleId),
                                contentDescription = spec.moduleId.titleEn,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "${spec.moduleId.titleBn} (${spec.moduleId.titleEn})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = spec.capabilitySummaryBn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "ঘোষিত অনুমতি: ${spec.declaredPermissions.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Switch(
                            checked = isEnabled,
                            enabled = !spec.isCoreAlwaysOn,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable && needsApproval) {
                                    pendingApprovalSpec = spec
                                } else {
                                    viewModel.togglePlugin(
                                        spec = spec,
                                        enable = wantEnable,
                                        permissionApproved = state?.permissionApproved ?: true
                                    )
                                }
                            },
                            modifier = Modifier.testTag("plugin_switch_${spec.moduleId.id}")
                        )
                    }
                }
            }
        }
    }

    val specToApprove = pendingApprovalSpec
    if (specToApprove != null) {
        AlertDialog(
            onDismissRequest = { pendingApprovalSpec = null },
            icon = { Icon(Icons.Filled.Extension, contentDescription = null) },
            title = { Text("${specToApprove.moduleId.titleBn} চালু করবেন?") },
            text = {
                Text(
                    "এই প্লাগইনটি ${specToApprove.declaredPermissions.joinToString(", ")} সক্ষমতা ব্যবহার করে: ${specToApprove.capabilitySummaryBn}। আপনি কি অনুমোদন দিচ্ছেন?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.togglePlugin(specToApprove, enable = true, permissionApproved = true)
                    pendingApprovalSpec = null
                }) {
                    Text("অনুমোদন ও চালু")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingApprovalSpec = null }) { Text("বাতিল") }
            }
        )
    }
}
