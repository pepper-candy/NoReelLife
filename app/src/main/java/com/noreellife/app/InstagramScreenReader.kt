package com.noreellife.app

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Reads the Instagram screen and tries to tell the screens apart.
 *
 * Home tab wins for the feed, including an inline Reel.
 * A full-screen Reel viewer is Reels even if Home is still selected.
 */
object InstagramScreenReader {

    private const val TAG = "NoReelLifeGuard"
    private const val MAX_WALK_DEPTH = 24
    private const val MAX_WALK_NODES = 350

    data class ScreenRead(
        val screen: IgScreen,
        val feedCover: Rect
    )

    fun classify(
        root: AccessibilityNodeInfo,
        previous: IgScreen,
        dmLinkIsNormalMessage: Boolean
    ): ScreenRead {
        val bits = collect(root)
        val blob = bits.blob
        val ids = bits.idsBlob
        val selectedTab = bits.selectedBottomTab

        val screen = classifyFromBits(bits, previous, dmLinkIsNormalMessage, blob, ids, selectedTab)
        Log.d(
            TAG,
            "selectedTab=$selectedTab hasTopReelsTitle=${bits.hasTopReelsTitle} " +
                "hasTopFriends=${bits.hasTopFriends} hasTopBack=${bits.hasTopBack} " +
                "hasFullScreenCommentBar=${bits.hasFullScreenCommentBar} " +
                "hasBottomNav=${bits.hasBottomNav} screen=$screen"
        )
        return ScreenRead(screen, feedCoverRect(bits))
    }

