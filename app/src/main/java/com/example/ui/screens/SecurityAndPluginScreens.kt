package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.AriyaPluginSpec
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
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
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)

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
            title = strings.securityTitle,
            subtitle = loc("নিরাপদ লোকাল স্টোরেজ ও পারমিশন নিয়ন্ত্রণ", "Encrypted local storage & privacy controls", "التخزين الآمن والتحكم بالخصوصية"),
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
                            TextButton(onClick = { viewModel.dismissBanner() }) { Text(strings.confirm) }
                        }
                    }
                }
            }

            item {
                FuturisticCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldSuccess)
                        Column {
                            Text(
                                loc("নিরাপত্তা অবস্থা: সুরক্ষিত", "Security Status: Protected", "حالة الأمان: محمي"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (viewModel.isKeystoreReady) {
                                    loc(
                                        "Android KeyStore (AES-256-GCM) প্রস্তুত • কোনো API Key বা গোপন তথ্য ক্লায়েন্ট কোডে নেই",
                                        "Android KeyStore (AES-256-GCM) ready • Zero hardcoded secrets",
                                        "Android KeyStore (AES-256-GCM) جاهز • لا توجد مفاتيح سرية مضمنة"
                                    )
                                } else {
                                    loc(
                                        "লোকাল এনক্রিপশন ও App Check সুরক্ষা সক্রিয়",
                                        "Local encryption & App Check protection active",
                                        "التشفير المحلي وحماية App Check نشطة"
                                    )
                                },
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
                                text = loc(
                                    "পাসওয়ার্ড, পিন, OTP, কার্ড বা API Key মেমোরিতে সংরক্ষণ ব্লক করে",
                                    "Blocks passwords, PINs, OTPs, card numbers, and API keys from Memory",
                                    "يمنع حفظ كلمات المرور أو OTP أو البطاقات في الذاكرة"
                                ),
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
                    Text(
                        loc("পারমিশন স্বচ্ছতা (Least-Privilege)", "Permission Transparency (Least-Privilege)", "شفافية الأذونات"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionAuditRow(
                        language = lang,
                        name = loc("মাইক্রোফোন (RECORD_AUDIO)", "Microphone (RECORD_AUDIO)", "الميكروفون (RECORD_AUDIO)"),
                        granted = hasMicPermission,
                        reason = loc(
                            "ভয়েস ইনপুট বা আপনার চালু করা ওয়েক ওয়ার্ডের জন্য ব্যবহৃত হয়; কোনো গোপন রেকর্ডিং হয় না।",
                            "Used only for voice input or user-enabled wake word; never records silently.",
                            "يُستخدم للأوامر الصوتية أو كلمة التنبيه بموافقتك فقط."
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionAuditRow(
                        language = lang,
                        name = loc("ক্যামেরা (CAMERA)", "Camera (CAMERA)", "الكاميرا (CAMERA)"),
                        granted = hasCameraPermission,
                        reason = loc(
                            "শুধুমাত্র ক্যামেরা AI-তে ব্যবহৃত হয়; গ্যালারি থেকে ছবি নিতে কোনো অনুমতি লাগে না।",
                            "Used only inside Camera AI; picking gallery media uses zero-permission Photo Picker.",
                            "تُستخدم فقط داخل كاميرا الرؤية الذكية؛ المعرض لا يتطلب إذنًا."
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenPermissionsDashboard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_open_perm_dashboard")
                    ) {
                        Text(strings.permissionsTitle)
                    }
                }
            }

            // Optional App Lock
            item {
                FuturisticCard(accentBorder = preferences.appLockEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ext.securityPinTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = loc(
                                    "অ্যাপ খোলার সময় ৪+ সংখ্যার পিন চাইবে (SHA-256 হ্যাশড ও KeyStore-এ সুরক্ষিত)",
                                    "Requires a 4+ digit PIN on launch (SHA-256 hashed in Android KeyStore)",
                                    "يتطلب رمز PIN من 4 أرقام عند الفتح (مشفر في KeyStore)"
                                ),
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
                        Text(
                            if (viewModel.hasAppLockPin()) {
                                loc("অ্যাপ লক পিন পরিবর্তন করুন", "Change App Lock PIN", "تغيير رمز PIN")
                            } else {
                                loc("৪ সংখ্যার অ্যাপ লক পিন সেট করুন", "Set 4-Digit App Lock PIN", "تعيين رمز PIN")
                            }
                        )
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
                            Text("${ext.securityLogsTitle} (${securityLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        if (securityLogs.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel.clearSecurityLogs() },
                                modifier = Modifier.testTag("security_clear_logs_button")
                            ) {
                                Text(strings.clearChat)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (securityLogs.isEmpty()) {
                        Text(
                            text = loc("এখনো কোনো নিরাপত্তা বা ত্রুটির লগ নেই।", "No security or error logs recorded yet.", "لا توجد سجلات أمان أو أخطاء بعد."),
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
                    Text(ext.securityWipeTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { pendingWipeAction = "CHAT" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_wipe_chat_button")
                    ) {
                        Text(loc("সব চ্যাট হিস্ট্রি মুছুন", "Delete All Chat History", "حذف كل سجل الدردشة"))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { pendingWipeAction = "MEMORY" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_wipe_memory_button")
                    ) {
                        Text(ext.memoryClearAllBtn)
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
                        Text(ext.securityWipeTitle)
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(ext.securityPinTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(loc("কমপক্ষে ৪ সংখ্যার (0-9) পিন দিন। এটি এনক্রিপ্টেড হ্যাশ হিসেবে নিরাপদে থাকবে।", "Enter at least a 4-digit PIN (0-9). Stored safely as an encrypted hash.", "أدخل رمز PIN من 4 أرقام على الأقل (يُحفظ مشفرًا)."))
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { input -> pinDraft = input.filter { it.isDigit() }.take(8) },
                        label = { Text(strings.lockEnterPinLabel) },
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
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (pendingWipeAction != null) {
        AlertDialog(
            onDismissRequest = { pendingWipeAction = null },
            title = { Text(strings.confirm) },
            text = {
                Text(
                    when (pendingWipeAction) {
                        "CHAT" -> loc("আপনার সমস্ত কথোপকথনের ইতিহাস মুছে যাবে।", "All conversation history will be permanently deleted.", "سيتم حذف جميع المحادثات نهائيًا.")
                        "MEMORY" -> loc("আপনার সংরক্ষিত সব মেমোরি মুছে যাবে।", "All saved memories will be deleted.", "سيتم حذف جميع الذكريات المحفوظة.")
                        else -> loc("অ্যাপের চ্যাট, মেমোরি, টাস্ক, খরচ এবং সেটিংস রিসেট হবে।", "All chats, memories, tasks, expenses, and settings will be reset.", "سيتم مسح جميع الدردشات والذكريات والمهام والإعدادات.")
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
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingWipeAction = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun PermissionAuditRow(language: AppLanguage, name: String, granted: Boolean, reason: String) {
    val grantedText = when (language) {
        AppLanguage.BENGALI -> "অনুমোদিত"
        AppLanguage.ENGLISH -> "Granted"
        AppLanguage.ARABIC -> "ممنوح"
    }
    val deniedText = when (language) {
        AppLanguage.BENGALI -> "অনুমতি দেওয়া হয়নি"
        AppLanguage.ENGLISH -> "Not Granted"
        AppLanguage.ARABIC -> "غير ممنوح"
    }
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
                    text = if (granted) grantedText else deniedText,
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
    preferences: UserPreferences,
    viewModel: SecurityPluginViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val pluginStates by viewModel.pluginStates.collectAsStateWithLifecycle()
    val stateMap = pluginStates.associateBy { it.pluginId }
    var pendingApprovalSpec by remember { mutableStateOf<AriyaPluginSpec?>(null) }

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
            title = strings.pluginsTitle,
            subtitle = loc("নিরাপদ মডিউল নিয়ন্ত্রণ • কোনো অবিশ্বস্ত কোড চলে না", "Safe module controls • No untrusted code execution", "تحكم آمن بالوحدات • بدون تنفيذ أكواد خارجية"),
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
                            text = loc(
                                "প্রতিটি প্লাগইন তার প্রয়োজনীয় অনুমতি স্পষ্টভাবে ঘোষণা করে। সংবেদনশীল সক্ষমতা চালু করার আগে আপনার স্পষ্ট সম্মতি প্রয়োজন হয়।",
                                "Each module declares its required permissions clearly. Sensitive capabilities require explicit approval.",
                                "كل وحدة توضح أذوناتها المطلوبة بشفافية وتحتاج موافقتك الصريحة."
                            ),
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
                                contentDescription = spec.moduleId.title(lang),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = spec.moduleId.title(lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = spec.summary(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${loc("ঘোষিত অনুমতি", "Permissions", "الأذونات")}: ${spec.declaredPermissions.joinToString(", ")}",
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
            title = { Text(specToApprove.moduleId.title(lang)) },
            text = {
                Text("${specToApprove.declaredPermissions.joinToString(", ")}: ${specToApprove.summary(lang)}")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.togglePlugin(specToApprove, enable = true, permissionApproved = true)
                    pendingApprovalSpec = null
                }) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingApprovalSpec = null }) { Text(strings.cancel) }
            }
        )
    }
}
