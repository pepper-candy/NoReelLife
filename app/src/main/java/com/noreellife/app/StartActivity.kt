package com.noreellife.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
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
import com.google.android.material.switchmaterial.SwitchMaterial

/** Start screen: session setup, permissions ticks, Start session. */
class StartActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs
    private lateinit var session: SessionController
    private lateinit var durationLabel: TextView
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
        durationLabel = findViewById(R.id.textDuration)

        findViewById<MaterialButton>(R.id.buttonMinus).setOnClickListener {
            prefs.durationMinutes = prefs.durationMinutes - 1
            showDuration()
        }
        findViewById<MaterialButton>(R.id.buttonPlus).setOnClickListener {
            prefs.durationMinutes = prefs.durationMinutes + 1
            showDuration()
        }
        bindSwitch(R.id.checkStories, prefs.allowStories) { prefs.allowStories = it }
        bindSwitch(R.id.checkDms, prefs.allowDms) { prefs.allowDms = it }
        bindSwitch(R.id.checkOpeningReels, prefs.allowOpeningReels) { prefs.allowOpeningReels = it }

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
            startActivity(Intent(this, InceptionActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.buttonSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.buttonOtherApps).setOnClickListener {
            startActivity(Intent(this, OtherAppsActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.buttonStartOtherApp).setOnClickListener {
            startOtherAppSessionFromScreen()
        }
        findViewById<MaterialButton>(R.id.buttonCopySnapshot).setOnClickListener {
            copyLatestSnapshot()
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
        loadSetup()
        showChosenOtherApp()
        showStatus()
        handler.removeCallbacks(refresh)
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun startSessionFromScreen() {
        requestPostNotificationsIfNeeded()
        session.startSession()
        showStatus()
        Toast.makeText(this, R.string.session_started, Toast.LENGTH_SHORT).show()
    }

    private fun startOtherAppSessionFromScreen() {
        val packageName = prefs.otherAppPackage
        val label = prefs.otherAppLabel
        if (packageName.isBlank()) {
            startActivity(Intent(this, OtherAppsActivity::class.java))
            return
        }
        requestPostNotificationsIfNeeded()
        session.startOtherAppSession(packageName, label)
        showStatus()
        Toast.makeText(this, R.string.session_started, Toast.LENGTH_SHORT).show()
    }

    private fun requestPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && !PermissionHelper.canPostNotifications(this)) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                33
            )
        }
    }

    private fun loadSetup() {
        showDuration()
        setSwitch(R.id.checkStories, prefs.allowStories)
        setSwitch(R.id.checkDms, prefs.allowDms)
        setSwitch(R.id.checkOpeningReels, prefs.allowOpeningReels)
    }

    private fun showDuration() {
        durationLabel.text = getString(R.string.duration_minutes, prefs.durationMinutes)
    }

    private fun bindSwitch(id: Int, current: Boolean, onChange: (Boolean) -> Unit) {
        val box = findViewById<SwitchMaterial>(id)
        box.isChecked = current
        box.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }

    private fun setSwitch(id: Int, value: Boolean) {
        val box = findViewById<SwitchMaterial>(id)
        if (box.isChecked != value) {
            box.isChecked = value
        }
    }

    private fun showStatus() {
        showTick(R.id.iconA11y, PermissionHelper.isAccessibilityOn(this))
        showTick(R.id.iconNotify, PermissionHelper.isNotificationListenerOn(this))
        showTick(R.id.iconOverlay, PermissionHelper.canDrawOverlay(this))

        val running = prefs.sessionIsActive()
        val status = if (running) {
            val remaining = prefs.remainingMillis()
            val minutes = remaining / 60_000L
            val seconds = (remaining % 60_000L) / 1000L
            if (prefs.sessionIsInstagram()) {
                getString(R.string.session_running, minutes, seconds)
            } else {
                val name = prefs.sessionTargetLabel.ifBlank { prefs.otherAppLabel }
                getString(R.string.session_running_for, minutes, seconds, name)
            }
        } else {
            getString(R.string.session_idle)
        }
        findViewById<TextView>(R.id.textSessionStatus).text = status
        findViewById<MaterialButton>(R.id.buttonStartSession).visibility =
            if (running) View.GONE else View.VISIBLE
        findViewById<MaterialButton>(R.id.buttonStopSession).visibility =
            if (running) View.VISIBLE else View.GONE
        findViewById<MaterialButton>(R.id.buttonStartOtherApp).visibility =
            if (running || !prefs.hasChosenOtherApp()) View.GONE else View.VISIBLE

        val showSnapshots = prefs.debugSnapshots
        findViewById<View>(R.id.cardDebug).visibility =
            if (showSnapshots) View.VISIBLE else View.GONE
        if (showSnapshots) {
            val snapshot = prefs.debugLatest
            findViewById<TextView>(R.id.textDebugSnapshot).text =
                snapshot.ifBlank { getString(R.string.debug_snapshot_empty) }
        }
    }

    private fun showChosenOtherApp() {
        val card = findViewById<View>(R.id.cardOtherApp)
        val packageName = prefs.otherAppPackage
        if (packageName.isBlank()) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        findViewById<TextView>(R.id.textOtherAppName).text =
            prefs.otherAppLabel.ifBlank { packageName }
        val icon = InstalledApps.loadIcon(this, packageName)
        findViewById<ImageView>(R.id.imageChosenOtherApp).setImageDrawable(
            icon ?: getDrawable(R.drawable.ic_app_icon)
        )
    }

    private fun copyLatestSnapshot() {
        val snapshot = prefs.debugLatest
        if (snapshot.isBlank()) {
            Toast.makeText(this, R.string.debug_snapshot_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("NoReelLife snapshot", snapshot))
        Toast.makeText(this, R.string.debug_snapshot_copied, Toast.LENGTH_SHORT).show()
    }

    private fun showTick(id: Int, on: Boolean) {
        val icon = findViewById<ImageView>(id)
        icon.setImageResource(if (on) R.drawable.ic_status_on else R.drawable.ic_status_off)
        icon.contentDescription = getString(if (on) R.string.permission_ready else R.string.permission_needed)
    }
}
