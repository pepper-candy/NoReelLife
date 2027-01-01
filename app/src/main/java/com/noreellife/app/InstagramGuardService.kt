package com.noreellife.app

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = AppPrefs(this)
        instance = this
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        removeWarningNow()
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
        if (now - lastEventAt < 180L) return
        lastEventAt = now

        if (!prefs.sessionIsActive()) {
            if (prefs.sessionRunning && prefs.remainingMillis() <= 0L) {
                SessionController(this).endBecauseTimeUp()
            }
            SessionUiState.guideMessage = null
            hideWarningInternal()
            return
        }

        val borrowed = resolveInstagramRoot() ?: return
        val root = borrowed.node
        val screen = try {
            InstagramScreenReader.classify(root, previousScreen, prefs.dmLinkIsNormalMessage)
        } catch (_: Exception) {
            IgScreen.OTHER
        } finally {
            if (borrowed.recycleAfter) {
                try {
                    root.recycle()
                } catch (_: Exception) {
                }
            }
        }

        if (screen != previousScreen) {
            Log.d(TAG, "screen=$screen previous=$previousScreen")
        }

        applyRules(screen)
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

    private fun applyRules(screen: IgScreen) {
        if (screen == IgScreen.DMS && prefs.allowDms) {
            SessionUiState.guideMessage = null
            hideWarningInternal()
            dismissedFor = null
            return
        }

        if (screen != IgScreen.DMS) {
            maybeGuideToDms()
        } else {
            SessionUiState.guideMessage = null
        }

        if (screen == IgScreen.HOME_FEED) {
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
            screen == IgScreen.POSTING_STORY && !prefs.allowPostingStories ->
                getString(R.string.warning_posting)
            screen == IgScreen.DMS && !prefs.allowDms ->
                getString(R.string.warning_dms)
            else -> null
        }
    }

    private fun maybeGuideToDms() {
        if (!prefs.guideBackToDmsIsSoftReminder || !prefs.isDmFocusedSession()) {
            SessionUiState.guideMessage = null
            return
        }
        SessionUiState.guideMessage = getString(R.string.guide_back_to_dms)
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
                Log.d(TAG, "warning shown screen=$screen reason=$body")
            } catch (_: Exception) {
                warningView = null
            }
        }
    }

    private fun hideWarningInternal() {
        main.post { removeWarningNow() }
    }

    private fun removeWarningNow() {
        val view = warningView ?: return
        warningView = null
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (_: Exception) {
        }
    }

    private data class BorrowedRoot(
        val node: AccessibilityNodeInfo,
        val recycleAfter: Boolean
    )

    companion object {
        private const val TAG = "NoReelLifeGuard"

        @Volatile
        private var instance: InstagramGuardService? = null

        fun isConnected(): Boolean = instance != null

        fun hideWarning() {
            instance?.hideWarningInternal()
        }
    }
}
