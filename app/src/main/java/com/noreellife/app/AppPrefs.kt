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

    // Hide bait notifications (Reels, "someone liked your post") during a session.
    var hideBaitNotifications: Boolean
        get() = prefs.getBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, value).apply()

    // Useful notifications such as DMs stay, unless the user turns this off.
    var keepUsefulNotifications: Boolean
        get() = prefs.getBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, value).apply()

    var debugSnapshots: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_SNAPSHOTS, false)
        set(value) = prefs.edit().putBoolean(KEY_DEBUG_SNAPSHOTS, value).apply()

    // --- Other apps (timer-only sessions) ---

    var otherAppPackage: String
        get() = prefs.getString(KEY_OTHER_APP_PACKAGE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_OTHER_APP_PACKAGE, value).apply()

    var otherAppLabel: String
        get() = prefs.getString(KEY_OTHER_APP_LABEL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_OTHER_APP_LABEL, value).apply()

    // Package being timed for the current session. Blank or Instagram means
    // a normal Instagram session. Any other package is overlay-timer only.
    var sessionTargetPackage: String
        get() = prefs.getString(KEY_SESSION_TARGET_PACKAGE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_SESSION_TARGET_PACKAGE, value).apply()

    var sessionTargetLabel: String
        get() = prefs.getString(KEY_SESSION_TARGET_LABEL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_SESSION_TARGET_LABEL, value).apply()

    // --- Running session ---

    var sessionRunning: Boolean
        get() = prefs.getBoolean(KEY_SESSION_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_SESSION_RUNNING, value).apply()

    var sessionEndsAtMillis: Long
        get() = prefs.getLong(KEY_SESSION_ENDS_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_SESSION_ENDS_AT, value).apply()

    // Saved floating-clock spot. UNSET means use the default on the side.
    var clockX: Int
        get() = prefs.getInt(KEY_CLOCK_X, CLOCK_UNSET)
        set(value) = prefs.edit().putInt(KEY_CLOCK_X, value).apply()

    var clockY: Int
        get() = prefs.getInt(KEY_CLOCK_Y, CLOCK_UNSET)
        set(value) = prefs.edit().putInt(KEY_CLOCK_Y, value).apply()

    fun hasSavedClockSpot(): Boolean = clockX != CLOCK_UNSET && clockY != CLOCK_UNSET

    var flagX: Int
        get() = prefs.getInt(KEY_FLAG_X, CLOCK_UNSET)
        set(value) = prefs.edit().putInt(KEY_FLAG_X, value).apply()

    var flagY: Int
        get() = prefs.getInt(KEY_FLAG_Y, CLOCK_UNSET)
        set(value) = prefs.edit().putInt(KEY_FLAG_Y, value).apply()

    fun hasSavedFlagSpot(): Boolean = flagX != CLOCK_UNSET && flagY != CLOCK_UNSET

    var debugLatest: String
        get() = prefs.getString(KEY_DEBUG_LATEST, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_DEBUG_LATEST, value).apply()

    fun recordDebugSnapshot(text: String) {
        debugLatest = text
        val items = debugHistory().toMutableList()
        items.add(0, text)
        while (items.size > DEBUG_HISTORY_MAX) {
            items.removeAt(items.size - 1)
        }
        prefs.edit().putString(KEY_DEBUG_HISTORY, items.joinToString(DEBUG_HISTORY_SEP)).apply()
    }

    fun debugHistory(): List<String> {
        val raw = prefs.getString(KEY_DEBUG_HISTORY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(DEBUG_HISTORY_SEP)
    }

    /** Milliseconds left in the session. 0 if nothing is running. */
    fun remainingMillis(): Long {
        if (!sessionRunning) return 0L
        return (sessionEndsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    /** True while a started session still has time left. */
    fun sessionIsActive(): Boolean = sessionRunning && remainingMillis() > 0L

    /**
     * True for a normal Instagram session.
     * Other-app sessions only show the overlay timer.
     */
    fun sessionIsInstagram(): Boolean {
        val pkg = sessionTargetPackage
        return pkg.isEmpty() || isInstagramPackage(pkg)
    }

    fun hasChosenOtherApp(): Boolean = otherAppPackage.isNotBlank()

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
        sessionTargetPackage = ""
        sessionTargetLabel = ""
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
            .putBoolean(KEY_ALLOW_DMS, true)
            .putBoolean(KEY_ALLOW_OPENING_REELS, false)
            .putBoolean(KEY_NO_REEL_CLICKABLE, true)
            .putBoolean(KEY_DM_LINK_IS_NORMAL, true)
            .putBoolean(KEY_SHARED_REEL_IN_DM_IS_SPAM, true)
            .putBoolean(KEY_OVERLAY_TIMER_IS_SOFT, true)
            .putBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, true)
            .putBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, true)
            .putBoolean(KEY_DEBUG_SNAPSHOTS, false)
            .putBoolean(KEY_INITIALIZED, true)
            .apply()
    }

    companion object {
        private const val FILE_NAME = "noreellife_prefs"
        private const val KEY_INITIALIZED = "initialized"

        private const val KEY_DURATION_MINUTES = "duration_minutes"
        private const val KEY_ALLOW_STORIES = "allow_stories"
        private const val KEY_ALLOW_DMS = "allow_dms"
        private const val KEY_ALLOW_OPENING_REELS = "allow_opening_reels"

        private const val KEY_NO_REEL_CLICKABLE = "no_reel_clickable"
        private const val KEY_DM_LINK_IS_NORMAL = "dm_link_is_normal"
        private const val KEY_SHARED_REEL_IN_DM_IS_SPAM = "shared_reel_in_dm_is_spam"
        private const val KEY_OVERLAY_TIMER_IS_SOFT = "overlay_timer_is_soft"
        private const val KEY_HIDE_BAIT_NOTIFICATIONS = "hide_bait_notifications"
        private const val KEY_KEEP_USEFUL_NOTIFICATIONS = "keep_useful_notifications"
        private const val KEY_DEBUG_SNAPSHOTS = "debug_snapshots"

        private const val KEY_OTHER_APP_PACKAGE = "other_app_package"
        private const val KEY_OTHER_APP_LABEL = "other_app_label"
        private const val KEY_SESSION_TARGET_PACKAGE = "session_target_package"
        private const val KEY_SESSION_TARGET_LABEL = "session_target_label"

        private const val KEY_SESSION_RUNNING = "session_running"
        private const val KEY_SESSION_ENDS_AT = "session_ends_at"
        private const val KEY_CLOCK_X = "clock_x"
        private const val KEY_CLOCK_Y = "clock_y"
        private const val KEY_FLAG_X = "flag_x"
        private const val KEY_FLAG_Y = "flag_y"
        private const val KEY_DEBUG_LATEST = "debug_latest"
        private const val KEY_DEBUG_HISTORY = "debug_history"
        private const val DEBUG_HISTORY_SEP = "\u001e"
        private const val DEBUG_HISTORY_MAX = 20

        const val CLOCK_UNSET = Int.MIN_VALUE
        const val DEFAULT_DURATION_MINUTES = 5
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
        const val INSTAGRAM_LITE_PACKAGE = "com.instagram.lite"

        fun isInstagramPackage(packageName: String): Boolean {
            return packageName == INSTAGRAM_PACKAGE || packageName == INSTAGRAM_LITE_PACKAGE
        }
    }
}
