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
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat

/**
 * Watches the session clock. If Display over other apps is on, it also
 * draws a screen border with the remaining time.
 *
 * If that permission is off, the border is skipped. The clock still runs.
 * The overlay does not eat taps. It is a soft reminder, not a lock.
 *
 * When time is up, it asks the session to send the user to the Android
 * home screen. That is not a force-stop.
 */
class OverlayTimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: AppPrefs
    private var windowManager: WindowManager? = null
    private var overlayView: OverlayTimerView? = null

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
            overlayView?.remainingText = formatTime(remaining)
            overlayView?.guideText = SessionUiState.guideMessage
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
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
            // If the session notification is blocked, keep trying to show the overlay anyway.
        }
    }

    private fun showOverlay() {
        if (overlayView != null) return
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
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            windowManager?.addView(view, params)
            overlayView = view
        } catch (_: Exception) {
            overlayView = null
        }
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
            // Already gone.
        }
        overlayView = null
    }

    private fun formatTime(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return getString(R.string.overlay_time, minutes, seconds)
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

        fun start(context: Context) {
            val intent = Intent(context, OverlayTimerService::class.java)
            ContextCompatStart.start(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayTimerService::class.java))
        }
    }
}

/** Tiny helper so OverlayTimerService does not need extra libraries. */
private object ContextCompatStart {
    fun start(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
