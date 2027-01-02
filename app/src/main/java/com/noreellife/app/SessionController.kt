package com.noreellife.app

import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Starts and stops a session using the saved duration and allowed choices.
 *
 * Missing permissions do not block starting. Each feature runs only if
 * its own permission is on.
 *
 * When time is up, this opens NoReelLife again. That is not a force-stop.
 * Instagram or the other app may keep running in the background.
 */
class SessionController(private val context: Context) {

    private val prefs = AppPrefs(context)

    fun startSession() {
        prefs.sessionTargetPackage = AppPrefs.INSTAGRAM_PACKAGE
        prefs.sessionTargetLabel = context.getString(R.string.instagram_label)
        prefs.startSessionClock()
        OverlayTimerService.start(context)
        openInstagram()
    }

    /**
     * Timer-only session for a chosen installed app.
     * Does not use Instagram screen detection, Reels warnings,
     * the home-feed cover, or notification hiding.
     */
    fun startOtherAppSession(packageName: String, label: String) {
        prefs.otherAppPackage = packageName
        prefs.otherAppLabel = label
        prefs.sessionTargetPackage = packageName
        prefs.sessionTargetLabel = label
        prefs.startSessionClock()
        OverlayTimerService.start(context)
        openPackage(packageName)
    }

    fun stopSession() {
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        InstagramGuardService.hideWarning()
        InstagramGuardService.hideFeedCover()
        InstagramGuardService.hideDebugFlag()
    }

    /**
     * Called when the timer reaches zero.
     *
     * What this does: bring NoReelLife back to the front.
     * What this cannot do: force-stop Instagram or the other app.
     */
    fun endBecauseTimeUp() {
        if (!prefs.sessionRunning) return
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        InstagramGuardService.hideWarning()
        InstagramGuardService.hideFeedCover()
        InstagramGuardService.hideDebugFlag()
        openNoReelLife()
    }

    private fun openInstagram() {
        val launch = InstalledApps.launchIntent(context, AppPrefs.INSTAGRAM_PACKAGE)
            ?: InstalledApps.launchIntent(context, AppPrefs.INSTAGRAM_LITE_PACKAGE)
        if (launch == null) {
            Toast.makeText(context, R.string.instagram_missing, Toast.LENGTH_SHORT).show()
            return
        }
        context.startActivity(launch)
    }

    private fun openPackage(packageName: String) {
        val launch = InstalledApps.launchIntent(context, packageName)
        if (launch == null) {
            Toast.makeText(context, R.string.other_app_missing, Toast.LENGTH_SHORT).show()
            return
        }
        context.startActivity(launch)
    }

    private fun openNoReelLife() {
        val intent = Intent(context, StartActivity::class.java)
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        )
        context.startActivity(intent)
    }
}
