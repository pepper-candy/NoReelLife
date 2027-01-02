package com.noreellife.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build

/**
 * Launchable apps visible through the MAIN/LAUNCHER query in the manifest.
 * That query is what Android 11+ needs in order to list installed apps.
 * Instagram package queries stay in the manifest as well.
 */
object InstalledApps {

    data class AppEntry(
        val packageName: String,
        val label: String,
        val icon: Drawable
    )

    fun listLaunchable(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = queryLaunchers(pm, launcher)
        val self = context.packageName
        val seen = HashSet<String>()
        val apps = ArrayList<AppEntry>(resolved.size)
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == self) continue
            if (!seen.add(pkg)) continue
            val label = info.loadLabel(pm).toString().ifBlank { pkg }
            val icon = try {
                info.loadIcon(pm)
            } catch (_: Exception) {
                continue
            } ?: continue
            apps.add(AppEntry(pkg, label, icon))
        }
        apps.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        return apps
    }

    fun loadIcon(context: Context, packageName: String): Drawable? {
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
    }

    fun launchIntent(context: Context, packageName: String): Intent? {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return null
        launch.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        return launch
    }

    private fun queryLaunchers(pm: PackageManager, launcher: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(
                launcher,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcher, 0)
        }
    }
}
