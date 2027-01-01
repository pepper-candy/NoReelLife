package com.noreellife.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Checks each special permission on its own.
 *
 * A session can start even if some of these are off.
 * Only the matching feature is skipped.
 *
 * A normal app cannot turn these on by itself. The user has to tap Allow.
 */
object PermissionHelper {

    const val FOCUS_ACCESSIBILITY = "accessibility"
    const val FOCUS_NOTIFICATION = "notification"
    const val FOCUS_OVERLAY = "overlay"

    fun canDrawOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    /**
     * True if NoReelLife's accessibility service is enabled.
     * Checks the connected service, the secure setting, and the enabled list.
     */
    fun isAccessibilityOn(context: Context): Boolean {
        if (InstagramGuardService.isConnected()) return true

        val pkg = context.packageName
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        if (!enabled.isNullOrBlank() && settingNamesThisService(pkg, enabled)) {
            return true
        }

        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val service = info.resolveInfo?.serviceInfo ?: return@any false
                service.packageName == pkg && nameLooksLikeGuard(service.name)
            }
    }

    private fun settingNamesThisService(pkg: String, enabled: String): Boolean {
        val full = ComponentName(pkg, InstagramGuardService::class.java.name).flattenToString()
        val shortName = ComponentName(pkg, ".InstagramGuardService").flattenToString()
        return enabled.split(':').any { raw ->
            val entry = raw.trim()
            if (entry.isEmpty()) return@any false
            entry.equals(full, ignoreCase = true) ||
                entry.equals(shortName, ignoreCase = true) ||
                entry.equals("$pkg/.InstagramGuardService", ignoreCase = true) ||
                entry.equals("$pkg/${InstagramGuardService::class.java.name}", ignoreCase = true) ||
                (entry.contains(pkg, ignoreCase = true) &&
                    entry.contains("InstagramGuardService", ignoreCase = true))
        }
    }

    private fun nameLooksLikeGuard(name: String): Boolean {
        return name == InstagramGuardService::class.java.name ||
            name.endsWith(".InstagramGuardService") ||
            name == ".InstagramGuardService"
    }

    fun isNotificationListenerOn(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        )
        return granted == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** Open the permissions page. Highlight one permission if a feature needed it. */
    fun openGuide(context: Context, focus: String? = null) {
        val intent = Intent(context, PermissionsActivity::class.java)
        if (focus != null) {
            intent.putExtra(PermissionsActivity.EXTRA_FOCUS, focus)
        }
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openNotificationListenerSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
