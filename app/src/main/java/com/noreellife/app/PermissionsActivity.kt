package com.noreellife.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

/**
 * Step-by-step permission guide. One permission at a time: what it is for,
 * whether it is on, and whether that feature can run.
 *
 * Android will not turn these on for us. Each button opens the system page.
 * On a Vivo phone, also turn on Autostart so the service is not killed.
 */
class PermissionsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_permissions)

        findViewById<Button>(R.id.buttonAccessibility).setOnClickListener {
            PermissionHelper.openAccessibilitySettings(this)
        }
        findViewById<Button>(R.id.buttonNotificationListener).setOnClickListener {
            PermissionHelper.openNotificationListenerSettings(this)
        }
        findViewById<Button>(R.id.buttonOverlay).setOnClickListener {
            PermissionHelper.openOverlaySettings(this)
        }
        findViewById<Button>(R.id.buttonPostNotifications).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    33
                )
            }
        }
        findViewById<Button>(R.id.buttonBack).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        val a11y = PermissionHelper.isAccessibilityOn(this)
        val notify = PermissionHelper.isNotificationListenerOn(this)
        val overlay = PermissionHelper.canDrawOverlay(this)
        val post = PermissionHelper.canPostNotifications(this)

        showStep(
            R.id.statusAccessibility,
            R.id.featureAccessibility,
            a11y,
            R.string.feature_a11y_on,
            R.string.feature_a11y_off
        )
        showStep(
            R.id.statusNotificationListener,
            R.id.featureNotification,
            notify,
            R.string.feature_notify_on,
            R.string.feature_notify_off
        )
        showStep(
            R.id.statusOverlay,
            R.id.featureOverlay,
            overlay,
            R.string.feature_overlay_on,
            R.string.feature_overlay_off
        )
        showStep(
            R.id.statusPostNotifications,
            R.id.featurePostNotifications,
            post,
            R.string.feature_post_on,
            R.string.feature_post_off
        )

        val focus = intent.getStringExtra(EXTRA_FOCUS)
        val banner = findViewById<TextView>(R.id.textNeededBanner)
        val why = when (focus) {
            PermissionHelper.FOCUS_ACCESSIBILITY -> getString(R.string.needed_accessibility)
            PermissionHelper.FOCUS_NOTIFICATION -> getString(R.string.needed_notification)
            PermissionHelper.FOCUS_OVERLAY -> getString(R.string.needed_overlay)
            else -> ""
        }
        if (why.isNotEmpty()) {
            banner.visibility = View.VISIBLE
            banner.text = why
        } else {
            banner.visibility = View.GONE
        }

        val next = when {
            focus == PermissionHelper.FOCUS_ACCESSIBILITY && !a11y ->
                getString(R.string.next_step_accessibility)
            focus == PermissionHelper.FOCUS_NOTIFICATION && !notify ->
                getString(R.string.next_step_notification)
            focus == PermissionHelper.FOCUS_OVERLAY && !overlay ->
                getString(R.string.next_step_overlay)
            !a11y -> getString(R.string.next_step_accessibility)
            !notify -> getString(R.string.next_step_notification)
            !overlay -> getString(R.string.next_step_overlay)
            !post -> getString(R.string.next_step_post)
            else -> getString(R.string.next_step_done)
        }
        findViewById<TextView>(R.id.textCurrentStep).text = next
    }

    private fun showStep(
        statusId: Int,
        featureId: Int,
        on: Boolean,
        available: Int,
        waiting: Int
    ) {
        findViewById<TextView>(statusId).text =
            getString(if (on) R.string.permission_on else R.string.permission_off)
        findViewById<TextView>(featureId).text = getString(if (on) available else waiting)
    }

    companion object {
        const val EXTRA_FOCUS = "focus"
    }
}
