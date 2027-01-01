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
 * Instagram may keep running in the background.
 */
class SessionController(private val context: Context) {

    private val prefs = AppPrefs(context)

    fun startSession() {
        prefs.startSessionClock()
        OverlayTimerService.start(context)
        InstagramGuardService.showDebugFlag()
        openInstagram()
    }

    fun stopSession() {
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        SessionUiState.guideMessage = null
        InstagramGuardService.hideWarning()
        InstagramGuardService.hideFeedCover()
        InstagramGuardService.hideDebugFlag()
    }

    /**
     * Called when the timer reaches zero.
     *
     * What this does: bring NoReelLife back to the front.
     * What this cannot do: force-stop Instagram.
     */
    fun endBecauseTimeUp() {
        if (!prefs.sessionRunning) return
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        SessionUiState.guideMessage = null
        InstagramGuardService.hideWarning()
        InstagramGuardService.hideFeedCover()
        InstagramGuardService.hideDebugFlag()
        openNoReelLife()
    }

    private fun openInstagram() {
        val pm = context.packageManager
        val launch = pm.getLaunchIntentForPackage(AppPrefs.INSTAGRAM_PACKAGE)
            ?: pm.getLaunchIntentForPackage(AppPrefs.INSTAGRAM_LITE_PACKAGE)
        if (launch == null) {
            Toast.makeText(context, R.string.instagram_missing, Toast.LENGTH_SHORT).show()
            return
        }
        launch.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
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

/**
 * Tiny shared notes for the overlay, such as "go back to DMs".
 * This is only a reminder. It never blocks the home feed.
 */
object SessionUiState {
    @Volatile
    var guideMessage: String? = null
}
