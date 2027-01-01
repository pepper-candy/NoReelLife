package com.noreellife.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.google.android.material.button.MaterialButton

/** Start screen: session status, permissions ticks, and Start session. */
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

        findViewById<MaterialButton>(R.id.buttonStartSession).setOnClickListener {
            startSessionFromScreen()
        }
        findViewById<MaterialButton>(R.id.buttonStopSession).setOnClickListener {
            session.stopSession()
            showStatus()
        }
        findViewById<View>(R.id.buttonPermissions).setOnClickListener {
            PermissionHelper.openGuide(this)
        }
        findViewById<MaterialButton>(R.id.buttonSetup).setOnClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.buttonSettings).setOnClickListener {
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
        if (Build.VERSION.SDK_INT >= 33 && !PermissionHelper.canPostNotifications(this)) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                33
            )
        }
        session.startSession()
        showStatus()
        Toast.makeText(this, R.string.session_started, Toast.LENGTH_SHORT).show()
    }

    private fun showStatus() {
        findViewById<TextView>(R.id.textSummary).text = prefs.shortSummary()
        showTick(R.id.iconA11y, PermissionHelper.isAccessibilityOn(this))
        showTick(R.id.iconNotify, PermissionHelper.isNotificationListenerOn(this))
        showTick(R.id.iconOverlay, PermissionHelper.canDrawOverlay(this))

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
        findViewById<MaterialButton>(R.id.buttonStartSession).visibility =
            if (running) View.GONE else View.VISIBLE
        findViewById<MaterialButton>(R.id.buttonStopSession).visibility =
            if (running) View.VISIBLE else View.GONE
    }

    private fun showTick(id: Int, on: Boolean) {
        val icon = findViewById<ImageView>(id)
        icon.setImageResource(if (on) R.drawable.ic_status_on else R.drawable.ic_status_off)
        icon.contentDescription = getString(if (on) R.string.permission_ready else R.string.permission_needed)
    }
}
