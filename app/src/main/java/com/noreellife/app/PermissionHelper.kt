package com.noreellife.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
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

    fun isAccessibilityOn(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val expected = InstagramGuardService::class.java.name
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val service = info.resolveInfo?.serviceInfo ?: return@any false
                service.packageName == context.packageName && service.name == expected
            }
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

    /**
     * Open the permissions page, and highlight one permission if the user
     * just tried a feature that needs it.
     */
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

    /** Plain list for the start screen: available vs waiting. */
    fun featureSummary(context: Context): String {
        val a11y = isAccessibilityOn(context)
        val notify = isNotificationListenerOn(context)
        val overlay = canDrawOverlay(context)
        return buildString {
            appendLine(
                if (a11y) {
                    context.getString(R.string.feature_a11y_on)
                } else {
                    context.getString(R.string.feature_a11y_off)
                }
            )
            appendLine(
                if (notify) {
                    context.getString(R.string.feature_notify_on)
                } else {
                    context.getString(R.string.feature_notify_off)
                }
            )
            append(
                if (overlay) {
                    context.getString(R.string.feature_overlay_on)
                } else {
                    context.getString(R.string.feature_overlay_off)
                }
            )
        }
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
