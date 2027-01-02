package com.noreellife.app

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton

/**
 * Reads the Instagram screen while a session is running.
 *
 * Prohibited screens get a warning with Dismiss or Return.
 * Return presses Back once. This does not auto-leave or force-stop Instagram.
 * The home feed is never blocked.
 */
class InstagramGuardService : AccessibilityService() {

    private lateinit var prefs: AppPrefs
    private val main = Handler(Looper.getMainLooper())
    private var previousScreen: IgScreen = IgScreen.OTHER
    private var lastEventAt = 0L
    private var dismissedFor: IgScreen? = null
    @Volatile
    private var warningView: android.view.View? = null
    @Volatile
    private var warningText: String? = null
    private var flagView: View? = null
    private var flagParams: WindowManager.LayoutParams? = null
    private var flagDragStartX = 0f
    private var flagDragStartY = 0f
    private var flagParamX = 0
    private var flagParamY = 0
    private var flagDragging = false
    private var coverView: View? = null
    private var coverParams: WindowManager.LayoutParams? = null
    private val lastCover = Rect()

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = AppPrefs(this)
        instance = this
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        removeWarningNow()
        hideFeedCoverNow()
        hideDebugFlag()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {
        // Required by Android.
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != AppPrefs.INSTAGRAM_PACKAGE &&
            pkg != AppPrefs.INSTAGRAM_LITE_PACKAGE &&
            pkg != packageName
        ) {
            return
        }

        val now = SystemClock.uptimeMillis()
        if (now - lastEventAt < A11Y_CHECK_MIN_MS) return
        lastEventAt = now

        if (!prefs.sessionIsActive()) {
            if (prefs.sessionRunning && prefs.remainingMillis() <= 0L) {
                SessionController(this).endBecauseTimeUp()
            }
            hideWarningInternal()
            hideFeedCover()
            hideDebugFlag()
            return
        }

        // Other-app sessions are overlay-timer only.
        if (!prefs.sessionIsInstagram()) {
            hideWarningInternal()
            hideFeedCover()
            hideDebugFlag()
            return
        }

        if (prefs.debugSnapshots && flagView == null) {
            main.post { showDebugFlag() }
        } else if (!prefs.debugSnapshots) {
            hideDebugFlag()
        }

        val borrowed = resolveInstagramRoot() ?: return
        val root = borrowed.node
        val read = try {
            InstagramScreenReader.classify(root, previousScreen, prefs.dmLinkIsNormalMessage)
        } catch (_: Exception) {
            InstagramScreenReader.ScreenRead(IgScreen.OTHER, Rect())
        } finally {
            if (borrowed.recycleAfter) {
                try {
                    root.recycle()
                } catch (_: Exception) {
                }
            }
        }
        val screen = read.screen

        if (screen != previousScreen) {
            Log.d(TAG, "screen=$screen previous=$previousScreen")
        }