    private fun classifyFromBits(
        bits: Bits,
        previous: IgScreen,
        dmLinkIsNormalMessage: Boolean,
        blob: String,
        ids: String,
        selectedTab: String?
    ): IgScreen {
        // A full-screen Reel viewer is Reels even if Home is still selected.
        if (looksLikeFullScreenReelViewer(bits)) {
            return IgScreen.REELS
        }

        // Home must stay reachable. An inline feed Reel is still the home feed.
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

    private fun looksLikeFullScreenReelViewer(bits: Bits): Boolean {
        // Bottom tabs plus Home: this is the feed, including an inline Reel.
        if (bits.hasBottomNav && bits.selectedBottomTab == "home") {
            return false
        }
        val ids = bits.idsBlob
        if (ids.contains("clips_viewer")) return true
        if (bits.hasTopBack && bits.hasTopReelsTitle) return true
        if (bits.hasBottomNav) return false
        if (bits.hasTopReelsTitle && bits.hasTopFriends) return true
        if (bits.hasTopReelsTitle && bits.hasFullScreenCommentBar) return true
        return bits.hasFullScreenCommentBar && bits.hasReelOverlay
    }

    private fun looksLikeStories(blob: String, ids: String, selectedTab: String?): Boolean {
        if (selectedTab == "reels" || selectedTab == "home") return false
        if (ids.contains("reel_viewer") && !ids.contains("clips_viewer")) return true
        return containsAny(blob, "your story", "add to story", "story ring", "快拍故事", "你的故事")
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
        val topTitle: String,
        val hasTopBack: Boolean,
        val hasTopReelsTitle: Boolean,
        val hasTopFriends: Boolean,
        val hasFullScreenCommentBar: Boolean,
        val hasBottomNav: Boolean,
        val hasReelOverlay: Boolean,
        val rootBounds: Rect,
        val storiesBottom: Int,
        val tabTop: Int
    )

    private fun collect(root: AccessibilityNodeInfo): Bits {
        val texts = ArrayList<String>(64)
        val ids = ArrayList<String>(32)
        val selectedTabs = ArrayList<String>(4)
        val rootBounds = Rect()
        root.getBoundsInScreen(rootBounds)
        val bottomLine = rootBounds.top + (rootBounds.height() * 0.82).toInt()
        val topLine = rootBounds.top + (rootBounds.height() * 0.18).toInt()
        val bottomBand = rootBounds.top + (rootBounds.height() * 0.80).toInt()
        var topTitle = ""
        var hasTopBack = false
        var hasTopReelsTitle = false
        var hasTopFriends = false
        var hasFullScreenCommentBar = false
        var hasBottomNav = false
        var hasReelOverlay = false
        var storiesBottom = 0
        var tabTop = Int.MAX_VALUE
        val tabBand = rootBounds.top + (rootBounds.height() * 0.75).toInt()
        val storiesBand = rootBounds.top + (rootBounds.height() * 0.40).toInt()

        walk(root, 0, MAX_WALK_DEPTH, WalkBudget(MAX_WALK_NODES)) { node ->
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.hintText?.toString()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            if (id.isNotBlank()) ids.add(id)
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val titleText = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val hint = node.hintText?.toString().orEmpty()
            val labelBlob = "$titleText $desc $hint".lowercase()
            if (bounds.top >= bottomLine) {
                val label = "$desc $titleText".trim()
                if (label.isNotBlank()) {
                    if (node.isSelected) selectedTabs.add(label)
                    if (isBottomTabLabel(label)) hasBottomNav = true
                }
            }
            if (bounds.top >= tabBand && isBottomTabLabel("$desc $titleText")) {
                if (bounds.top < tabTop) tabTop = bounds.top
            }
            if (isStoryTray(id, labelBlob, bounds, rootBounds, storiesBand) &&
                bounds.bottom > storiesBottom
            ) {
                storiesBottom = bounds.bottom
            }
            if (bounds.top <= topLine) {
                if (labelBlob.contains("back") ||
                    labelBlob.contains("navigate up") ||
                    labelBlob.contains("返回")
                ) {
                    hasTopBack = true
                }
                if (labelBlob.contains("reels") || titleText.lowercase() == "视频") {
                    hasTopReelsTitle = true
                }
                if (labelBlob.contains("friends") || labelBlob.contains("好友")) {
                    hasTopFriends = true
                }
            }
            if (topTitle.isEmpty() &&
                titleText.isNotBlank() &&
                bounds.top <= topLine &&
                bounds.left < rootBounds.centerX()
            ) {
                topTitle = titleText.lowercase()
            }
            if (bounds.bottom >= bottomBand && isAddCommentLabel("$titleText $hint $desc")) {
                hasFullScreenCommentBar = true
            }
            if (labelBlob.contains("likes") ||
                labelBlob.contains("follow") ||
                labelBlob.contains("original audio")
            ) {
                hasReelOverlay = true
            }
        }

        val blob = texts.joinToString("\n").lowercase()
        val idsBlob = ids.joinToString("\n")
        if (topTitle.contains("reels") || topTitle == "视频") {
            hasTopReelsTitle = true
        }
        if (topTitle.contains("friends")) {
            hasTopFriends = true
        }
        return Bits(
            blob,
            idsBlob,
            normalizeTab(selectedTabs),
            topTitle,
            hasTopBack,
            hasTopReelsTitle,
            hasTopFriends,
            hasFullScreenCommentBar,
            hasBottomNav,
            hasReelOverlay,
            rootBounds,
            storiesBottom,
            tabTop
        )
    }

    private fun feedCoverRect(bits: Bits): Rect {
        val root = bits.rootBounds
        val gap = 4
        val estimatedTop = root.top + (root.height() * 0.32).toInt()
        val estimatedBottom = root.top + (root.height() * 0.82).toInt()
        val top = if (bits.storiesBottom > root.top) bits.storiesBottom + gap else estimatedTop
        val bottom = if (bits.tabTop < root.bottom) bits.tabTop - gap else estimatedBottom
        val coverTop = top.coerceAtMost(bottom - 1)
        val coverBottom = bottom.coerceAtLeast(coverTop + 1)
        return Rect(root.left, coverTop, root.right, coverBottom)
    }

    private fun isStoryTray(
        id: String,
        labelBlob: String,
        bounds: Rect,
        rootBounds: Rect,
        storiesBand: Int
    ): Boolean {
        if (bounds.top > storiesBand) return false
        if (bounds.height() > rootBounds.height() * 0.35f) return false
        if (labelBlob.contains("your story") || labelBlob.contains("你的故事")) return true
        return id.contains("stories_tray") ||
            id.contains("story_tray") ||
            id.contains("reel_ring")
    }

    private fun isAddCommentLabel(raw: String): Boolean {
        val label = raw.lowercase().replace('…', '.')
        return label.contains("add comment") ||
            label.contains("add a comment") ||
            label.contains("添加评论")
    }

    private fun isBottomTabLabel(raw: String): Boolean {
        val label = raw.lowercase()
        return label.contains("home") || label.contains("主页") || label.contains("首页") ||
            label.contains("reels") || label == "视频" ||
            label.contains("messages") || label.contains("direct") ||
            label.contains("消息") || label.contains("messenger") ||
            label.contains("search") || label.contains("explore") || label.contains("搜索") ||
            label.contains("profile") || label.contains("个人")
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

    private class WalkBudget(var left: Int)

    private fun walk(
        node: AccessibilityNodeInfo,
        depth: Int,
        maxDepth: Int,
        budget: WalkBudget,
        visit: (AccessibilityNodeInfo) -> Unit
    ) {
        if (budget.left <= 0) return
        budget.left--
        visit(node)
        if (depth >= maxDepth) return
        val count = node.childCount
        for (i in 0 until count) {
            if (budget.left <= 0) return
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            } ?: continue
            try {
                walk(child, depth + 1, maxDepth, budget, visit)
            } finally {
                child.recycle()
            }
        }
    }
}
