package com.noreellife.app

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the Instagram screen and tries to tell the screens apart.
 *
 * Home tab wins: a Reel in the feed is still the home feed.
 * Reels means the Reels tab or a full-screen Reel viewer, not clips_tab on the bar.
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

        // Home must stay reachable. Do not treat it as Reels.
        if (selectedTab == "home") {
            return IgScreen.HOME_FEED
        }

        val inDm = looksLikeDm(ids, selectedTab, bits.topTitle)
        val fullScreenViewer = looksLikeFullScreenViewer(ids)
        val hasReelUrl = blob.contains("instagram.com/reel") || blob.contains("instagram.com/reels")

        if (inDm && !fullScreenViewer) {
            return IgScreen.DMS
        }

        if (inDm && fullScreenViewer && looksLikeSharedMedia(blob, ids)) {
            return IgScreen.SHARED_FROM_DM
        }

        if (previous == IgScreen.DMS && fullScreenViewer && looksLikeReelPlayer(ids)) {
            return IgScreen.SHARED_FROM_DM
        }

        if (!dmLinkIsNormalMessage && previous == IgScreen.DMS && fullScreenViewer && hasReelUrl) {
            return IgScreen.SHARED_FROM_DM
        }

        if (looksLikePostingStory(blob, ids)) {
            return IgScreen.POSTING_STORY
        }

        if (looksLikeStories(blob, ids, selectedTab) && !looksLikeReelPlayer(ids)) {
            return IgScreen.STORIES
        }

        // Reels tab or full-screen viewer only. A Reel in the home feed is not Reels.
        if (selectedTab == "reels" || looksLikeReelPlayer(ids)) {
            return IgScreen.REELS
        }

        if (looksLikeHome(ids, selectedTab)) {
            return IgScreen.HOME_FEED
        }

        if (inDm) return IgScreen.DMS

        return IgScreen.OTHER
    }

    private fun looksLikeHome(ids: String, selectedTab: String?): Boolean {
        if (selectedTab == "home") return true
        if (selectedTab == "reels" || selectedTab == "messages") return false
        return ids.contains("feed_tab") || ids.contains("main_feed")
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
        ) || ids.contains("media_share") || ids.contains("direct_reshare")
    }

    // Full-screen Reel viewer only. clips_tab is the bar button on every screen.
    private fun looksLikeReelPlayer(ids: String): Boolean {
        return ids.contains("clips_viewer")
    }

    private fun looksLikeStories(blob: String, ids: String, selectedTab: String?): Boolean {
        if (selectedTab == "reels" || selectedTab == "home") return false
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

    private fun looksLikeFullScreenViewer(ids: String): Boolean {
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
        val mapped = labels.mapNotNull { raw ->
            val label = raw.lowercase()
            when {
                label.contains("home") || label.contains("主页") || label.contains("首页") -> "home"
                label.contains("reels") || label == "视频" -> "reels"
                label.contains("messages") || label.contains("direct") ||
                    label.contains("消息") || label.contains("messenger") -> "messages"
                label.contains("search") || label.contains("explore") || label.contains("搜索") -> "search"
                label.contains("profile") || label.contains("个人") -> "profile"
                else -> null
            }
        }
        if (mapped.contains("home")) return "home"
        return mapped.firstOrNull()
    }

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
