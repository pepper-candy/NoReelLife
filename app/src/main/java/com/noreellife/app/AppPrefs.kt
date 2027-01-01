package com.noreellife.app

import android.content.Context

/**
 * Saves session choices, settings, and whether a session is running.
 *
 * Android keeps this in a small local file (SharedPreferences),
 * so the values are still there after the app is closed.
 *
 * Other parts of the app read these values to actually control Instagram.
 */
class AppPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    // --- Session setup (what this session allows, and how long it lasts) ---

    var durationMinutes: Int
        get() = prefs.getInt(KEY_DURATION_MINUTES, DEFAULT_DURATION_MINUTES)
        set(value) = prefs.edit().putInt(KEY_DURATION_MINUTES, value.coerceAtLeast(1)).apply()

    var allowStories: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_STORIES, true)
        set(value) = prefs.edit().putBoolean(KEY_ALLOW_STORIES, value).apply()

    var allowPostingStories: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_POSTING_STORIES, true)
        set(value) = prefs.edit().putBoolean(KEY_ALLOW_POSTING_STORIES, value).apply()

    var allowDms: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_DMS, true)
        set(value) = prefs.edit().putBoolean(KEY_ALLOW_DMS, value).apply()

    // Opening Reels is not allowed unless the user turns this on.
    var allowOpeningReels: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_OPENING_REELS, false)
        set(value) = prefs.edit().putBoolean(KEY_ALLOW_OPENING_REELS, value).apply()

    // --- Settings (defaults match the user's taste) ---

    // On by default. The user can turn this off.
    var noReelClickable: Boolean
        get() = prefs.getBoolean(KEY_NO_REEL_CLICKABLE, true)
        set(value) = prefs.edit().putBoolean(KEY_NO_REEL_CLICKABLE, value).apply()

    // A DM with a link is a normal message, even if the link points to a Reel.
    var dmLinkIsNormalMessage: Boolean
        get() = prefs.getBoolean(KEY_DM_LINK_IS_NORMAL, true)
        set(value) = prefs.edit().putBoolean(KEY_DM_LINK_IS_NORMAL, value).apply()

    // A shared post or shared Reel inside a DM is the spam case.
    var sharedReelInDmIsSpam: Boolean
        get() = prefs.getBoolean(KEY_SHARED_REEL_IN_DM_IS_SPAM, true)
        set(value) = prefs.edit().putBoolean(KEY_SHARED_REEL_IN_DM_IS_SPAM, value).apply()

    // Overlay border timer is a soft reminder, not a lock off the home feed.
    var overlayTimerIsSoftReminder: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_TIMER_IS_SOFT, true)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_TIMER_IS_SOFT, value).apply()

    // Guide back to DMs is a soft reminder, not a lock off the home feed.
    var guideBackToDmsIsSoftReminder: Boolean
        get() = prefs.getBoolean(KEY_GUIDE_TO_DMS_IS_SOFT, true)
        set(value) = prefs.edit().putBoolean(KEY_GUIDE_TO_DMS_IS_SOFT, value).apply()

    // Hide bait notifications (Reels, "someone liked your post") during a session.
    var hideBaitNotifications: Boolean
        get() = prefs.getBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, value).apply()

    // Useful notifications such as DMs stay, unless the user turns this off.
    var keepUsefulNotifications: Boolean
        get() = prefs.getBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, value).apply()

    // --- Running session ---

    var sessionRunning: Boolean
        get() = prefs.getBoolean(KEY_SESSION_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_SESSION_RUNNING, value).apply()

    var sessionEndsAtMillis: Long
        get() = prefs.getLong(KEY_SESSION_ENDS_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_SESSION_ENDS_AT, value).apply()

    /** Milliseconds left in the session. 0 if nothing is running. */
    fun remainingMillis(): Long {
        if (!sessionRunning) return 0L
        return (sessionEndsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    /** True while a started session still has time left. */
    fun sessionIsActive(): Boolean = sessionRunning && remainingMillis() > 0L

    /**
     * A "DMs session" means DMs are allowed, and stories / posting stories are not.
     * Home feed still stays allowed so the user can reach DMs.
     */
    fun isDmFocusedSession(): Boolean = allowDms && !allowStories && !allowPostingStories

    /**
     * Leave a Reel only when "No Reel should be clickable" is on.
     * Turning that setting off must allow Reels, even if session setup
     * has "Opening Reels" unchecked.
     */
    fun shouldLeaveReel(): Boolean = noReelClickable

    fun startSessionClock() {
        sessionEndsAtMillis = System.currentTimeMillis() + durationMinutes * 60_000L
        sessionRunning = true
    }

    fun stopSessionClock() {
        sessionRunning = false
        sessionEndsAtMillis = 0L
    }

    /**
     * Write the defaults once, so a brand-new install already has saved values.
     * Later changes overwrite these.
     */
    fun saveDefaultsIfNeeded() {
        if (prefs.getBoolean(KEY_INITIALIZED, false)) {
            return
        }
        prefs.edit()
            .putInt(KEY_DURATION_MINUTES, DEFAULT_DURATION_MINUTES)
            .putBoolean(KEY_ALLOW_STORIES, true)
            .putBoolean(KEY_ALLOW_POSTING_STORIES, true)
            .putBoolean(KEY_ALLOW_DMS, true)
            .putBoolean(KEY_ALLOW_OPENING_REELS, false)
            .putBoolean(KEY_NO_REEL_CLICKABLE, true)
            .putBoolean(KEY_DM_LINK_IS_NORMAL, true)
            .putBoolean(KEY_SHARED_REEL_IN_DM_IS_SPAM, true)
            .putBoolean(KEY_OVERLAY_TIMER_IS_SOFT, true)
            .putBoolean(KEY_GUIDE_TO_DMS_IS_SOFT, true)
            .putBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, true)
            .putBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, true)
            .putBoolean(KEY_INITIALIZED, true)
            .apply()
    }

    /** Plain-English summary for the start screen. */
    fun summaryText(): String {
        val allowed = mutableListOf<String>()
        if (allowStories) allowed.add("stories")
        if (allowPostingStories) allowed.add("posting stories")
        if (allowDms) allowed.add("DMs")
        if (allowOpeningReels) allowed.add("opening Reels")

        val allowedText = if (allowed.isEmpty()) {
            "nothing extra"
        } else {
            allowed.joinToString(", ")
        }

        val reelsText = if (allowOpeningReels) {
            "Opening Reels is allowed for this session."
        } else {
            "Opening Reels is not allowed."
        }

        return """
This session
Duration: $durationMinutes minutes
Allowed: $allowedText
$reelsText

Settings
No Reel should be clickable: ${onOff(noReelClickable)}
Home feed: always allowed (that is how you reach DMs)
A DM with a link counts as a normal message: ${onOff(dmLinkIsNormalMessage)}
A shared post or shared Reel in a DM is spam: ${onOff(sharedReelInDmIsSpam)}
Overlay timer is a soft reminder: ${onOff(overlayTimerIsSoftReminder)}
Guide back to DMs is a soft reminder: ${onOff(guideBackToDmsIsSoftReminder)}
Hide bait notifications: ${onOff(hideBaitNotifications)}
Keep useful notifications such as DMs: ${onOff(keepUsefulNotifications)}
        """.trim()
    }

    private fun onOff(value: Boolean): String = if (value) "on" else "off"

    companion object {
        private const val FILE_NAME = "noreellife_prefs"
        private const val KEY_INITIALIZED = "initialized"

        private const val KEY_DURATION_MINUTES = "duration_minutes"
        private const val KEY_ALLOW_STORIES = "allow_stories"
        private const val KEY_ALLOW_POSTING_STORIES = "allow_posting_stories"
        private const val KEY_ALLOW_DMS = "allow_dms"
        private const val KEY_ALLOW_OPENING_REELS = "allow_opening_reels"

        private const val KEY_NO_REEL_CLICKABLE = "no_reel_clickable"
        private const val KEY_DM_LINK_IS_NORMAL = "dm_link_is_normal"
        private const val KEY_SHARED_REEL_IN_DM_IS_SPAM = "shared_reel_in_dm_is_spam"
        private const val KEY_OVERLAY_TIMER_IS_SOFT = "overlay_timer_is_soft"
        private const val KEY_GUIDE_TO_DMS_IS_SOFT = "guide_to_dms_is_soft"
        private const val KEY_HIDE_BAIT_NOTIFICATIONS = "hide_bait_notifications"
        private const val KEY_KEEP_USEFUL_NOTIFICATIONS = "keep_useful_notifications"

        private const val KEY_SESSION_RUNNING = "session_running"
        private const val KEY_SESSION_ENDS_AT = "session_ends_at"

        const val DEFAULT_DURATION_MINUTES = 5
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
        const val INSTAGRAM_LITE_PACKAGE = "com.instagram.lite"
    }
}