        applyRules(screen, read.feedCover)
        previousScreen = screen
    }

    private fun resolveInstagramRoot(): BorrowedRoot? {
        val active = rootInActiveWindow
        if (isInstagramPkg(active?.packageName)) {
            return BorrowedRoot(active!!, recycleAfter = false)
        }
        val windows = try {
            windows
        } catch (_: Exception) {
            null
        } ?: return null
        for (window in windows) {
            val root = try {
                window.root
            } catch (_: Exception) {
                null
            } ?: continue
            if (isInstagramPkg(root.packageName)) {
                return BorrowedRoot(root, recycleAfter = true)
            }
            try {
                root.recycle()
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun isInstagramPkg(pkg: CharSequence?): Boolean {
        val name = pkg?.toString() ?: return false
        return name == AppPrefs.INSTAGRAM_PACKAGE || name == AppPrefs.INSTAGRAM_LITE_PACKAGE
    }

    private fun applyRules(screen: IgScreen, feedCover: Rect) {
        if (screen == IgScreen.HOME_FEED) {
            showFeedCover(feedCover)
        } else {
            hideFeedCover()
        }

        if (screen == IgScreen.DMS && prefs.allowDms) {
            hideWarningInternal()
            dismissedFor = null
            return
        }

        if (screen == IgScreen.HOME_FEED ||
            screen == IgScreen.STORY_POSTING ||
            screen == IgScreen.PROFILE
        ) {
            hideWarningInternal()
            dismissedFor = null
            return
        }

        val prohibited = prohibitedReason(screen)
        if (prohibited == null) {
            if (screen == IgScreen.OTHER && warningView != null) return
            hideWarningInternal()
            if (dismissedFor != null && dismissedFor != screen) {
                dismissedFor = null
            }
            return
        }

        if (dismissedFor == screen) return
        showWarning(screen, prohibited)
    }

    private fun prohibitedReason(screen: IgScreen): String? {
        return when {
            screen == IgScreen.REELS && prefs.shouldLeaveReel() ->
                getString(R.string.warning_reels)
            screen == IgScreen.SHARED_FROM_DM &&
                (prefs.sharedReelInDmIsSpam || prefs.shouldLeaveReel()) ->
                getString(R.string.warning_shared)
            screen == IgScreen.STORIES && !prefs.allowStories ->
                getString(R.string.warning_stories)
            screen == IgScreen.DMS && !prefs.allowDms ->
                getString(R.string.warning_dms)
            else -> null
        }
    }

    private fun showWarning(screen: IgScreen, body: String) {
        main.post {
            if (warningView != null) return@post
            val themed = ContextThemeWrapper(this, R.style.Theme_NoReelLife)
            val view = LayoutInflater.from(themed).inflate(R.layout.overlay_warning, null)
            view.findViewById<TextView>(R.id.textWarningBody).text = body
            view.findViewById<MaterialButton>(R.id.buttonWarningDismiss).setOnClickListener {
                Log.d(TAG, "warning dismissed screen=$screen")
                dismissedFor = screen
                hideWarningInternal()
            }
            view.findViewById<MaterialButton>(R.id.buttonWarningReturn).setOnClickListener {
                Log.d(TAG, "warning return screen=$screen")
                removeWarningNow()
                main.post { performGlobalAction(GLOBAL_ACTION_BACK) }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            try {
                (getSystemService(WINDOW_SERVICE) as WindowManager).addView(view, params)
                warningView = view
                warningText = body
                restackDebugFlag()
                Log.d(TAG, "warning shown screen=$screen reason=$body")
            } catch (_: Exception) {
                warningView = null
            }
        }
    }

    private fun showFeedCover(bounds: Rect) {
        main.post {
            if (OverlayTimerService.showFeedCover(bounds)) {
                hideFeedCoverNow()
                restackDebugFlag()
                return@post
            }
            showA11yFeedCover(bounds)
            restackDebugFlag()
        }
    }

    private fun hideFeedCover() {
        OverlayTimerService.hideFeedCover()
        main.post { hideFeedCoverNow() }
    }

    private fun showA11yFeedCover(bounds: Rect) {
        if (bounds.height() < 24) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val existing = coverView
        val params = coverParams
        if (existing != null && params != null) {
            if (bounds == lastCover) return
            FeedCover.place(params, bounds)
            try {
                wm.updateViewLayout(existing, params)
                lastCover.set(bounds)
                return
            } catch (_: Exception) {
            }
        }
        hideFeedCoverNow()
        val view = FeedCover.createView(this)
        val next = FeedCover.params(
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            bounds
        )
        try {
            wm.addView(view, next)
            coverView = view
            coverParams = next
            lastCover.set(bounds)
        } catch (_: Exception) {
        }
    }

    private fun hideFeedCoverNow() {
        val view = coverView ?: return
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (_: Exception) {
        }
        coverView = null
        coverParams = null
        lastCover.setEmpty()
    }

    private fun hideWarningInternal() {
        main.post { removeWarningNow() }
    }

    private fun removeWarningNow() {
        val view = warningView ?: return
        warningView = null
        warningText = null
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun showDebugFlag() {
        if (!prefs.sessionIsActive() || !prefs.debugSnapshots) {
            hideDebugFlag()
            return
        }
        if (flagView != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_debug_flag, null)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        if (prefs.hasSavedFlagSpot()) {
            params.x = prefs.flagX
            params.y = prefs.flagY
        } else {
            params.x = defaultFlagX()
            params.y = defaultFlagY()
        }
        view.setOnTouchListener { _, event -> onFlagTouch(event) }
        try {
            wm.addView(view, params)
            flagView = view
            flagParams = params
        } catch (_: Exception) {
            flagView = null
            flagParams = null
        }
    }

    private fun hideDebugFlag() {
        val view = flagView ?: return
        flagView = null
        flagParams = null
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (_: Exception) {
        }
    }

    // Keep the flag above the warning so it can still be tapped.
    private fun restackDebugFlag() {
        val view = flagView ?: return
        val params = flagParams ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            wm.removeView(view)
            wm.addView(view, params)
        } catch (_: Exception) {
            flagView = null
            flagParams = null
        }
    }

    private fun onFlagTouch(event: MotionEvent): Boolean {
        val params = flagParams ?: return false
        val view = flagView ?: return false
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                flagDragStartX = event.rawX
                flagDragStartY = event.rawY
                flagParamX = params.x
                flagParamY = params.y
                flagDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - flagDragStartX).toInt()
                val dy = (event.rawY - flagDragStartY).toInt()
                if (!flagDragging && (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop)) {
                    flagDragging = true
                }
                if (flagDragging) {
                    params.x = flagParamX + dx
                    params.y = flagParamY + dy
                    try {
                        (getSystemService(WINDOW_SERVICE) as WindowManager).updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (flagDragging) {
                    prefs.flagX = params.x
                    prefs.flagY = params.y
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    captureSnapshot()
                }
                flagDragging = false
                return true
            }
        }
        return false
    }

    private fun captureSnapshot() {
        val warningShowing = warningView != null
        val warningBody = warningText
        val previous = previousScreen
        val borrowed = resolveInstagramRoot()
        val text = if (borrowed == null) {
            InstagramScreenReader.debugSnapshotNoWindow(previous, warningShowing, warningBody)
        } else {
            try {
                InstagramScreenReader.debugSnapshot(
                    borrowed.node,
                    previous,
                    prefs.dmLinkIsNormalMessage,
                    warningShowing,
                    warningBody
                )
            } catch (_: Exception) {
                InstagramScreenReader.debugSnapshotNoWindow(previous, warningShowing, warningBody)
            } finally {
                if (borrowed.recycleAfter) {
                    try {
                        borrowed.node.recycle()
                    } catch (_: Exception) {
                    }
                }
            }
        }
        prefs.recordDebugSnapshot(text)
        Log.d(TAG, text)
        Toast.makeText(this, R.string.debug_snapshot_saved, Toast.LENGTH_SHORT).show()
    }

    // Left side, below the camera / status bar. Not top-center.
    private fun defaultFlagX(): Int = dp(16)

    private fun defaultFlagY(): Int = statusBarHeight() + dp(56)

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(48)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private data class BorrowedRoot(
        val node: AccessibilityNodeInfo,
        val recycleAfter: Boolean
    )

    companion object {
        private const val TAG = "NoReelLifeGuard"
        const val A11Y_CHECK_MIN_MS = 5000L

        @Volatile
        private var instance: InstagramGuardService? = null

        fun isConnected(): Boolean = instance != null

        fun hideWarning() {
            instance?.hideWarningInternal()
        }

        fun hideFeedCover() {
            instance?.hideFeedCover()
            OverlayTimerService.hideFeedCover()
        }

        fun showDebugFlag() {
            instance?.main?.post { instance?.showDebugFlag() }
        }

        fun hideDebugFlag() {
            instance?.main?.post { instance?.hideDebugFlag() }
        }
    }
}
