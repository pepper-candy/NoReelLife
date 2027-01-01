package com.noreellife.app

import android.content.Context
import android.content.Intent

/**
 * Starts and stops a session using the saved duration and allowed choices.
 *
 * When time is up, this sends the user to the Android home screen.
 * That leaves Instagram on screen. It does NOT force-stop Instagram.
 * Instagram may keep running in the background. A normal app is not
 * allowed to force-stop another app.
 */
class SessionController(private val context: Context) {

    private val prefs = AppPrefs(context)

    fun startSession(): Boolean {
        if (!PermissionHelper.isAccessibilityOn(context) ||
            !PermissionHelper.isNotificationListenerOn(context) ||
            !PermissionHelper.canDrawOverlay(context)
        ) {
            return false
        }
        prefs.startSessionClock()
        OverlayTimerService.start(context)
        return true
    }

    fun stopSession() {
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        SessionUiState.guideMessage = null
    }

    /**
     * Called when the timer reaches zero.
     *
     * What this does: press Home (or open the Android home screen) so Instagram
     * is no longer in front of the user.
     *
     * What this cannot do: force-stop Instagram, kill its process, or stop it
     * from running in the background.
     */
    fun endBecauseTimeUp() {
        if (!prefs.sessionRunning) return
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        SessionUiState.guideMessage = null
        leaveInstagramToHomeScreen()
    }

    fun leaveInstagramToHomeScreen() {
        // Strongest allowed way: the Accessibility Home action, same as tapping Home.
        val usedAccessibility = InstagramGuardService.goToHomeScreen()
        if (usedAccessibility) return

        // Backup if the accessibility service is not connected right now.
        val home = Intent(Intent.ACTION_MAIN)
        home.addCategory(Intent.CATEGORY_HOME)
        home.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(home)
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
