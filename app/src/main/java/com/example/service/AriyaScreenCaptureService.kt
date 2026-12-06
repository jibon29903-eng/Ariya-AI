package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.AriyaConstants
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.ErrorCatalog
import com.example.domain.model.ErrorType
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AriyaScreenCaptureSvc"
private const val CHANNEL_ID = "ariya_screen_share_channel"
private const val NOTIFICATION_ID = 2040

class AriyaScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var screenWidth = 720
    private var screenHeight = 1280
    private var screenDensity = DisplayMetrics.DENSITY_DEFAULT
    private var lastFrameCapturedAtMs = 0L

    private fun currentLang(): AppLanguage = runBlocking {
        withTimeoutOrNull(150L) {
            UserPreferencesRepository(applicationContext).preferences.first().language
        } ?: AppLanguage.BENGALI
    }

    private fun loc(lang: AppLanguage, bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "MediaProjection stopped by system or user")
            cleanupProjectionResources()
            _isSharing.value = false
            stopForegroundCompat()
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val lang = currentLang()
        when (intent?.action) {
            AriyaConstants.ACTION_EMERGENCY_STOP_ALL,
            ACTION_STOP -> {
                _lastError.value = null
                _lastErrorType.value = null
                _isSecureScreenBlocked.value = false
                cleanupProjectionResources()
                _isSharing.value = false
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    _lastErrorType.value = ErrorType.PROJECTION_DENIED
                    _lastError.value = ErrorCatalog.resolve(ErrorType.PROJECTION_DENIED, lang).message
                    _isSharing.value = false
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundWithNotification(lang)
                startProjection(resultCode, resultData, lang)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithNotification(lang: AppLanguage) {
        val notification = buildNotification(lang)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun startProjection(resultCode: Int, resultData: Intent, lang: AppLanguage) {
        cleanupProjectionResources()
        _lastError.value = null

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = manager.getMediaProjection(resultCode, resultData)
            if (projection == null) {
                _lastError.value = loc(
                    lang,
                    "MediaProjection শুরু করা যায়নি।",
                    "Could not start MediaProjection.",
                    "تعذر بدء مشاركة الشاشة."
                )
                _isSharing.value = false
                stopForegroundCompat()
                stopSelf()
                return
            }

            mediaProjection = projection
            projection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

            resolveCaptureDimensions()
            val thread = HandlerThread("AriyaScreenCaptureThread").apply { start() }
            val handler = Handler(thread.looper)
            captureThread = thread
            captureHandler = handler

            val reader = ImageReader.newInstance(
                screenWidth,
                screenHeight,
                PixelFormat.RGBA_8888,
                2
            )
            reader.setOnImageAvailableListener({ imgReader ->
                val image = runCatching { imgReader.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastFrameCapturedAtMs >= 900L || _latestScreenshot.value == null) {
                        val planes = image.planes
                        if (planes.isNotEmpty()) {
                            val buffer = planes[0].buffer
                            val pixelStride = planes[0].pixelStride
                            val rowStride = planes[0].rowStride
                            val rowPadding = rowStride - pixelStride * screenWidth
                            val tempBitmap = Bitmap.createBitmap(
                                screenWidth + rowPadding / pixelStride,
                                screenHeight,
                                Bitmap.Config.ARGB_8888
                            )
                            tempBitmap.copyPixelsFromBuffer(buffer)
                            val cropped = Bitmap.createBitmap(tempBitmap, 0, 0, screenWidth, screenHeight)
                            if (cropped != tempBitmap) {
                                tempBitmap.recycle()
                            }
                            if (isFrameBlackOrBlocked(cropped)) {
                                _isSecureScreenBlocked.value = true
                                _lastErrorType.value = ErrorType.SECURE_SCREEN_BLOCKED
                                _lastError.value = ErrorCatalog.resolve(ErrorType.SECURE_SCREEN_BLOCKED, lang).message
                            } else {
                                _isSecureScreenBlocked.value = false
                                _lastErrorType.value = null
                                _latestScreenshot.value = cropped
                            }
                            lastFrameCapturedAtMs = now
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Frame conversion error", e)
                } finally {
                    image.close()
                }
            }, handler)
            imageReader = reader

            virtualDisplay = projection.createVirtualDisplay(
                "AriyaScreenView",
                screenWidth,
                screenHeight,
                screenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )
            _isSharing.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            _lastError.value = loc(
                lang,
                "স্ক্রিন শেয়ারিং ব্যর্থ হয়েছে: ${e.localizedMessage.orEmpty()}",
                "Screen sharing failed: ${e.localizedMessage.orEmpty()}",
                "فشلت مشاركة الشاشة: ${e.localizedMessage.orEmpty()}"
            )
            cleanupProjectionResources()
            _isSharing.value = false
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun resolveCaptureDimensions() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val rawWidth: Int
        val rawHeight: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            rawWidth = bounds.width()
            rawHeight = bounds.height()
            screenDensity = resources.configuration.densityDpi
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            rawWidth = metrics.widthPixels
            rawHeight = metrics.heightPixels
            screenDensity = metrics.densityDpi
        }

        val maxDim = 960
        val scale = minOf(1f, maxDim.toFloat() / maxOf(rawWidth, rawHeight).coerceAtLeast(1))
        screenWidth = (rawWidth * scale).toInt().coerceAtLeast(360)
        screenHeight = (rawHeight * scale).toInt().coerceAtLeast(640)
    }

    private fun cleanupProjectionResources() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { imageReader?.close() }
        imageReader = null

        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
        lastFrameCapturedAtMs = 0L
    }

    private fun buildNotification(lang: AppLanguage): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            10,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, AriyaScreenCaptureService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            11,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                loc(
                    lang,
                    "ARIYA AI স্ক্রিন ভিউ চালু আছে",
                    "ARIYA AI Screen View Active",
                    "عرض شاشة ARIYA AI نشط"
                )
            )
            .setContentText(
                loc(
                    lang,
                    "আপনার সম্মতিতে স্ক্রিন বিশ্লেষণ প্রস্তুত। বন্ধ করতে Stop চাপুন।",
                    "Screen analysis ready with your consent. Tap Stop to end.",
                    "تحليل الشاشة جاهز بموافقتك. اضغط إيقاف للإنهاء."
                )
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(
                0,
                loc(lang, "বন্ধ করুন (Stop)", "Stop", "إيقاف"),
                stopPending
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ARIYA Screen View",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Visible status notification while ARIYA Screen View is active"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        cleanupProjectionResources()
        _isSharing.value = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.ariya.ACTION_START_SCREEN_SHARE"
        const val ACTION_STOP = "com.example.ariya.ACTION_STOP_SCREEN_SHARE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _isSharing = MutableStateFlow(false)
        val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

        private val _latestScreenshot = MutableStateFlow<Bitmap?>(null)
        val latestScreenshot: StateFlow<Bitmap?> = _latestScreenshot.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        private val _lastErrorType = MutableStateFlow<ErrorType?>(null)
        val lastErrorType: StateFlow<ErrorType?> = _lastErrorType.asStateFlow()

        private val _isSecureScreenBlocked = MutableStateFlow(false)
        val isSecureScreenBlocked: StateFlow<Boolean> = _isSecureScreenBlocked.asStateFlow()

        fun isFrameBlackOrBlocked(bitmap: Bitmap): Boolean {
            if (bitmap.width <= 0 || bitmap.height <= 0) return true
            val stepX = (bitmap.width / 8).coerceAtLeast(1)
            val stepY = (bitmap.height / 8).coerceAtLeast(1)
            var nonBlackSamples = 0
            var y = stepY / 2
            while (y < bitmap.height) {
                var x = stepX / 2
                while (x < bitmap.width) {
                    val px = bitmap.getPixel(x, y)
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF
                    if (r > 6 || g > 6 || b > 6) {
                        nonBlackSamples++
                        if (nonBlackSamples >= 2) return false
                    }
                    x += stepX
                }
                y += stepY
            }
            return true
        }

        fun startSharing(context: Context, resultCode: Int, data: Intent) {
            _isSecureScreenBlocked.value = false
            _lastErrorType.value = null
            _lastError.value = null
            val intent = Intent(context, AriyaScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopSharing(context: Context) {
            val intent = Intent(context, AriyaScreenCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
            _isSharing.value = false
            _isSecureScreenBlocked.value = false
        }

        fun clearCapturedFrame() {
            _latestScreenshot.value = null
            _isSecureScreenBlocked.value = false
        }
    }
}
