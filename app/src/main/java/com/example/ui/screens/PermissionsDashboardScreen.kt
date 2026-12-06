package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.filled.Hearing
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
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaScreenCaptureService
import com.example.service.AriyaWakeWordService
import com.example.service.WakeEngineState
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.navigation.AriyaRoutes
import com.example.ui.theme.AriyaTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess

@Composable
fun PermissionsDashboardScreen(
    preferences: UserPreferences,
    actionEngine: AndroidActionEngine,
    onToggleFeature: (String, Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit = {},
    onEmergencyStopAll: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    var permissionRefreshTick by remember { mutableIntStateOf(0) }

    val isSharing by AriyaScreenCaptureService.isSharing.collectAsStateWithLifecycle()
    val isBubbleRunning by AriyaFloatingBubbleService.isRunning.collectAsStateWithLifecycle()
    val isWakeRunning by AriyaWakeWordService.isRunning.collectAsStateWithLifecycle()
    val wakeEngineState by AriyaWakeWordService.engineState.collectAsStateWithLifecycle()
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

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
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

    val grantedTxt = loc("অনুমোদিত", "Granted", "ممنوح")
    val deniedTxt = loc("অনুমতি দেওয়া হয়নি", "Not Granted", "غير ممنوح")
    val grantActionTxt = loc("অনুমতি দিন", "Grant Permission", "منح الإذن")

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.permissionsTitle,
            subtitle = loc(
                "সকল অনুমতি, ওয়েক ওয়ার্ড ও জরুরি স্টপ",
                "All permissions, Wake Word & Emergency Stop",
                "الأذونات وكلمة التنبيه والإيقاف الطارئ"
            ),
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
                        text = loc("স্বচ্ছতা ও সম্পূর্ণ নিয়ন্ত্রণ", "Transparency & Full Control", "الشفافية والتحكم الكامل"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = loc(
                            "এখানে প্রতিটি অনুমতির কারণ, বর্তমান অবস্থা ও ফিচার বন্ধ করার সুইচ রয়েছে। জরুরি অবস্থায় নিচের লাল বোতামে সব সক্রিয় কন্ট্রোল একসাথে বন্ধ হবে।",
                            "Review why each permission is needed, inspect status, toggle features off anytime, or halt all active controls instantly.",
                            "توضح هذه اللوحة سبب كل إذن وحالته الحالية، ويمكنك إيقاف كل الخدمات النشطة فورًا عبر زر الإيقاف الطارئ."
                        ),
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
                        Text(strings.emergencyStopLabel)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onNavigate(AriyaRoutes.PRIVACY_LOG) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("permissions_open_privacy_log_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            loc(
                                "প্রাইভেসি ও সেন্সর ব্যবহারের লগ দেখুন",
                                "Open Privacy & Sensor Usage Log",
                                "فتح سجل الخصوصية واستخدام الحساسات"
                            )
                        )
                    }
                }
            }

            item {
                FuturisticCard {
                    Text(
                        text = loc(
                            "Android ভার্সন পারমিশন ও সীমাবদ্ধতা ম্যাট্রিক্স (V6.1)",
                            "Android Version Permission & Policy Matrix (V6.1)",
                            "مصفوفة أذونات أندرويد والسياسات (V6.1)"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AriyaTheme.colors.goldLight
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = loc(
                            "• Android 13+ (API 33+): ফোরগ্রাউন্ড সার্ভিস দেখাতে POST_NOTIFICATIONS প্রয়োজন।\n" +
                                "• Android 14+ (API 34+): মাইক ও স্ক্রিন শেয়ারের জন্য আলাদা foregroundServiceType (microphone / mediaProjection) ও প্রতি সেশনে MediaProjection সম্মতি প্রযোজ্য। ব্যাংকিং/OTP স্ক্রিনে FLAG_SECURE স্বয়ংক্রিয়ভাবে ব্লক করে।\n" +
                                "• গেম অ্যাসিস্ট্যান্ট ও ওভারলে (SYSTEM_ALERT_WINDOW): চলমান গেমের ওপর ফ্লোটিং বাবল দেখানোর জন্য প্রয়োজন।\n" +
                                "• গেম স্ক্রিন ভিশন ও সীমাবদ্ধতা (MediaProjection): গেম সাধারণত কাস্টম ক্যানভাসে আঁকা হয় যার কোনো অ্যান্ড্রয়েড Accessibility নোড থাকে না। তাই স্ক্রিন বিশ্লেষণের জন্য MediaProjection বাধ্যতামূলক।\n" +
                                "• সততা ও ফেয়ার-প্লে নীতি: ARIYA কখনোই গেমে মেমরি ইঞ্জেকশন বা স্ক্রিপ্ট চালায় না। ফার্ম/সিটি লেআউটে বিল্ডিং বসানো সম্পূর্ণ ম্যানুয়াল—ARIYA শুধুমাত্র কৌশলগত ভিজ্যুয়াল গাইড দেয়।\n" +
                                "• Google Play নীতিমালা: QUERY_ALL_PACKAGES ও PACKAGE_USAGE_STATS সীমাবদ্ধ হওয়ায় ARIYA শুধু অনুমোদিত লঞ্চার অ্যাপ তালিকা (<queries>) ও ব্যবহারকারীর চালু করা Accessibility সার্ভিস ব্যবহার করে।\n" +
                                "• OEM ব্যাটারি ও অফলাইন বাংলা: Xiaomi/Oppo/Vivo/Samsung ফোনে ব্যাকগ্রাউন্ড সার্ভিস থামতে পারে এবং অফলাইন বাংলা ভয়েস Google Speech প্যাকের ওপর নির্ভরশীল।",
                            "• Android 13+ (API 33+): POST_NOTIFICATIONS is required for visible foreground status.\n" +
                                "• Android 14+ (API 34+): Separate foregroundServiceType (microphone / mediaProjection) and per-session MediaProjection consent apply. FLAG_SECURE banking/OTP screens are automatically blocked.\n" +
                                "• Game Assistant & Overlay (SYSTEM_ALERT_WINDOW): Required for the floating orb over games.\n" +
                                "• Game Screen Vision & Limits (MediaProjection): Games draw on custom canvas with zero Android accessibility nodes. MediaProjection is required for visual screen analysis.\n" +
                                "• Fair-Play & Manual Placement: ARIYA never injects code or runs automated tap bots. Building and tile placement in games is strictly manual; ARIYA provides visual strategic guidance only.\n" +
                                "• Google Play Policy: QUERY_ALL_PACKAGES and PACKAGE_USAGE_STATS are restricted, so ARIYA only uses launcher <queries> and optional user-enabled Accessibility.\n" +
                                "• OEM Battery & Offline Bengali: Xiaomi/Oppo/Vivo/Samsung phones may kill background services, and offline Bengali STT depends on device Google Speech language packs.",
                            "• أندرويد ١٣+: إذن الإشعارات مطلوب لإظهار خدمات المقدمة.\n" +
                                "• أندرويد ١٤+: يتطلب نوع خدمة مقدمة منفصل للميكروفون ومشاركة الشاشة مع حظر تلقائي للشاشات المحمية FLAG_SECURE.\n" +
                                "• مساعد الألعاب والفقاعة العائمة (SYSTEM_ALERT_WINDOW): مطلوب لإظهار الفقاعة العائمة فوق الألعاب.\n" +
                                "• رؤية شاشة اللعبة والقيود (MediaProjection): ترسم الألعاب على لوحة مخصصة بدون عناصر وصول، لذا فإن مشاركة الشاشة ضرورية للتحليل البصري.\n" +
                                "• اللعب النظيف والبناء اليدوي: لا يتدخل ARIYA في ذاكرة اللعبة ولا ينقر نيابة عنك. وضع المباني يدوي تمامًا؛ يقدم ARIYA إرشادات استراتيجية بصرية فقط.\n" +
                                "• سياسات Google Play: لا نستخدم أذونات QUERY_ALL_PACKAGES أو PACKAGE_USAGE_STATS المقيدة، ونعتمد على استعلامات المشغل وخدمة إمكانية الوصول الاختيارية.\n" +
                                "• بطارية الأجهزة واللغة: قد توقف بعض الشركات الخدمات في الخلفية وتعتمد ميزة الإملاء البنغالي بدون إنترنت على حزم الصوت في الجهاز."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.Mic,
                    title = loc("১. মাইক্রোফোন (Microphone)", "1. Microphone", "١. الميكروفون"),
                    explanation = loc(
                        "ভয়েস বাটন চাপলে আপনার কথা শোনার জন্য। কখনোই গোপনে রেকর্ড হয় না।",
                        "Used only when you tap Voice Input to listen to your speech commands.",
                        "يُستخدم عند الضغط على التحدث للاستماع إلى أوامرك الصوتية."
                    ),
                    statusLabel = if (micGranted) grantedTxt else deniedTxt,
                    isActive = micGranted && preferences.micFeatureEnabled,
                    featureEnabled = preferences.micFeatureEnabled,
                    onToggleFeature = { onToggleFeature("mic", it) },
                    actionLabel = if (micGranted) strings.tileVoiceAi else grantActionTxt,
                    onActionClick = {
                        if (micGranted) onNavigate(AriyaRoutes.VOICE)
                        else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    testTagPrefix = "perm_mic"
                )
            }

            item {
                val wakeTrulyListening = wakeEngineState == WakeEngineState.LISTENING
                val wakeStatusLabel = when (wakeEngineState) {
                    WakeEngineState.LISTENING -> strings.wakeWordActiveBadge
                    WakeEngineState.STARTING -> strings.wakeWordStartingBadge
                    WakeEngineState.RECONNECTING -> strings.wakeWordReconnecting
                    WakeEngineState.FAILED -> strings.wakeWordFailedBadge
                    WakeEngineState.STOPPED -> strings.wakeWordStandbyBadge
                }
                PermissionDashboardCard(
                    icon = Icons.Filled.Hearing,
                    title = loc("২. হ্যালো আরিয়া ওয়েক সার্ভিস", "2. Hello ARIYA Wake Service", "٢. خدمة التنبيه الصوتية"),
                    explanation = strings.wakeWordLimitationNote,
                    statusLabel = wakeStatusLabel,
                    isActive = wakeTrulyListening && micGranted,
                    featureEnabled = preferences.wakeWordEnabled && wakeEngineState != WakeEngineState.STOPPED && wakeEngineState != WakeEngineState.FAILED,
                    onToggleFeature = { enabled ->
                        if (enabled && !micGranted) {
                            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            onToggleWakeWord(enabled)
                        }
                    },
                    actionLabel = if (isWakeRunning) strings.wakeWordStopBtn else strings.tileVoiceAi,
                    onActionClick = {
                        if (isWakeRunning) onToggleWakeWord(false) else onNavigate(AriyaRoutes.VOICE)
                    },
                    testTagPrefix = "perm_wake_word"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.CameraAlt,
                    title = loc("৩. ক্যামেরা (CameraX & Photo)", "3. Camera (Live Vision & Capture)", "٣. الكاميرا"),
                    explanation = loc(
                        "ক্যামেরা AI-তে লাইভ ভিশন বা ছবি তুলে ব্যাখ্যা জানার জন্য।",
                        "Used for Live CameraX vision and single-frame analysis inside Camera AI.",
                        "تُستخدم للرؤية المباشرة والتقاط الصور للتحليل في الكاميرا الذكية."
                    ),
                    statusLabel = if (cameraGranted) grantedTxt else deniedTxt,
                    isActive = cameraGranted && preferences.cameraFeatureEnabled,
                    featureEnabled = preferences.cameraFeatureEnabled,
                    onToggleFeature = { onToggleFeature("camera", it) },
                    actionLabel = if (cameraGranted) strings.tileCameraAi else grantActionTxt,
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
                    title = loc("৪. কন্টাক্টস (Contacts)", "4. Contacts", "٤. جهات الاتصال"),
                    explanation = loc(
                        "ভয়েস বা মোবাইল কন্ট্রোলে কল ও হোয়াটসঅ্যাপ প্রাপক খুঁজতে ব্যবহৃত হয়।",
                        "Helps find matching contacts before asking you to confirm a call or WhatsApp draft.",
                        "يساعد في البحث عن جهات الاتصال لتأكيد المكالمات ورسائل واتساب."
                    ),
                    statusLabel = if (contactsGranted) grantedTxt else deniedTxt,
                    isActive = contactsGranted && preferences.contactsFeatureEnabled,
                    featureEnabled = preferences.contactsFeatureEnabled,
                    onToggleFeature = { onToggleFeature("contacts", it) },
                    actionLabel = if (contactsGranted) strings.mobileControlTitle else grantActionTxt,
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
                    title = loc("৫. ফোন কল (Phone Call)", "5. Phone Call", "٥. المكالمات الهاتفية"),
                    explanation = loc(
                        "আপনার স্পষ্ট কনফার্মেশনের পর সরাসরি কল শুরু করার জন্য।",
                        "Places calls only after explicit confirmation; falls back to Dialer if not granted.",
                        "يجري المكالمات فقط بعد تأكيدك الصريح."
                    ),
                    statusLabel = if (phoneGranted) grantedTxt else loc("ডায়ালার মোড", "Dialer Mode", "وضع لوحة الاتصال"),
                    isActive = phoneGranted && preferences.phoneFeatureEnabled,
                    featureEnabled = preferences.phoneFeatureEnabled,
                    onToggleFeature = { onToggleFeature("phone", it) },
                    actionLabel = if (phoneGranted) strings.mobileControlTitle else grantActionTxt,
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
                    title = loc("৬. নোটিফিকেশন (Notifications)", "6. Notifications", "٦. الإشعارات"),
                    explanation = loc(
                        "স্ক্রিন শেয়ারিং ও ওয়েক ওয়ার্ড সার্ভিস চালু থাকলে দৃশ্যমান Stop সতর্কতা দেখায়।",
                        "Displays persistent status & Stop buttons whenever Wake Word or Screen Share runs.",
                        "يعرض إشعارًا ظاهرًا مع زر الإيقاف أثناء عمل كلمة التنبيه أو مشاركة الشاشة."
                    ),
                    statusLabel = if (notificationsGranted) grantedTxt else deniedTxt,
                    isActive = notificationsGranted && preferences.notificationsEnabled,
                    featureEnabled = preferences.notificationsEnabled,
                    onToggleFeature = onToggleNotifications,
                    actionLabel = if (notificationsGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) strings.navSettings else grantActionTxt,
                    onActionClick = {
                        if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            actionEngine.openSystemSettings("notification", lang)
                        }
                    },
                    testTagPrefix = "perm_notifications"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.ScreenShare,
                    title = loc("৭. স্ক্রিন শেয়ার (MediaProjection)", "7. Screen Share (MediaProjection)", "٧. مشاركة الشاشة"),
                    explanation = loc(
                        "আপনার সম্মতিতে স্ক্রিনের লেখা ব্যাখ্যা ও অনুবাদ করার জন্য।",
                        "Analyzes your screen only when explicitly started; always shows Stop controls.",
                        "يحلل الشاشة فقط عند تشغيله بموافقتك مع إظهار زر الإيقاف دائمًا."
                    ),
                    statusLabel = if (isSharing) strings.activeSuffix else strings.wakeWordStandbyBadge,
                    isActive = isSharing && preferences.screenShareFeatureEnabled,
                    featureEnabled = preferences.screenShareFeatureEnabled,
                    onToggleFeature = { enabled ->
                        if (!enabled) AriyaScreenCaptureService.stopSharing(context)
                        onToggleFeature("screen_share", enabled)
                    },
                    actionLabel = if (isSharing) strings.stopSpeaking else strings.tileScreenControl,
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
                    title = loc("৮. অ্যাক্সেসিবিলিটি (AccessibilityService)", "8. Accessibility Service", "٨. خدمة إمكانية الوصول"),
                    explanation = loc(
                        "অ্যাডভান্সড মোডে আপনার অনুমোদিত স্ক্রল, ক্লিক ও টেক্সট লিখতে সহায়তা করে।",
                        "Optional assistive helper in Advanced Mode; blocked instantly by Emergency Stop.",
                        "مساعد اختياري في الوضع المتقدم؛ يتوقف فورًا عبر الإيقاف الطارئ."
                    ),
                    statusLabel = when {
                        isEmergencyStopped -> strings.emergencyStopLabel
                        isAccessibilityConnected -> strings.activeSuffix
                        else -> strings.wakeWordStandbyBadge
                    },
                    isActive = isAccessibilityConnected && preferences.accessibilityFeatureEnabled && !isEmergencyStopped,
                    featureEnabled = preferences.accessibilityFeatureEnabled,
                    onToggleFeature = { onToggleFeature("accessibility", it) },
                    actionLabel = strings.navSettings,
                    onActionClick = { actionEngine.openSystemSettings("accessibility", lang) },
                    testTagPrefix = "perm_accessibility"
                )
            }

            item {
                PermissionDashboardCard(
                    icon = Icons.Filled.BubbleChart,
                    title = loc("৯. ফ্লোটিং বাবল ওভারলে", "9. Floating Bubble Overlay", "٩. الفقاعة العائمة"),
                    explanation = loc(
                        "অন্য অ্যাপের ওপর ছোট ভাসমান ARIYA শর্টকাট প্যানেল দেখানোর জন্য।",
                        "Displays an optional movable quick-command bubble over other apps.",
                        "يعرض فقاعة اختصارات عائمة قابلة للتحريك فوق التطبيقات."
                    ),
                    statusLabel = when {
                        isBubbleRunning -> strings.activeSuffix
                        overlayGranted -> grantedTxt
                        else -> deniedTxt
                    },
                    isActive = overlayGranted && preferences.overlayFeatureEnabled && isBubbleRunning,
                    featureEnabled = preferences.overlayFeatureEnabled,
                    onToggleFeature = { enabled ->
                        if (!enabled) AriyaFloatingBubbleService.stop(context)
                        onToggleFeature("overlay", enabled)
                    },
                    actionLabel = when {
                        !overlayGranted -> grantActionTxt
                        isBubbleRunning -> strings.stopSpeaking
                        else -> strings.open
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
    explanation: String,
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
            text = explanation,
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
