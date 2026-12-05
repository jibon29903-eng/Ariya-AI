package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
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
import com.example.domain.AndroidActionEngine
import com.example.ui.navigation.AriyaRoutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

private const val TAG = "AriyaFloatingBubble"

/**
 * Optional movable floating assistant overlay.
 * Safeguards:
 * - Only starts when Settings.canDrawOverlays(context) is true.
 * - No hidden background mic capture or screen recording.
 * - Includes explicit Minimize and Close buttons at all times.
 */
class AriyaFloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var bubbleView: TextView? = null
    private var panelView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false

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
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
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

        // Movable Orb Bubble
        val bubbleBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#8B5CF6"), Color.parseColor("#0891B2"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.parseColor("#22D3EE"))
        }

        val orb = TextView(this).apply {
            text = "✦"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = bubbleBg
            elevation = dp(8).toFloat()
            contentDescription = "ARIYA Floating Assistant"
        }
        val orbSize = dp(54)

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

        // Compact Assistant Panel
        val panelBg = GradientDrawable().apply {
            setColor(Color.parseColor("#EE0C1329"))
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.parseColor("#22D3EE"))
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg
            setPadding(dp(14), dp(12), dp(14), dp(12))
            visibility = View.GONE
        }

        // Top Header with Minimize & Close
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTxt = TextView(this).apply {
            text = "ARIYA V3.0"
            setTextColor(Color.parseColor("#22D3EE"))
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

        // Voice Shortcut Button (Opens foreground Voice AI; never records silently)
        val voiceBtnBg = GradientDrawable().apply {
            setColor(Color.parseColor("#8B5CF6"))
            cornerRadius = dp(12).toFloat()
        }
        val voiceBtn = Button(this).apply {
            text = "🎙 ভয়েস অ্যাসিস্ট্যান্ট"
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

        // Quick Text Command Input + Run
        val cmdInput = EditText(this).apply {
            hint = "কমান্ড লিখুন (যেমন: গ্যালারি খোলো)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            setSingleLine(true)
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) enableKeyboardFocus(true)
            }
            setOnClickListener { enableKeyboardFocus(true) }
        }
        val runCmdBtn = Button(this).apply {
            text = "চালান"
            isAllCaps = false
            setTextColor(Color.parseColor("#060916"))
            setBackgroundColor(Color.parseColor("#22D3EE"))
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
            LinearLayout.LayoutParams(dp(230), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )
        panel.addView(
            runCmdBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                topMargin = dp(6)
            }
        )

        // Quick App Navigation Shortcuts Row
        val shortcutsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val chatShortcut = createMiniChip("চ্যাট") {
            collapsePanel()
            openMainApp(AriyaRoutes.CHAT)
        }
        val screenShortcut = createMiniChip("স্ক্রিন") {
            collapsePanel()
            openMainApp(AriyaRoutes.SCREEN_INTELLIGENCE)
        }
        val controlShortcut = createMiniChip("কন্ট্রোল") {
            collapsePanel()
            openMainApp(AriyaRoutes.MOBILE_CONTROL)
        }
        shortcutsRow.addView(chatShortcut, LinearLayout.LayoutParams(0, dp(38), 1f))
        shortcutsRow.addView(screenShortcut, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) })
        shortcutsRow.addView(controlShortcut, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) })
        panel.addView(
            shortcutsRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )

        container.addView(orb, LinearLayout.LayoutParams(orbSize, orbSize))
        container.addView(panel)

        bubbleView = orb
        panelView = panel
        rootContainer = container

        runCatching {
            windowManager?.addView(container, params)
        }.onFailure { e ->
            Log.e(TAG, "Failed to add floating bubble view", e)
            stopSelf()
        }
    }

    private fun createMiniChip(label: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#141E3E"))
            cornerRadius = dp(10).toFloat()
            setStroke(dp(1), Color.parseColor("#263563"))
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
            "গ্যালারি" in command || "gallery" in lower -> {
                val (_, msg) = actionEngine.openGalleryIntent()
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "ক্যামেরা" in command || "camera" in lower -> {
                val (_, msg) = actionEngine.openCameraIntent()
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "সেটিংস" in command || "settings" in lower -> {
                val (_, msg) = actionEngine.openSystemSettings(command)
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            "হোয়াটসঅ্যাপ খোলো" in command || "open whatsapp" in lower -> {
                val (_, msg) = actionEngine.openAppByQuery("whatsapp")
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                collapsePanel()
            }
            else -> {
                collapsePanel()
                openMainApp(AriyaRoutes.CHAT, quickCommand = command)
            }
        }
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
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.ariya.FLOATING_START"
        const val ACTION_STOP = "com.example.ariya.FLOATING_STOP"
        const val EXTRA_NAV_ROUTE = "extra_nav_route"
        const val EXTRA_AUTO_LISTEN = "extra_auto_listen"
        const val EXTRA_QUICK_COMMAND = "extra_quick_command"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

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
