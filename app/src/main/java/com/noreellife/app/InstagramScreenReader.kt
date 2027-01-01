package com.noreellife.app

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the Instagram screen and tries to tell the screens apart.
 *
 * Important rules baked in:
 * - The home feed is never treated as a Reel or as DMs.
 * - A DM that only contains a link stays a DM, even if the link points to a Reel.
 * - A shared post / shared Reel card that the user opens is SHARED_FROM_DM.
 */
object InstagramScreenReader {

    fun classify(
        root: AccessibilityNodeInfo,
        previous: IgScreen,
        dmLinkIsNormalMessage: Boolean
    ): IgScreen {
        val bits = collect(root)
        val blob = bits.blob
        val ids = bits.idsBlob

        val selectedTab = bits.selectedBottomTab
        val inDm = looksLikeDm(ids, selectedTab, bits.topTitle)
        val fullScreenViewer = looksLikeFullScreenViewer(blob, ids)
        val hasReelUrl = blob.contains("instagram.com/reel") || blob.contains("instagram.com/reels")

        // A text message with a URL is still a DM, not a Reel.
        // We only leave the thread if Instagram actually opened a viewer.
        if (inDm && !fullScreenViewer) {
            return IgScreen.DMS
        }

        if (inDm && fullScreenViewer && looksLikeSharedMedia(blob, ids)) {
            return IgScreen.SHARED_FROM_DM
        }

        if (previous == IgScreen.DMS && fullScreenViewer && looksLikeReelPlayer(blob, ids)) {
            return IgScreen.SHARED_FROM_DM
        }

        // If "DM links are normal" is off, opening a Reel URL from a DM counts as shared media.
        // If it is on, a link in the thread stays a normal message until a Reel player opens.
        if (!dmLinkIsNormalMessage && previous == IgScreen.DMS && fullScreenViewer && hasReelUrl) {
            return IgScreen.SHARED_FROM_DM
        }

        if (looksLikePostingStory(blob, ids)) {
            return IgScreen.POSTING_STORY
        }

        if (looksLikeStories(blob, ids, selectedTab) && !looksLikeReelPlayer(blob, ids)) {
            return IgScreen.STORIES
        }

        if (selectedTab == "reels" || looksLikeReelPlayer(blob, ids) || looksLikeReelsTab(blob, ids, selectedTab)) {
            return IgScreen.REELS
        }

        if (selectedTab == "home" || looksLikeHome(blob, ids, selectedTab)) {
            return IgScreen.HOME_FEED
        }

        if (inDm) return IgScreen.DMS

        return IgScreen.OTHER
    }

    private fun looksLikeHome(blob: String, ids: String, selectedTab: String?): Boolean {
        if (selectedTab == "home") return true
        if (selectedTab == "reels" || selectedTab == "messages") return false
        return ids.contains("feed_tab") ||
            ids.contains("main_feed") ||
            (blob.contains("home") && ids.contains("tab"))
    }

    private fun looksLikeDm(ids: String, selectedTab: String?, topTitle: String): Boolean {
        if (selectedTab == "messages") return true
        if (ids.contains("direct_thread") ||
            ids.contains("direct_inbox") ||
            ids.contains("row_inbox") ||
            ids.contains("thread_composer") ||
            ids.contains("direct_text_message") ||
            ids.contains("inbox_refreshable")
        ) {
            return true
        }
        // Use the top title, not every "Messages" icon that also appears on Home.
        return topTitle == "messages" ||
            topTitle == "message" ||
            topTitle == "inbox" ||
            topTitle == "消息" ||
            topTitle == "私信" ||
            topTitle.contains("your messages")
    }

    private fun looksLikeSharedMedia(blob: String, ids: String): Boolean {
        return containsAny(
            blob,
            "sent a reel",
            "sent you a reel",
            "sent a post",
            "sent you a post",
            "sent an attachment",
            "shared a post",
            "shared a reel",
            "发送了 Reel",
            "发来一条快拍",
            "分享了帖子"
        ) || ids.contains("media_share") || ids.contains("direct_reshare") || ids.contains("clips_viewer")
    }

