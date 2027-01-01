package com.noreellife.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

/**
 * Start screen. Shows the app name, saved choices, which features can run,
 * and Start session. A session can start even if some permissions are off.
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
            PermissionHelper.openGuide(this)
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
        if (Build.VERSION.SDK_INT >= 33 && !PermissionHelper.canPostNotifications(this)) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                33
            )
        }
        session.startSession()
        showStatus()
        Toast.makeText(this, R.string.session_started, Toast.LENGTH_LONG).show()
    }

    private fun showStatus() {
        findViewById<TextView>(R.id.textSummary).text = prefs.summaryText()
        findViewById<TextView>(R.id.textPermissionStatus).text =
            PermissionHelper.featureSummary(this)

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
}
