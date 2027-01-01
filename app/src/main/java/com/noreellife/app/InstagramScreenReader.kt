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
                "hasSendMessageBar=${bits.hasSendMessageBar} " +
                "hasBottomNav=${bits.hasBottomNav} screen=$screen"
        )
        return ScreenRead(screen, feedCoverRect(bits))
    }

    fun debugSnapshot(
        root: AccessibilityNodeInfo,
        previous: IgScreen,
        dmLinkIsNormalMessage: Boolean,
        warningShowing: Boolean,
        warningText: String?
    ): String {
        val bits = collect(root)
        val screen = classifyFromBits(
            bits,
            previous,
            dmLinkIsNormalMessage,
            bits.blob,
            bits.idsBlob,
            bits.selectedBottomTab
        )
        return formatSnapshot(bits, screen, previous, warningShowing, warningText, note = null)
    }

    fun debugSnapshotNoWindow(
        previous: IgScreen,
        warningShowing: Boolean,
        warningText: String?
    ): String {
        return formatSnapshot(
            bits = null,
            screen = null,
            previous = previous,
            warningShowing = warningShowing,
            warningText = warningText,
            note = "no Instagram window"
        )
    }

    private fun formatSnapshot(
        bits: Bits?,
        screen: IgScreen?,
        previous: IgScreen,
        warningShowing: Boolean,
        warningText: String?,
        note: String?
    ): String {
        val ids = bits?.idsBlob.orEmpty()
        return buildString {
            appendLine("NoReelLife snapshot")
            appendLine("screen=${screen?.name ?: "none"}")
            appendLine("previous=${previous.name}")
            appendLine("selectedTab=${bits?.selectedBottomTab ?: "none"}")
            appendLine("warning=${if (warningShowing) "yes" else "no"}")
            if (warningShowing && !warningText.isNullOrBlank()) {
                appendLine("warningText=$warningText")
            }
            appendLine("hasTopReelsTitle=${bits?.hasTopReelsTitle ?: false}")
            appendLine("hasTopFriends=${bits?.hasTopFriends ?: false}")
            appendLine("hasTopBack=${bits?.hasTopBack ?: false}")
            appendLine("hasFullScreenCommentBar=${bits?.hasFullScreenCommentBar ?: false}")
            appendLine("hasSendMessageBar=${bits?.hasSendMessageBar ?: false}")
            appendLine("hasBottomNav=${bits?.hasBottomNav ?: false}")
            appendLine("ids.clips_viewer=${ids.contains("clips_viewer")}")
            appendLine("ids.reel_viewer=${ids.contains("reel_viewer")}")
            appendLine("ids.direct_thread=${ids.contains("direct_thread")}")
            appendLine("ids.thread_composer=${ids.contains("thread_composer")}")
            val labels = bits?.uiLabels.orEmpty().joinToString(", ")
            appendLine("labels=${labels.ifBlank { "none" }}")
            appendLine("a11yCheckMs=${InstagramGuardService.A11Y_CHECK_MIN_MS}")
            if (!note.isNullOrBlank()) {
                appendLine("note=$note")
            }
        }.trimEnd()
    }

    private fun classifyFromBits(
        bits: Bits,
        previous: IgScreen,
        dmLinkIsNormalMessage: Boolean,
        blob: String,
        ids: String,
        selectedTab: String?
    ): IgScreen {
        // Camera / Add to story is posting, not Reels, and never warns.
        if (looksLikeStoryPosting(bits, blob, ids)) {
            return IgScreen.STORY_POSTING
        }

        // Opened Story, including a story ad and one opened from DMs.
        if (looksLikeOpenedStoryViewer(bits, blob, ids, selectedTab)) {
            return IgScreen.STORIES
        }

        // Reels tab / viewer before profile. Reels title + Friends is the Reels tab.
        if (looksLikeReelsScreen(bits, ids, selectedTab) &&
            !looksLikeOwnProfile(bits, blob, ids, selectedTab)
        ) {
            return IgScreen.REELS
        }

        if (looksLikeOwnProfile(bits, blob, ids, selectedTab)) {
            return IgScreen.PROFILE
        }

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

        // Tabs still showing: not a full-screen Reel or Story viewer.
        if (bits.hasBottomNav) {
            if (selectedTab == "reels") return IgScreen.REELS
            if (selectedTab == "profile") return IgScreen.PROFILE
            if (selectedTab == "messages" || inDm) return IgScreen.DMS
            if (looksLikeSharedMedia(blob, ids) && !looksLikeReelPlayer(bits, ids)) {
                return IgScreen.DMS
            }
            if (selectedTab == "search") {
                return IgScreen.OTHER
            }
            return IgScreen.HOME_FEED
        }

        if (bits.hasStoriesTray) {
            return IgScreen.HOME_FEED
        }

        if (inDm && !fullScreenViewer) {
            return IgScreen.DMS
        }

        if (inDm && fullScreenViewer && looksLikeSharedMedia(blob, ids)) {
            return IgScreen.SHARED_FROM_DM
        }

        if (previous == IgScreen.DMS && fullScreenViewer && looksLikeReelPlayer(bits, ids)) {
            return IgScreen.SHARED_FROM_DM
        }

        if (!dmLinkIsNormalMessage && previous == IgScreen.DMS && fullScreenViewer && hasReelUrl) {
            return IgScreen.SHARED_FROM_DM
        }

        // Reels tab or full-screen viewer only. A Reel in the home feed is not Reels.
        if (selectedTab == "reels" || looksLikeReelPlayer(bits, ids)) {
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
    // clips_viewer alone is not Reels on profile or an opened Story.
    private fun looksLikeReelPlayer(bits: Bits, ids: String): Boolean {
        if (bits.hasSendMessageBar && !bits.hasFullScreenCommentBar) return false
        if (bits.hasBottomNav && bits.selectedBottomTab != "reels") return false
        if (looksLikeOwnProfile(bits, bits.blob, ids, bits.selectedBottomTab)) return false
        return ids.contains("clips_viewer")
    }

    private fun looksLikeFullScreenReelViewer(bits: Bits): Boolean {
        // Bottom tabs mean this is not a full-screen Reel. Reels tab is handled later.
        if (bits.hasBottomNav) return false
        if (bits.hasSendMessageBar && !bits.hasFullScreenCommentBar) return false
        val ids = bits.idsBlob
        if (looksLikeOwnProfile(bits, bits.blob, ids, bits.selectedBottomTab)) return false
        if (ids.contains("clips_viewer")) return true
        if (bits.hasTopBack && bits.hasTopReelsTitle) return true
        if (bits.hasTopReelsTitle && bits.hasTopFriends) return true
        if (bits.hasTopReelsTitle && bits.hasFullScreenCommentBar) return true
        return bits.hasFullScreenCommentBar && bits.hasReelOverlay
    }

    // Reels tab has a Reels title and Friends. Story ads use Send message instead.
    private fun looksLikeReelsScreen(
        bits: Bits,
        ids: String,
        selectedTab: String?
    ): Boolean {
        if (bits.hasSendMessageBar && !bits.hasFullScreenCommentBar) return false
        if (selectedTab == "reels") return true
        if (bits.hasTopReelsTitle && bits.hasTopFriends) return true
        return ids.contains("clips_viewer")
    }

    // Own profile only. The Reels tab also has a profile tab id in the bar.
    private fun looksLikeOwnProfile(
        bits: Bits,
        blob: String,
        ids: String,
        selectedTab: String?
    ): Boolean {
        if (bits.hasSendMessageBar) return false
        if (bits.hasTopReelsTitle && bits.hasTopFriends) return false
        if (selectedTab == "profile") return true
        if (containsAny(blob, "edit profile", "share profile", "编辑主页", "分享主页", "編輯檔案")) {
            return true
        }
        return ids.contains("profile_header") ||
            ids.contains("row_profile_header")
    }

    // Camera / Add to story, including POST / STORY / REEL / LIVE.
    private fun looksLikeStoryPosting(bits: Bits, blob: String, ids: String): Boolean {
        if (ids.contains("clips_viewer")) return false
        if (bits.hasPostingModes) return true
        // Home stories row can mention Add to story. That is still the feed.
        if (bits.hasBottomNav || bits.hasStoriesTray) return false
        if (containsAny(blob, "add to story", "添加到快拍", "加入快拍", "加入故事")) return true
        return ids.contains("quick_capture") ||
            ids.contains("camera_view") ||
            ids.contains("creation_tab")
    }

    // Opened Story viewer, not the home-feed stories row.
    private fun looksLikeOpenedStoryViewer(
        bits: Bits,
        blob: String,
        ids: String,
        selectedTab: String?
    ): Boolean {
        if (looksLikeStoryPosting(bits, blob, ids)) return false

        val storyProgress = ids.contains("reel_progress") ||
            ids.contains("story_progress") ||
            ids.contains("stories_progress")
        val reelViewer = ids.contains("reel_viewer")
        val sendMessage = bits.hasSendMessageBar
        if (selectedTab == "reels" && !sendMessage) return false

        // Story ads can use clips_viewer. Send message is the Story reply bar.
        if (sendMessage && !bits.hasFullScreenCommentBar && !bits.hasBottomNav) {
            return true
        }

        // The stories row ("Your story") is the home feed, not an opened Story.
        if (bits.hasStoriesTray && !sendMessage && !storyProgress &&
            !(reelViewer && !bits.hasBottomNav)
        ) {
            return false
        }
        if (bits.hasBottomNav && !sendMessage && !storyProgress && !reelViewer) {
            return false
        }

        if (sendMessage && (reelViewer || storyProgress)) return true
        if (sendMessage && !bits.hasBottomNav && !ids.contains("direct_thread") &&
            !ids.contains("thread_composer")
        ) {
            return true
        }
        if (storyProgress && reelViewer) return true
        // reel_viewer is a Story unless this is a shared post or Reel.
        if (reelViewer && !bits.hasBottomNav && !looksLikeSharedMedia(blob, ids)) return true
        return false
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
        val hasSendMessageBar: Boolean,
        val hasBottomNav: Boolean,
        val hasReelOverlay: Boolean,
        val hasStoriesTray: Boolean,
        val hasPostingModes: Boolean,
        val rootBounds: Rect,
        val storiesBottom: Int,
        val tabTop: Int,
        val uiLabels: List<String>
    )

    private fun collect(root: AccessibilityNodeInfo): Bits {
        val texts = ArrayList<String>(64)
        val ids = ArrayList<String>(32)
        val selectedTabs = ArrayList<String>(4)
        val uiLabels = linkedSetOf<String>()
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
        var hasSendMessageBar = false
        var hasBottomNav = false
        var hasReelOverlay = false
        var storiesBottom = 0
        var tabTop = Int.MAX_VALUE
        val postingModes = mutableSetOf<String>()
        val tabBand = rootBounds.top + (rootBounds.height() * 0.75).toInt()
        val storiesBand = rootBounds.top + (rootBounds.height() * 0.40).toInt()

        walk(root, 0, MAX_WALK_DEPTH, WalkBudget(MAX_WALK_NODES)) { node ->
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let {
                texts.add(it)
                canonicalUiLabel(it)?.let { label -> uiLabels.add(label) }
            }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let {
                texts.add(it)
                canonicalUiLabel(it)?.let { label -> uiLabels.add(label) }
            }
            node.hintText?.toString()?.takeIf { it.isNotBlank() }?.let {
                texts.add(it)
                canonicalUiLabel(it)?.let { label -> uiLabels.add(label) }
            }
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            if (id.isNotBlank()) ids.add(id)
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val titleText = node.text?.toString().orEmpty()
            val desc = node.contentDescription?.toString().orEmpty()
            val hint = node.hintText?.toString().orEmpty()
            val labelBlob = "$titleText $desc $hint".lowercase()
            notePostingMode(titleText, postingModes)
            notePostingMode(desc, postingModes)
            if (bounds.top >= bottomLine) {
                val label = "$desc $titleText".trim()
                if (label.isNotBlank()) {
                    if (node.isSelected) selectedTabs.add(label)
                    if (isBottomTabLabel(label)) hasBottomNav = true
                }
            }
            if (bounds.top >= tabBand && bounds.height() > 8) {
                tabFromId(id)?.let { name ->
                    hasBottomNav = true
                    if (node.isSelected) selectedTabs.add(name)
                }
                if (isBottomTabLabel("$desc $titleText")) {
                    if (bounds.top < tabTop) tabTop = bounds.top
                }
            }
            if (isStoryTray(id, labelBlob, bounds, rootBounds, storiesBand) &&
                bounds.bottom > storiesBottom
            ) {
                storiesBottom = bounds.bottom
            }
            if (bounds.top <= topLine) {
                if (isBackControl(titleText) || isBackControl(desc)) {
                    hasTopBack = true
                }
                if (isReelsTitle(titleText) || isReelsTitle(desc)) {
                    hasTopReelsTitle = true
                }
                if (isFriendsTitle(titleText) || isFriendsTitle(desc)) {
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
            if (bounds.bottom >= bottomBand) {
                val bottomLabel = "$titleText $hint $desc"
                if (isAddCommentLabel(bottomLabel)) {
                    hasFullScreenCommentBar = true
                }
                if (isSendMessageLabel(bottomLabel)) {
                    hasSendMessageBar = true
                }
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
        if (isReelsTitle(topTitle)) {
            hasTopReelsTitle = true
        }
        if (isFriendsTitle(topTitle)) {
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
            hasSendMessageBar,
            hasBottomNav,
            hasReelOverlay,
            storiesBottom > rootBounds.top,
            postingModes.size >= 3,
            rootBounds,
            storiesBottom,
            tabTop,
            uiLabels.toList()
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

    private fun tabFromId(id: String): String? {
        return when {
            id.contains("profile_tab") -> "profile"
            id.contains("feed_tab") || id.contains("home_tab") -> "home"
            id.contains("clips_tab") || id.contains("reels_tab") -> "reels"
            id.contains("search_tab") || id.contains("explore_tab") -> "search"
            id.contains("direct_tab") || id.contains("news_tab") -> "messages"
            else -> null
        }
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

    // Back/Close only. "Follow back" is not a back control.
    private fun isBackControl(raw: String): Boolean {
        val label = raw.lowercase().trim().replace('…', '.')
        if (label.isEmpty() || label.length > 24) return false
        if (label.contains("follow")) return false
        return label == "back" ||
            label == "close" ||
            label == "navigate up" ||
            label == "返回" ||
            label == "关闭" ||
            label == "關閉" ||
            label == "back button" ||
            label == "close button" ||
            label.startsWith("navigate up")
    }

    private fun isReelsTitle(raw: String): Boolean {
        val label = raw.lowercase().trim()
        return label == "reels" || label == "视频" || label.startsWith("reels ")
    }

    private fun isFriendsTitle(raw: String): Boolean {
        val label = raw.lowercase().trim()
        return label == "friends" || label == "好友" || label.startsWith("friends ")
    }

    private fun notePostingMode(raw: String, modes: MutableSet<String>) {
        val label = raw.lowercase().trim()
        if (label.length > 8) return
        when (label) {
            "post", "帖子" -> modes.add("post")
            "story", "快拍" -> modes.add("story")
            "reel", "reels" -> modes.add("reel")
            "live", "直播" -> modes.add("live")
        }
    }

    private fun isAddCommentLabel(raw: String): Boolean {
        val label = raw.lowercase().replace('…', '.')
        return label.contains("add comment") ||
            label.contains("add a comment") ||
            label.contains("添加评论")
    }

    private fun isSendMessageLabel(raw: String): Boolean {
        val label = raw.lowercase()
        return label.contains("send message") ||
            label.contains("发送消息") ||
            label.contains("傳送訊息") ||
            label.contains("发消息")
    }

    // Screen chrome only. Skips captions, DMs, and usernames.
    private fun canonicalUiLabel(raw: String): String? {
        val label = raw.lowercase().trim().replace('…', '.')
        if (label.isEmpty() || label.length > 28) return null
        return when {
            isSendMessageLabel(label) -> "Send message"
            isAddCommentLabel(label) -> "Add comment"
            label == "reels" || label == "视频" || label.startsWith("reels ") -> "Reels"
            label == "friends" || label == "好友" || label.startsWith("friends ") -> "Friends"
            label == "home" || label == "主页" || label == "首页" || label.startsWith("home ") -> "Home"
            label == "messages" || label == "inbox" || label == "messenger" ||
                label == "消息" || label == "私信" || label.startsWith("messages ") -> "Messages"
            else -> null
        }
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
        if (mapped.contains("profile")) return "profile"
        if (mapped.contains("home")) return "home"
        if (mapped.contains("messages")) return "messages"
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