    private fun looksLikeReelPlayer(blob: String, ids: String): Boolean {
        if (ids.contains("clips_viewer") || ids.contains("clips_tab") || ids.contains("clips_toast")) {
            return true
        }
        // Do not treat a DM text that contains instagram.com/reel as a player.
        return containsAny(blob, "reels audio", "remix", "use audio") &&
            !blob.contains("instagram.com/")
    }

    private fun looksLikeReelsTab(blob: String, ids: String, selectedTab: String?): Boolean {
        if (selectedTab == "reels") return true
        return ids.contains("clips_tab") || (blob.contains("reels") && ids.contains("tab"))
    }

    private fun looksLikeStories(blob: String, ids: String, selectedTab: String?): Boolean {
        if (selectedTab == "reels") return false
        // Instagram's old name for the story viewer is "reel_viewer". That is stories, not Reels.
        if (ids.contains("reel_viewer") && !ids.contains("clips_viewer")) return true
        return containsAny(blob, "your story", "add to story", "story ring", "快拍故事", "你的故事")
    }

    private fun looksLikePostingStory(blob: String, ids: String): Boolean {
        if (ids.contains("quick_capture") || ids.contains("camera_preview") || ids.contains("cameraview")) {
            return true
        }
        return containsAny(blob, "your story", "add to story", "new story", "创建故事", "你的故事") &&
            (ids.contains("camera") || blob.contains("camera"))
    }

    private fun looksLikeFullScreenViewer(blob: String, ids: String): Boolean {
        return ids.contains("clips_viewer") ||
            ids.contains("media_viewer") ||
            ids.contains("watch_again") ||
            (ids.contains("reel_viewer") && !ids.contains("direct_thread"))
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean {
        return needles.any { haystack.contains(it) }
    }

    private data class Bits(
        val blob: String,
        val idsBlob: String,
        val selectedBottomTab: String?,
        val topTitle: String
    )

    private fun collect(root: AccessibilityNodeInfo): Bits {
        val texts = ArrayList<String>(64)
        val ids = ArrayList<String>(32)
        val selectedTabs = ArrayList<String>(4)
        val rootBounds = Rect()
        root.getBoundsInScreen(rootBounds)
        val bottomLine = rootBounds.top + (rootBounds.height() * 0.82).toInt()
        val topLine = rootBounds.top + (rootBounds.height() * 0.18).toInt()
        var topTitle = ""

        walk(root, 0, 14) { node ->
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.hintText?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.viewIdResourceName?.let { id ->
                if (id.isNotBlank()) ids.add(id.lowercase())
            }
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            if (node.isSelected) {
                val label = (node.contentDescription ?: node.text)?.toString().orEmpty()
                if (bounds.top >= bottomLine && label.isNotBlank()) {
                    selectedTabs.add(label)
                }
            }
            val titleText = node.text?.toString().orEmpty()
            if (topTitle.isEmpty() &&
                titleText.isNotBlank() &&
                bounds.top <= topLine &&
                bounds.left < rootBounds.centerX()
            ) {
                topTitle = titleText.lowercase()
            }
        }

        val blob = texts.joinToString("\n").lowercase()
        val idsBlob = ids.joinToString("\n")
        return Bits(blob, idsBlob, normalizeTab(selectedTabs), topTitle)
    }

    private fun normalizeTab(labels: List<String>): String? {
        for (raw in labels) {
            val label = raw.lowercase()
            when {
                label.contains("home") || label.contains("主页") || label.contains("首页") -> return "home"
                label.contains("reels") || label == "视频" -> return "reels"
                label.contains("messages") || label.contains("direct") ||
                    label.contains("消息") || label.contains("messenger") -> return "messages"
                label.contains("search") || label.contains("explore") || label.contains("搜索") -> return "search"
                label.contains("profile") || label.contains("个人") -> return "profile"
            }
        }
        return null
    }

    /**
     * Walk the tree and copy strings only. Child nodes are recycled.
     * The root is not recycled here, because Android still owns it.
     */
    private fun walk(
        node: AccessibilityNodeInfo,
        depth: Int,
        maxDepth: Int,
        visit: (AccessibilityNodeInfo) -> Unit
    ) {
        visit(node)
        if (depth >= maxDepth) return
        val count = node.childCount
        for (i in 0 until count) {
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            } ?: continue
            try {
                walk(child, depth + 1, maxDepth, visit)
            } finally {
                child.recycle()
            }
        }
    }
}
