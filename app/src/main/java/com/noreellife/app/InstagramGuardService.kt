package com.noreellife.app

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the Instagram screen while a session is running, and acts on it.
 *
 * Needs Accessibility. If that permission is off, this service is not
 * connected, so none of these actions run. Other features can still run.
 *
 * What this can do:
 * - Press Back to leave a Reel when "No Reel should be clickable" is on.
 * - Press Back to leave stories / the story camera if this session does not allow them.
 * - Press Home when the session time is up.
 * - Set a soft "go back to DMs" reminder. That reminder is not a lock.
 *
 * What this cannot do:
 * - Force-stop Instagram.
 * - Block the home feed.
 * - Perfectly read every Instagram layout change. The screen names are guesses.
 */
class InstagramGuardService : AccessibilityService() {

    private lateinit var prefs: AppPrefs
    private var previousScreen: IgScreen = IgScreen.OTHER
    private var lastActionAt = 0L
    private var lastEventAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = AppPrefs(this)
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {
        // Required by Android. Nothing to clean up here.
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != AppPrefs.INSTAGRAM_PACKAGE && pkg != AppPrefs.INSTAGRAM_LITE_PACKAGE) return

        // Do not scan the whole tree on every tiny change.
        val now = SystemClock.uptimeMillis()
        if (now - lastEventAt < 180L) return
        lastEventAt = now

        if (!prefs.sessionIsActive()) {
            if (prefs.sessionRunning && prefs.remainingMillis() <= 0L) {
                SessionController(this).endBecauseTimeUp()
            }
            SessionUiState.guideMessage = null
            return
        }

        val root: AccessibilityNodeInfo = rootInActiveWindow ?: return
        val screen = try {
            InstagramScreenReader.classify(root, previousScreen, prefs.dmLinkIsNormalMessage)
        } catch (_: Exception) {
            IgScreen.OTHER
        }

        applyRules(screen)
        previousScreen = screen
    }

    private fun applyRules(screen: IgScreen) {
        if (screen == IgScreen.DMS) {
            SessionUiState.guideMessage = null
            return
        }

        // Soft reminder only. Home feed stays allowed.
        maybeGuideToDms()

        if (screen == IgScreen.HOME_FEED) {
            return
        }

        // This setting is the switch. Off means Reels are allowed.
        if (screen == IgScreen.REELS && prefs.shouldLeaveReel()) {
            pressBackToLeave("Reel")
            return
        }

        if (screen == IgScreen.SHARED_FROM_DM) {
            val leaveShared = prefs.sharedReelInDmIsSpam || prefs.shouldLeaveReel()
            if (leaveShared) {
                pressBackToLeave("shared post or Reel from a DM")
            }
            return
        }

        if (screen == IgScreen.STORIES && !prefs.allowStories) {
            pressBackToLeave("stories")
            return
        }

        if (screen == IgScreen.POSTING_STORY && !prefs.allowPostingStories) {
            pressBackToLeave("posting stories")
            return
        }
    }

    /**
     * Shown when a DM-focused session leaves the DM page.
     * Never presses Back or Home just to keep the user off the home feed.
     */
    private fun maybeGuideToDms() {
        if (!prefs.guideBackToDmsIsSoftReminder) {
            SessionUiState.guideMessage = null
            return
        }
        if (!prefs.isDmFocusedSession()) {
            SessionUiState.guideMessage = null
            return
        }
        SessionUiState.guideMessage = getString(R.string.guide_back_to_dms)
    }

    /**
     * Press Back so Instagram returns to the previous screen.
     * This is not a force-stop. It is the same as the user tapping Back.
     */
    private fun pressBackToLeave(what: String) {
        val now = SystemClock.uptimeMillis()
        if (now - lastActionAt < 700L) return
        lastActionAt = now
        performGlobalAction(GLOBAL_ACTION_BACK)
        android.util.Log.d("NoReelLife", "Pressed Back to leave $what")
    }

    companion object {
        @Volatile
        private var instance: InstagramGuardService? = null

        /**
         * Sends the user to the Android home screen.
         * Returns false if this service is not connected, so a backup can run.
         *
         * This is not a force-stop. Instagram can keep running in the background.
         */
        fun goToHomeScreen(): Boolean {
            val service = instance ?: return false
            service.performGlobalAction(GLOBAL_ACTION_HOME)
            return true
        }
    }
}
