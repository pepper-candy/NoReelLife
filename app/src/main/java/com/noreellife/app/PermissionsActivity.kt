package com.noreellife.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

/**
 * Asks for the special permissions, with plain instructions.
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
        showStatus(
            R.id.statusAccessibility,
            PermissionHelper.isAccessibilityOn(this)
        )
        showStatus(
            R.id.statusNotificationListener,
            PermissionHelper.isNotificationListenerOn(this)
        )
        showStatus(R.id.statusOverlay, PermissionHelper.canDrawOverlay(this))
        showStatus(R.id.statusPostNotifications, PermissionHelper.canPostNotifications(this))
    }

    private fun showStatus(id: Int, on: Boolean) {
        val view = findViewById<TextView>(id)
        view.text = getString(if (on) R.string.permission_on else R.string.permission_off)
    }
}
