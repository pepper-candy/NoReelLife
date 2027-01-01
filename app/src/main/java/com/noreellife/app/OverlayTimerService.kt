package com.noreellife.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat

/**
 * Session reminder overlay: a pass-through top alert bar, plus a small
 * floating clock the user can drag. Not a lock. Does not force-stop Instagram.
 */
class OverlayTimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: AppPrefs
    private var windowManager: WindowManager? = null
    private var borderView: OverlayTimerView? = null
    private var clockView: View? = null
    private var clockParams: WindowManager.LayoutParams? = null
    private var coverView: View? = null
    private var coverParams: WindowManager.LayoutParams? = null
    private val lastCover = Rect()
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragParamX = 0
    private var dragParamY = 0

    private val tick = object : Runnable {
        override fun run() {
            val remaining = prefs.remainingMillis()
            if (!prefs.sessionIsActive()) {
                if (prefs.sessionRunning && remaining <= 0L) {
                    SessionController(this@OverlayTimerService).endBecauseTimeUp()
                } else {
                    stopSelf()
                }
                return
            }
            updateClock(remaining)
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        instance = this
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            hideOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startInForeground()
        if (prefs.overlayTimerIsSoftReminder && PermissionHelper.canDrawOverlay(this)) {
            showOverlay()
        } else {
            hideOverlay()
        }
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        hideOverlay()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun startInForeground() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Keep going even if the session notice is blocked.
        }
    }

    private fun showOverlay() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm
        showBorder(wm)
        showClock(wm)
    }

    private fun showBorder(wm: WindowManager) {
        if (borderView != null) return
        val view = OverlayTimerView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
        } else if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            wm.addView(view, params)
            borderView = view
            view.setRemaining(prefs.remainingMillis(), sessionTotalMillis())
        } catch (_: Exception) {
            borderView = null
        }
    }

    private fun showClock(wm: WindowManager) {
        if (clockView != null) return
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_clock, null)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        if (prefs.hasSavedClockSpot()) {
            params.x = prefs.clockX
            params.y = prefs.clockY
        } else {
            params.x = defaultClockX()
            params.y = defaultClockY()
        }
        view.setOnTouchListener { _, event -> onClockTouch(event) }
        try {
            wm.addView(view, params)
            clockView = view
            clockParams = params
            updateClock(prefs.remainingMillis())
        } catch (_: Exception) {
            clockView = null
            clockParams = null
        }
    }

    private fun onClockTouch(event: MotionEvent): Boolean {
        val params = clockParams ?: return false
        val wm = windowManager ?: return false
        val view = clockView ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragStartX = event.rawX
                dragStartY = event.rawY
                dragParamX = params.x
                dragParamY = params.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                params.x = dragParamX + (event.rawX - dragStartX).toInt()
                params.y = dragParamY + (event.rawY - dragStartY).toInt()
                try {
                    wm.updateViewLayout(view, params)
                } catch (_: Exception) {
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                prefs.clockX = params.x
                prefs.clockY = params.y
                return true
            }
        }
        return false
    }

    private fun updateClock(remaining: Long) {
        borderView?.setRemaining(remaining, sessionTotalMillis())
        val view = clockView ?: return
        view.findViewById<TextView>(R.id.textClock).text = formatTime(remaining)
        val guide = view.findViewById<TextView>(R.id.textGuide)
        val message = SessionUiState.guideMessage
        if (message.isNullOrBlank()) {
            guide.visibility = View.GONE
        } else {
            guide.visibility = View.VISIBLE
            guide.text = message
        }
    }

    private fun showFeedCoverInternal(bounds: Rect): Boolean {
        if (!PermissionHelper.canDrawOverlay(this)) return false
        if (bounds.height() < dp(24)) return false
        val wm = windowManager ?: (getSystemService(WINDOW_SERVICE) as WindowManager).also {
            windowManager = it
        }
        val existing = coverView
        val params = coverParams
        if (existing != null && params != null) {
            if (bounds == lastCover) return true
            FeedCover.place(params, bounds)
            try {
                wm.updateViewLayout(existing, params)
                lastCover.set(bounds)
                return true
            } catch (_: Exception) {
            }
        }
        hideFeedCoverInternal()
        val view = View(this)
        FeedCover.bind(view)
        val next = FeedCover.params(wm, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, bounds)
        return try {
            wm.addView(view, next)
            coverView = view
            coverParams = next
            lastCover.set(bounds)
            restackClock(wm)
            true
        } catch (_: Exception) {
            if (Build.VERSION.SDK_INT >= 31) {
                next.flags = next.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            }
            try {
                wm.addView(view, next)
                coverView = view
                coverParams = next
                lastCover.set(bounds)
                restackClock(wm)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun restackClock(wm: WindowManager) {
        val clock = clockView ?: return
        val params = clockParams ?: return
        try {
            wm.removeView(clock)
            wm.addView(clock, params)
        } catch (_: Exception) {
        }
    }

    private fun hideFeedCoverInternal() {
        val view = coverView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        coverView = null
        coverParams = null
        lastCover.setEmpty()
    }

    private fun hideOverlay() {
        hideFeedCoverInternal()
        val wm = windowManager
        try {
            borderView?.let { wm?.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            clockView?.let { wm?.removeView(it) }
        } catch (_: Exception) {
        }
        borderView = null
        clockView = null
        clockParams = null
    }

    private fun defaultClockX(): Int {
        val size = dp(56)
        val margin = dp(16)
        return resources.displayMetrics.widthPixels - size - margin
    }

    // Right side, below the status bar and camera cutout. Not top-center.
    private fun defaultClockY(): Int {
        return statusBarHeight() + dp(12)
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(48)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun sessionTotalMillis(): Long {
        return prefs.durationMinutes * 60_000L
    }

    private fun formatTime(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return getString(R.string.overlay_clock_time, minutes, seconds)
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, StartActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.session_notification_title))
            .setContentText(getString(R.string.session_notification_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.session_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "noreellife_session"
        private const val NOTIFICATION_ID = 41
        private const val ACTION_STOP = "com.noreellife.app.STOP_OVERLAY"

        @Volatile
        private var instance: OverlayTimerService? = null

        fun start(context: Context) {
            val intent = Intent(context, OverlayTimerService::class.java)
            ContextCompatStart.start(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayTimerService::class.java))
        }

        fun showFeedCover(bounds: Rect): Boolean {
            return instance?.showFeedCoverInternal(bounds) ?: false
        }

        fun hideFeedCover() {
            instance?.hideFeedCoverInternal()
        }
    }
}

private object ContextCompatStart {
    fun start(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
