package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.domain.AndroidActionEngine
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaScreenCaptureService
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess

@Composable
fun PermissionsDashboardScreen(
    preferences: UserPreferences,
    actionEngine: AndroidActionEngine,
    onToggleFeature: (String, Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onEmergencyStopAll: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var permissionRefreshTick by remember { mutableIntStateOf(0) }

    val isSharing by AriyaScreenCaptureService.isSharing.collectAsStateWithLifecycle()
    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()
    val isAccessibilityConnected by AriyaAccessibilityService.isServiceConnected.collectAsStateWithLifecycle()
    val isEmergencyStopped by AriyaAccessibilityService.isEmergencyStopped.collectAsStateWithLifecycle()

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        permissionRefreshTick++
    }

    fun isGranted(permission: String): Boolean {
        permissionRefreshTick.let {}
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    val micGranted = isGranted(Manifest.permission.RECORD_AUDIO)
    val cameraGranted = isGranted(Manifest.permission.CAMERA)
    val contactsGranted = isGranted(Manifest.permission.READ_CONTACTS)
    val phoneGranted = isGranted(Manifest.permission.CALL_PHONE)
    val overlayGranted = Settings.canDrawOverlays(context)
    val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        isGranted(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = "পারমিশন ড্যাশবোর্ড",
            subtitle = "সকল অনুমতি, স্ট্যাটাস, নিয়ন্ত্রণ ও জরুরি স্টপ",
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
                        text = "স্বচ্ছতা ও সম্পূর্ণ নিয়ন্ত্রণ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "এখানে প্রতিটি অনুমতির কারণ, বর্তমান অবস্থা ও ফিচার বন্ধ করার সুইচ রয়েছে। জরুরি অবস্থায় নিচের লাল বোতামে সব সক্রিয় কন্ট্রোল একসাথে বন্ধ হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onEmergencyStopAll,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("permissions_emergency_stop_button")
                    ) {
                        Icon(Icons.Filled.Emergency, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("জরুরি স্টপ (স্ক্রিন, ভয়েস ও অটোমেশন বন্ধ)")
                    }
                }
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.Mic,
                    title = "১. মাইক্রোফোন (Microphone)",
                    explanationBn = "ভয়েস বাটন চাপলে আপনার বাংলা, ইংরেজি বা আরবি কথা ও কমান্ড শোনার জন্য। ব্যাকগ্রাউন্ডে কখনোই চলে না।",
                    statusLabel = if (micGranted) "অনুমোদিত" else "অনুমতি দেওয়া হয়নি",
                    isActive = micGranted && preferences.micFeatureEnabled,
                    featureEnabled = preferences.micFeatureEnabled,
                    onToggleFeature = { onToggleFeature("mic", it) },
                    actionLabel = if (micGranted) "সিস্টেম সেটিংস" else "অনুমতি দিন",
                    onActionClick = {
                        if (micGranted) actionEngine.openSystemSettings("main")
                        else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    testTagPrefix = "perm_mic"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.CameraAlt,
                    title = "২. ক্যামেরা (Camera)",
                    explanationBn = "ক্যামেরা AI-তে সরাসরি ছবি তুলে বাংলায় ব্যাখ্যা বা আরবি অনুবাদ জানার জন্য।",
                    statusLabel = if (cameraGranted) "অনুমোদিত" else "অনুমতি দেওয়া হয়নি",
                    isActive = cameraGranted && preferences.cameraFeatureEnabled,
                    featureEnabled = preferences.cameraFeatureEnabled,
                    onToggleFeature = { onToggleFeature("camera", it) },
                    actionLabel = if (cameraGranted) "ক্যামেরা AI খুলুন" else "অনুমতি দিন",
                    onActionClick = {
                        if (cameraGranted) onNavigate(AriyaRoutes.CAMERA_AI)
                        else permLauncher.launch(Manifest.permission.CAMERA)
                    },
                    testTagPrefix = "perm_camera"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.Contacts,
                    title = "৩. কন্টাক্টস (Contacts)",
                    explanationBn = "যেমন 'আব্বুকে কল দাও' বললে নাম ও নম্বর খুঁজে আপনার সামনে দেখিয়ে নিশ্চিত করার জন্য।",
                    statusLabel = if (contactsGranted) "অনুমোদিত" else "অনুমতি দেওয়া হয়নি",
                    isActive = contactsGranted && preferences.contactsFeatureEnabled,
                    featureEnabled = preferences.contactsFeatureEnabled,
                    onToggleFeature = { onToggleFeature("contacts", it) },
                    actionLabel = if (contactsGranted) "মোবাইল কন্ট্রোল" else "অনুমতি দিন",
                    onActionClick = {
                        if (contactsGranted) onNavigate(AriyaRoutes.MOBILE_CONTROL)
                        else permLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    testTagPrefix = "perm_contacts"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.Call,
                    title = "৪. ফোন কল (Phone Call)",
                    explanationBn = "আপনার স্পষ্ট কনফার্মেশনের পর সরাসরি কল শুরু করার জন্য (নিরাপত্তার জন্য কনফার্মেশন ছাড়া কল হয় না)।",
                    statusLabel = if (phoneGranted) "অনুমোদিত" else "ডায়ালার মোড (অনুমতি নেই)",
                    isActive = phoneGranted && preferences.phoneFeatureEnabled,
                    featureEnabled = preferences.phoneFeatureEnabled,
                    onToggleFeature = { onToggleFeature("phone", it) },
                    actionLabel = if (phoneGranted) "কল অ্যাসিস্ট্যান্ট" else "অনুমতি দিন",
                    onActionClick = {
                        if (phoneGranted) onNavigate(AriyaRoutes.MOBILE_CONTROL)
                        else permLauncher.launch(Manifest.permission.CALL_PHONE)
                    },
                    testTagPrefix = "perm_phone"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.Notifications,
                    title = "৫. নোটিফিকেশন (Notifications)",
                    explanationBn = "স্ক্রিন শেয়ারিং চালু থাকার দৃশ্যমান সতর্কতা ও জরুরি স্টপ বাটন দেখানোর জন্য।",
                    statusLabel = if (notificationsGranted) "অনুমোদিত" else "অনুমতি দেওয়া হয়নি",
                    isActive = notificationsGranted && preferences.notificationsEnabled,
                    featureEnabled = preferences.notificationsEnabled,
                    onToggleFeature = onToggleNotifications,
                    actionLabel = if (notificationsGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) "নোটিফিকেশন সেটিংস" else "অনুমতি দিন",
                    onActionClick = {
                        if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            actionEngine.openSystemSettings("notification")
                        }
                    },
                    testTagPrefix = "perm_notifications"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.ScreenShare,
                    title = "৬. স্ক্রিন শেয়ার (MediaProjection)",
                    explanationBn = "স্ক্রিন ইন্টেলিজেন্সে আপনার সম্মতিতে স্ক্রিনের লেখা ও আরবি বাংলায় অনুবাদ ও ব্যাখ্যা করার জন্য।",
                    statusLabel = if (isSharing) "সক্রিয়ভাবে শেয়ার হচ্ছে" else "বন্ধ আছে",
                    isActive = isSharing && preferences.screenShareFeatureEnabled,
                    featureEnabled = preferences.screenShareFeatureEnabled,
                    onToggleFeature = { enabled ->
                        if (!enabled) AriyaScreenCaptureService.stopSharing(context)
                        onToggleFeature("screen_share", enabled)
                    },
                    actionLabel = if (isSharing) "শেয়ার বন্ধ করুন" else "স্ক্রিন ইন্টেলিজেন্স",
                    onActionClick = {
                        if (isSharing) AriyaScreenCaptureService.stopSharing(context)
                        else onNavigate(AriyaRoutes.SCREEN_INTELLIGENCE)
                    },
                    testTagPrefix = "perm_screen_share"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.AccessibilityNew,
                    title = "৭. অ্যাক্সেসিবিলিটি (AccessibilityService)",
                    explanationBn = "অ্যাডভান্সড মোডে আপনার অনুমোদিত স্ক্রল, বাটন ক্লিক ও টেক্সট লিখতে সহায়তা করার জন্য (সম্পূর্ণ ঐচ্ছিক)।",
                    statusLabel = when {
                        isEmergencyStopped -> "জরুরি স্টপে বন্ধ"
                        isAccessibilityConnected -> "সিস্টেমে সংযুক্ত"
                        else -> "সিস্টেমে নিষ্ক্রিয়"
                    },
                    isActive = isAccessibilityConnected && preferences.accessibilityFeatureEnabled && !isEmergencyStopped,
                    featureEnabled = preferences.accessibilityFeatureEnabled,
                    onToggleFeature = { onToggleFeature("accessibility", it) },
                    actionLabel = "অ্যাক্সেসিবিলিটি সেটিংস",
                    onActionClick = { actionEngine.openSystemSettings("accessibility") },
                    testTagPrefix = "perm_accessibility"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.BubbleChart,
                    title = "৮. ফ্লোটিং বাবল ওভারলে (Display Over Other Apps)",
                    explanationBn = "অন্য অ্যাপের ওপর ছোট ভাসমান ARIYA শর্টকাট বাবল দেখানোর জন্য (কখনোই গোপনে অডিও বা স্ক্রিন রেকর্ড করে না)।",
                    statusLabel = when {
                        isBubbleRunning -> "বাবল চালু আছে"
                        overlayGranted -> "অনুমোদিত (বন্ধ)"
                        else -> "অনুমতি দেওয়া হয়নি"
                    },
                    isActive = overlayGranted && preferences.overlayFeatureEnabled && isBubbleRunning,
                    featureEnabled = preferences.overlayFeatureEnabled,
                    onToggleFeature = { enabled ->
                        if (!enabled) AriyaFloatingBubbleService.stop(context)
                        onToggleFeature("overlay", enabled)
                    },
                    actionLabel = when {
                        !overlayGranted -> "ওভারলে অনুমতি দিন"
                        isBubbleRunning -> "ফ্লোটিং বাবল বন্ধ করুন"
                        else -> "ফ্লোটিং বাবল চালু করুন"
                    },
                    onActionClick = {
                        if (!overlayGranted) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(intent) }
                        } else if (isBubbleRunning) {
                            AriyaFloatingBubbleService.stop(context)
                        } else {
                            AriyaFloatingBubbleService.start(context)
                        }
                        permissionRefreshTick++
                    },
                    testTagPrefix = "perm_overlay"
                )
            }
        }
    }
}

@Composable
private fun PermissionDashboardCard(
    icon: ImageVector,
    title: String,
    explanationBn: String,
    statusLabel: String,
    isActive: Boolean,
    featureEnabled: Boolean,
    onToggleFeature: (Boolean) -> Unit,
    actionLabel: String,
    onActionClick: () -> Unit,
    testTagPrefix: String
) {
    FuturisticCard(accentBorder = isActive) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) EmeraldSuccess else MaterialTheme.colorScheme.secondary
                )
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (isActive) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (isActive) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Switch(
                checked = featureEnabled,
                onCheckedChange = onToggleFeature,
                modifier = Modifier.testTag("${testTagPrefix}_switch")
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = explanationBn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onActionClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("${testTagPrefix}_action")
        ) {
            Text(actionLabel)
        }
    }
}
