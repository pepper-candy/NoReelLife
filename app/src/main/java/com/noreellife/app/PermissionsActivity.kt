package com.noreellife.app

import android.Manifest
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton

/** Permission rows with a tick or empty circle. Each button opens the system page. */
class PermissionsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_permissions)

        findViewById<MaterialButton>(R.id.buttonAccessibility).setOnClickListener {
            PermissionHelper.openAccessibilitySettings(this)
        }
        findViewById<MaterialButton>(R.id.buttonNotificationListener).setOnClickListener {
            PermissionHelper.openNotificationListenerSettings(this)
        }
        findViewById<MaterialButton>(R.id.buttonOverlay).setOnClickListener {
            PermissionHelper.openOverlaySettings(this)
        }
        findViewById<MaterialButton>(R.id.buttonPostNotifications).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    33
                )
            }
        }
        findViewById<MaterialButton>(R.id.buttonBack).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.buttonVivoInfo).setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage(R.string.permission_vivo_note)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        val a11y = PermissionHelper.isAccessibilityOn(this)
        val notify = PermissionHelper.isNotificationListenerOn(this)
        val overlay = PermissionHelper.canDrawOverlay(this)
        val post = PermissionHelper.canPostNotifications(this)

        showRow(R.id.iconAccessibility, R.id.buttonAccessibility, a11y)
        showRow(R.id.iconNotification, R.id.buttonNotificationListener, notify)
        showRow(R.id.iconOverlay, R.id.buttonOverlay, overlay)
        showRow(R.id.iconPostNotifications, R.id.buttonPostNotifications, post)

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
    }

    private fun showRow(iconId: Int, buttonId: Int, on: Boolean) {
        val icon = findViewById<ImageView>(iconId)
        icon.setImageResource(if (on) R.drawable.ic_status_on else R.drawable.ic_status_off)
        icon.contentDescription = getString(if (on) R.string.permission_ready else R.string.permission_needed)

        val button = findViewById<MaterialButton>(buttonId)
        button.text = getString(if (on) R.string.open else R.string.allow)
        if (on) {
            button.backgroundTintList = ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
            button.setTextColor(ContextCompat.getColor(this, R.color.primary))
        } else {
            button.backgroundTintList = ContextCompat.getColorStateList(this, R.color.primary)
            button.setTextColor(ContextCompat.getColor(this, R.color.on_primary))
        }
    }

    companion object {
        const val EXTRA_FOCUS = "focus"
    }
}
