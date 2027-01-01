package com.noreellife.app

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the Instagram screen while a session is running, and acts on it.
 *
 * What this can do:
 * - Press Back to leave a Reel (including a Reel opened from a DM).
 * - Press Back to leave stories / the story camera if this session does not allow them.
 * - Press Home when the session time is up.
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
        // Home feed always stays allowed. Never press Back here.
        if (screen == IgScreen.HOME_FEED) {
            maybeGuideToDms(leftDms = true)
            return
        }

        if (screen == IgScreen.DMS) {
            SessionUiState.guideMessage = null
            return
        }

        if (screen == IgScreen.REELS && prefs.shouldLeaveReel()) {
            SessionUiState.guideMessage = null
            pressBackToLeave("Reel")
            return
        }

        if (screen == IgScreen.SHARED_FROM_DM) {
            val leaveShared = prefs.sharedReelInDmIsSpam || prefs.shouldLeaveReel()
            if (leaveShared) {
                SessionUiState.guideMessage = null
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

        maybeGuideToDms(leftDms = screen != IgScreen.DMS)
    }

    /**
     * Soft reminder only. This never locks the user off the home feed.
     */
    private fun maybeGuideToDms(leftDms: Boolean) {
        if (!leftDms) {
            SessionUiState.guideMessage = null
            return
        }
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
