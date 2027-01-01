package com.noreellife.app

import android.content.Context
import android.content.Intent

/**
 * Starts and stops a session using the saved duration and allowed choices.
 *
 * Missing permissions do not block starting. Each feature runs only if
 * its own permission is on.
 *
 * When time is up, this sends the user to the Android home screen if it can.
 * That leaves Instagram on screen. It does NOT force-stop Instagram.
 * Instagram may keep running in the background. A normal app is not
 * allowed to force-stop another app.
 */
class SessionController(private val context: Context) {

    private val prefs = AppPrefs(context)

    fun startSession() {
        prefs.startSessionClock()
        // The timer service still runs the clock even if the overlay cannot be drawn.
        OverlayTimerService.start(context)
    }

    fun stopSession() {
        prefs.stopSessionClock()
        OverlayTimerService.stop(context)
        SessionUiState.guideMessage = null
    }

    /**
     * Called when the timer reaches zero.
     *
     * What this does: send the user to the Android home screen so Instagram
     * is no longer in front.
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
        // Best option: Accessibility Home, same as tapping Home.
        // If Accessibility is off, this is skipped and we use a home-screen intent instead.
        val usedAccessibility = InstagramGuardService.goToHomeScreen()
        if (usedAccessibility) return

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
