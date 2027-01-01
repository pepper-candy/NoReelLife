package com.noreellife.app

import android.content.Context

/**
 * Saves session choices and settings on the phone.
 *
 * Android keeps this in a small local file (SharedPreferences),
 * so the values are still there after the app is closed.
 *
 * This first version only stores and shows the choices.
 * It does not watch Instagram, hide notifications, or stop the app.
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

    // Bait notifications (Reels, "someone liked your post") should be hidden later.
    var hideBaitNotifications: Boolean
        get() = prefs.getBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_BAIT_NOTIFICATIONS, value).apply()

    // Useful notifications such as DMs stay, unless the user turns this off.
    var keepUsefulNotifications: Boolean
        get() = prefs.getBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_USEFUL_NOTIFICATIONS, value).apply()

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

        val clickableText = if (noReelClickable) {
            "No Reel should be clickable: on"
        } else {
            "No Reel should be clickable: off"
        }

        val baitText = if (hideBaitNotifications) {
            "Hide bait notifications later: on"
        } else {
            "Hide bait notifications later: off"
        }

        val usefulText = if (keepUsefulNotifications) {
            "Keep useful notifications such as DMs: on"
        } else {
            "Keep useful notifications such as DMs: off"
        }

        return """
This session
Duration: $durationMinutes minutes
Allowed: $allowedText
$reelsText

Settings
$clickableText
Home feed: always allowed (that is how you reach DMs)
A DM with a link counts as a normal message: ${onOff(dmLinkIsNormalMessage)}
A shared post or shared Reel in a DM is spam: ${onOff(sharedReelInDmIsSpam)}
Overlay timer is a soft reminder: ${onOff(overlayTimerIsSoftReminder)}
Guide back to DMs is a soft reminder: ${onOff(guideBackToDmsIsSoftReminder)}
$baitText
$usefulText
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

        const val DEFAULT_DURATION_MINUTES = 5
    }
}
