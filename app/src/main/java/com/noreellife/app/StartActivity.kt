package com.noreellife.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Start screen. Shows the app name, saved choices, permissions, and Start session.
 */
class StartActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs
    private lateinit var session: SessionController
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            showStatus()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_start)

        prefs = AppPrefs(this)
        session = SessionController(this)
        prefs.saveDefaultsIfNeeded()

        findViewById<Button>(R.id.buttonStartSession).setOnClickListener {
            startSessionFromScreen()
        }
        findViewById<Button>(R.id.buttonStopSession).setOnClickListener {
            session.stopSession()
            showStatus()
        }
        findViewById<Button>(R.id.buttonPermissions).setOnClickListener {
            startActivity(Intent(this, PermissionsActivity::class.java))
        }
        findViewById<Button>(R.id.buttonSetup).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        findViewById<Button>(R.id.buttonSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (prefs.sessionRunning && prefs.remainingMillis() <= 0L) {
            session.endBecauseTimeUp()
        }
        if (prefs.sessionIsActive()) {
            OverlayTimerService.start(this)
        }
        showStatus()
        handler.removeCallbacks(refresh)
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun startSessionFromScreen() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !PermissionHelper.canPostNotifications(this)) {
            androidx.core.app.ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                33
            )
        }
        if (!PermissionHelper.hasRequiredControls(this)) {
            Toast.makeText(this, R.string.need_permissions_first, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, PermissionsActivity::class.java))
            return
        }
        val started = session.startSession()
        if (!started) {
            Toast.makeText(this, R.string.need_permissions_first, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, PermissionsActivity::class.java))
            return
        }
        showStatus()
        Toast.makeText(this, R.string.session_started, Toast.LENGTH_SHORT).show()
    }

    private fun showStatus() {
        findViewById<TextView>(R.id.textSummary).text = prefs.summaryText()
        findViewById<TextView>(R.id.textPermissionStatus).text = permissionSummary()

        val running = prefs.sessionIsActive()
        val status = if (running) {
            val remaining = prefs.remainingMillis()
            val minutes = remaining / 60_000L
            val seconds = (remaining % 60_000L) / 1000L
            getString(R.string.session_running, minutes, seconds)
        } else {
            getString(R.string.session_idle)
        }
        findViewById<TextView>(R.id.textSessionStatus).text = status
        findViewById<Button>(R.id.buttonStartSession).isEnabled = !running
        findViewById<Button>(R.id.buttonStopSession).isEnabled = running
    }

    private fun permissionSummary(): String {
        val a11y = onOff(PermissionHelper.isAccessibilityOn(this))
        val notify = onOff(PermissionHelper.isNotificationListenerOn(this))
        val overlay = onOff(PermissionHelper.canDrawOverlay(this))
        return getString(R.string.permission_summary, a11y, notify, overlay)
    }

    private fun onOff(value: Boolean): String {
        return getString(if (value) R.string.permission_on else R.string.permission_off)
    }
}
