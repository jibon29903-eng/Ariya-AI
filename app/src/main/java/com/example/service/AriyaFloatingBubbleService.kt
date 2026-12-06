package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.MainActivity
import com.example.core.AriyaConstants
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.AndroidActionEngine
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.ui.navigation.AriyaRoutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val TAG = "AriyaFloatingBubble"

/**
 * Optional movable floating assistant overlay (V4.0).
 * Safeguards:
 * - Only starts when Settings.canDrawOverlays(context) is true.
 * - No hidden background mic capture or screen recording.
 * - Includes explicit Minimize and Close buttons at all times.
 * - Fully localized in BN, EN, and AR matching user preferences.
 */
class AriyaFloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var bubbleView: TextView? = null
    private var panelView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var currentLanguage = AppLanguage.BENGALI

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var titleLabel: TextView? = null
    private var gameBannerLabel: TextView? = null
    private var gameExplainBtn: Button? = null
    private var gameLayoutBtn: Button? = null
    private var gameDisclaimerTxt: TextView? = null
    private var voiceButton: Button? = null
    private var cmdInputView: EditText? = null
    private var runButton: Button? = null
    private var chatChip: Button? = null
    private var screenChip: Button? = null
    private var gameChip: Button? = null
    private var controlChip: Button? = null
    private var emergencyStopBtn: Button? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            _isRunning.value = false
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createOverlayUi()
        _isRunning.value = true

        serviceScope.launch {
            val prefs = UserPreferencesRepository(applicationContext).preferences.first()
            currentLanguage = prefs.language
            mainHandler.post { applyLocalizedLabels(prefs.language) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || intent?.action == AriyaConstants.ACTION_EMERGENCY_STOP_ALL || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        serviceScope.launch {
            val prefs = UserPreferencesRepository(applicationContext).preferences.first()
            currentLanguage = prefs.language
            mainHandler.post { applyLocalizedLabels(prefs.language) }
        }
        return START_STICKY
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun createOverlayUi() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(180)
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // V4.0 Glowing Gold + Violet + Cyan Orb Bubble
        val bubbleBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#6D28D9"), Color.parseColor("#0B1638"), Color.parseColor("#0891B2"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.parseColor("#F5C97B"))
        }

        val orb = TextView(this).apply {
            text = "✦"
            textSize = 21f
            setTextColor(Color.parseColor("#FDE68A"))
            gravity = Gravity.CENTER
            background = bubbleBg
            elevation = dp(10).toFloat()
            contentDescription = "ARIYA AI V6.1 Floating Assistant"
        }
        val orbSize = dp(56)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        orb.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        lp.x = initialX + dx
                        lp.y = initialY + dy
                        runCatching { windowManager?.updateViewLayout(rootContainer, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }

        // Compact V4.0 Navy + Gold Glass Panel
        val panelBg = GradientDrawable().apply {
            setColor(Color.parseColor("#F0080E22"))
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), Color.parseColor("#D4AF37"))
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg
            setPadding(dp(14), dp(12), dp(14), dp(12))
            visibility = View.GONE
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTxt = TextView(this).apply {
            text = "ARIYA AI V6.1"
            setTextColor(Color.parseColor("#F5C97B"))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minimizeBtn = Button(this).apply {
            text = "—"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { collapsePanel() }
        }
        val closeBtn = Button(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#EF4444"))
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { stopSelf() }
        }
        headerRow.addView(titleTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(minimizeBtn, LinearLayout.LayoutParams(dp(44), dp(40)))
        headerRow.addView(closeBtn, LinearLayout.LayoutParams(dp(44), dp(40)))
        panel.addView(headerRow)

        val gameStatusTxt = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#34D399"))
            visibility = View.GONE
        }
        panel.addView(
            gameStatusTxt,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            }
        )

        val gameExplainBg = GradientDrawable().apply {
            setColor(Color.parseColor("#133A2E"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.parseColor("#34D399"))
        }
        val gameAnalyzeBtn = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.parseColor("#ECFDF5"))
            background = gameExplainBg
            visibility = View.GONE
            setOnClickListener {
                collapsePanel()
                openMainApp(AriyaRoutes.GAME_ASSISTANT, quickCommand = QUICK_CMD_GAME_EXPLAIN)
            }
        }
        panel.addView(
            gameAnalyzeBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply {
                topMargin = dp(6)
            }
        )

        val gameLayoutBg = GradientDrawable().apply {
            setColor(Color.parseColor("#1E1B4B"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.parseColor("#8B5CF6"))
        }
        val gameTipsBtn = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.parseColor("#E0E7FF"))
            background = gameLayoutBg
            visibility = View.GONE
            setOnClickListener {
                collapsePanel()
                openMainApp(AriyaRoutes.GAME_ASSISTANT, quickCommand = QUICK_CMD_GAME_LAYOUT)
            }
        }
        panel.addView(
            gameTipsBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply {
                topMargin = dp(6)
            }
        )

        val disclaimerTxt = TextView(this).apply {
            textSize = 10f
            setTextColor(Color.parseColor("#F5C97B"))
            visibility = View.GONE
            gravity = Gravity.CENTER_HORIZONTAL
        }
        panel.addView(
            disclaimerTxt,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
                bottomMargin = dp(4)
            }
        )

        val voiceBtnBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#8B5CF6"), Color.parseColor("#D4AF37"))
        ).apply {
            cornerRadius = dp(14).toFloat()
        }
        val voiceBtn = Button(this).apply {
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = voiceBtnBg
            setOnClickListener {
                collapsePanel()
                openMainApp(AriyaRoutes.VOICE, autoListen = true)
            }
        }
        panel.addView(
            voiceBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                topMargin = dp(8)
            }
        )

        val cmdInput = EditText(this).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            setSingleLine(true)
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) enableKeyboardFocus(true)
            }
            setOnClickListener { enableKeyboardFocus(true) }
        }
        val runBtnBg = GradientDrawable().apply {
            setColor(Color.parseColor("#22D3EE"))
            cornerRadius = dp(12).toFloat()
        }
        val runCmdBtn = Button(this).apply {
            isAllCaps = false
            setTextColor(Color.parseColor("#050814"))
            background = runBtnBg
            setOnClickListener {
                val cmd = cmdInput.text?.toString()?.trim().orEmpty()
                if (cmd.isNotEmpty()) {
                    cmdInput.setText("")
                    handleQuickCommand(cmd)
                }
            }
        }
        panel.addView(
            cmdInput,
            LinearLayout.LayoutParams(dp(240), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )
        panel.addView(
            runCmdBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                topMargin = dp(6)
            }
        )

        val shortcutsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val chatShortcut = createMiniChip("") {
            collapsePanel()
            openMainApp(AriyaRoutes.CHAT)
        }
        val screenShortcut = createMiniChip("") {
            collapsePanel()
            openMainApp(AriyaRoutes.SCREEN_INTELLIGENCE)
        }
        val gameShortcut = createMiniChip("") {
            collapsePanel()
            openMainApp(AriyaRoutes.GAME_ASSISTANT)
        }
        val controlShortcut = createMiniChip("") {
            collapsePanel()
            openMainApp(AriyaRoutes.MOBILE_CONTROL)
        }
        shortcutsRow.addView(chatShortcut, LinearLayout.LayoutParams(0, dp(38), 1f))
        shortcutsRow.addView(screenShortcut, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) })
        shortcutsRow.addView(gameShortcut, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) })
        shortcutsRow.addView(controlShortcut, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) })
        panel.addView(
            shortcutsRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )

        val emergencyBg = GradientDrawable().apply {
            setColor(Color.parseColor("#B91C1C"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.parseColor("#FCA5A5"))
        }
        val stopAllBtn = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.WHITE)
            background = emergencyBg
            setOnClickListener {
                performEmergencyStopFromBubble()
            }
        }
        panel.addView(
            stopAllBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply {
                topMargin = dp(8)
            }
        )

        container.addView(orb, LinearLayout.LayoutParams(orbSize, orbSize))
        container.addView(panel)

        bubbleView = orb
        panelView = panel
        rootContainer = container
        titleLabel = titleTxt
        gameBannerLabel = gameStatusTxt
        gameExplainBtn = gameAnalyzeBtn
        gameLayoutBtn = gameTipsBtn
        gameDisclaimerTxt = disclaimerTxt
        voiceButton = voiceBtn
        cmdInputView = cmdInput
        runButton = runCmdBtn
        chatChip = chatShortcut
        screenChip = screenShortcut
        gameChip = gameShortcut
        controlChip = controlShortcut
        emergencyStopBtn = stopAllBtn

        applyLocalizedLabels(currentLanguage)

        runCatching {
            windowManager?.addView(container, params)
        }.onFailure { e ->
            Log.e(TAG, "Failed to add floating bubble view", e)
            stopSelf()
        }
    }

    private fun applyLocalizedLabels(language: AppLanguage) {
        val strings = LocalizedStrings.forLanguage(language)
        val isGame = _isGameModeActive.value
        val activeGameTitle = _activeGameTitle.value.trim()
        titleLabel?.text = strings.appHeaderVersion
        voiceButton?.text = "🎙 ${strings.tileVoiceAi}"
        cmdInputView?.hint = strings.askAriyaHint
        runButton?.text = strings.runAction
        chatChip?.text = strings.navChat
        screenChip?.text = strings.navScreen
        gameChip?.text = strings.tileGameAssistant
        controlChip?.text = when (language) {
            AppLanguage.BENGALI -> "কন্ট্রোল"
            AppLanguage.ENGLISH -> "Control"
            AppLanguage.ARABIC -> "التحكم"
        }
        emergencyStopBtn?.text = "🛑 ${strings.emergencyStopLabel}"

        gameBannerLabel?.visibility = if (isGame) View.VISIBLE else View.GONE
        gameExplainBtn?.visibility = if (isGame) View.VISIBLE else View.GONE
        gameLayoutBtn?.visibility = if (isGame) View.VISIBLE else View.GONE
        gameDisclaimerTxt?.visibility = if (isGame) View.VISIBLE else View.GONE
        if (isGame) {
            val gameTag = if (activeGameTitle.isNotEmpty()) "🎮 $activeGameTitle" else "🎮 Game Mode"
            gameBannerLabel?.text = gameTag
            gameExplainBtn?.text = when (language) {
                AppLanguage.BENGALI -> "📸 স্ক্রিন বুঝিয়ে বলো"
                AppLanguage.ENGLISH -> "📸 Explain Game Screen"
                AppLanguage.ARABIC -> "📸 اشرح شاشة اللعبة"
            }
            gameLayoutBtn?.text = when (language) {
                AppLanguage.BENGALI -> "📐 লেআউট টিপস"
                AppLanguage.ENGLISH -> "📐 Layout Tips"
                AppLanguage.ARABIC -> "📐 نصائح التخطيط"
            }
            gameDisclaimerTxt?.text = when (language) {
                AppLanguage.BENGALI -> "⚠️ প্লেসমেন্ট নির্দেশনা ভিজ্যুয়াল; বিল্ডিং বসানো ম্যানুয়াল।"
                AppLanguage.ENGLISH -> "⚠️ Placement guidance is visual only; building is manual."
                AppLanguage.ARABIC -> "⚠️ إرشادات التخطيط بصرية فقط؛ البناء يدوي."
            }
        }
    }

    private fun createMiniChip(label: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#141E3E"))
            cornerRadius = dp(10).toFloat()
            setStroke(dp(1), Color.parseColor("#3B4F8A"))
        }
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 11f
            setTextColor(Color.WHITE)
            background = bg
            setPadding(dp(4), 0, dp(4), 0)
            setOnClickListener { onClick() }
        }
    }

    private fun togglePanel() {
        if (isExpanded) collapsePanel() else expandPanel()
    }

    private fun expandPanel() {
        isExpanded = true
        bubbleView?.visibility = View.GONE
        panelView?.visibility = View.VISIBLE
        enableKeyboardFocus(true)
    }

    private fun collapsePanel() {
        isExpanded = false
        panelView?.visibility = View.GONE
        bubbleView?.visibility = View.VISIBLE
        enableKeyboardFocus(false)
    }

    private fun enableKeyboardFocus(focusable: Boolean) {
        val lp = layoutParams ?: return
        lp.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        runCatching { windowManager?.updateViewLayout(rootContainer, lp) }
    }

    private fun handleQuickCommand(command: String) {
        val lower = command.lowercase()
        val actionEngine = AndroidActionEngine(applicationContext)
        when {
            "গ্যালারি" in command || "gallery" in lower || "المعرض" in command -> {
                val (_, msg) = actionEngine.openGalleryIntent(currentLanguage)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "ক্যামেরা" in command || "camera" in lower || "كاميرا" in command -> {
                val (_, msg) = actionEngine.openCameraIntent(currentLanguage)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "সেটিংস" in command || "settings" in lower || "الإعدادات" in command -> {
                val (_, msg) = actionEngine.openSystemSettings(command, currentLanguage)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "হোয়াটসঅ্যাপ খোলো" in command || "open whatsapp" in lower || "افتح واتساب" in command -> {
                val (_, msg) = actionEngine.openAppByQuery("whatsapp", currentLanguage)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "ফেসবুক" in command || "facebook" in lower || "فيسبوك" in command -> {
                val (_, msg) = actionEngine.openAppByQuery("facebook", currentLanguage)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "ইনস্টাগ্রাম" in command || "instagram" in lower || "إنستغرام" in command -> {
                val (_, msg) = actionEngine.openAppByQuery("instagram", currentLanguage)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            else -> {
                collapsePanel()
                openMainApp(AriyaRoutes.CHAT, quickCommand = command)
            }
        }
    }

    private fun performEmergencyStopFromBubble() {
        AriyaAccessibilityService.triggerEmergencyStop()
        AriyaWakeWordService.stop(applicationContext)
        AriyaScreenCaptureService.stopSharing(applicationContext)
        setGameModeActive(applicationContext, false, "")
        val strings = LocalizedStrings.forLanguage(currentLanguage)
        Toast.makeText(this, strings.emergencyStopLabel, Toast.LENGTH_SHORT).show()
        stopSelf()
    }

    private fun openMainApp(
        route: String,
        autoListen: Boolean = false,
        quickCommand: String? = null
    ) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_ROUTE, route)
            putExtra(EXTRA_AUTO_LISTEN, autoListen)
            if (!quickCommand.isNullOrBlank()) {
                putExtra(EXTRA_QUICK_COMMAND, quickCommand)
            }
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        runCatching {
            rootContainer?.let { windowManager?.removeView(it) }
        }
        rootContainer = null
        bubbleView = null
        panelView = null
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.ariya.FLOATING_START"
        const val ACTION_STOP = "com.example.ariya.FLOATING_STOP"
        const val ACTION_REFRESH_MODE = "com.example.ariya.FLOATING_REFRESH_MODE"
        const val EXTRA_NAV_ROUTE = "extra_nav_route"
        const val EXTRA_AUTO_LISTEN = "extra_auto_listen"
        const val EXTRA_QUICK_COMMAND = "extra_quick_command"
        const val QUICK_CMD_GAME_EXPLAIN = "game_explain_screen"
        const val QUICK_CMD_GAME_LAYOUT = "game_layout_tips"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isGameModeActive = MutableStateFlow(false)
        val isGameModeActive: StateFlow<Boolean> = _isGameModeActive.asStateFlow()

        private val _activeGameTitle = MutableStateFlow("")
        val activeGameTitle: StateFlow<String> = _activeGameTitle.asStateFlow()

        fun setGameModeActive(context: Context, active: Boolean, gameTitle: String = "") {
            _isGameModeActive.value = active
            _activeGameTitle.value = gameTitle
            if (_isRunning.value && Settings.canDrawOverlays(context)) {
                val intent = Intent(context, AriyaFloatingBubbleService::class.java).apply {
                    action = ACTION_REFRESH_MODE
                }
                runCatching { context.startService(intent) }
            }
        }

        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, AriyaFloatingBubbleService::class.java).apply {
                action = ACTION_START
            }
            runCatching { context.startService(intent) }
            return true
        }

        fun stop(context: Context) {
            val intent = Intent(context, AriyaFloatingBubbleService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
            _isRunning.value = false
        }
    }
}
