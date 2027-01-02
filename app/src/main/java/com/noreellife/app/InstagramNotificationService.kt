package com.noreellife.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Hides Instagram bait notifications during a session, and keeps DMs
 * unless the saved setting says otherwise.
 *
 * Needs Notification access. If that permission is off, this service
 * is not connected, so bait notifications are not hidden. Other
 * features can still run.
 *
 * A DM that mentions a Reel is still a DM. The spam case is a shared
 * post / Reel inside Instagram, not this notification filter.
 */
class InstagramNotificationService : NotificationListenerService() {

    private lateinit var prefs: AppPrefs

    override fun onListenerConnected() {
        super.onListenerConnected()
        prefs = AppPrefs(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!::prefs.isInitialized) prefs = AppPrefs(this)
        if (!prefs.sessionIsActive()) return
        if (!prefs.sessionIsInstagram()) return

        val pkg = sbn.packageName
        if (pkg != AppPrefs.INSTAGRAM_PACKAGE && pkg != AppPrefs.INSTAGRAM_LITE_PACKAGE) return

        val title = extra(sbn, Notification.EXTRA_TITLE)
        val text = extra(sbn, Notification.EXTRA_TEXT)
        val big = extra(sbn, Notification.EXTRA_BIG_TEXT)
        val combined = "$title\n$text\n$big"

        if (looksLikeDirectMessage(combined)) {
            if (!prefs.keepUsefulNotifications) {
                hide(sbn)
            }
            return
        }

        if (prefs.hideBaitNotifications && looksLikeBait(combined)) {
            InceptionLog.saveHiddenBait(this, sbn)
            hide(sbn)
        }
    }

    private fun hide(sbn: StatusBarNotification) {
        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {
            // Listener may not be fully connected yet.
        }
    }

    private fun extra(sbn: StatusBarNotification, key: String): String {
        return sbn.notification.extras.getCharSequence(key)?.toString().orEmpty()
    }

    private fun looksLikeDirectMessage(text: String): Boolean {
        val s = text.lowercase()
        return containsAny(
            s,
            "sent you a message",
            "sent you a photo",
            "sent you a video",
            "sent you a reel",
            "sent you a post",
            "messaged you",
            "direct message",
            "发来一条消息",
            "给你发了",
            "私信"
        )
    }

    /**
     * Reels suggestions and "someone liked your post" are bait.
     * Do not treat a DM as bait just because the word reel appears.
     */
    private fun looksLikeBait(text: String): Boolean {
        val s = text.lowercase()
        if (looksLikeDirectMessage(s)) return false
        return containsAny(
            s,
            "liked your post",
            "liked your photo",
            "liked your story",
            "liked your reel",
            "like your post",
            "new reels",
            "reels you",
            "watch reel",
            "suggested for you",
            "you might like",
            "赞了你的帖子",
            "赞了你的照片",
            "赞了你"
        ) || (s.contains("reels") && !s.contains("sent you"))
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean {
        return needles.any { haystack.contains(it) }
    }
}
