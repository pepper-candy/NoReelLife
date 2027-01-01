package com.noreellife.app

import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Middle-of-screen cover over home-feed posts.
 * Stories, the top bar, and the bottom tabs stay clear.
 */
object FeedCover {
    // Strong frost so posts are not readable if blur-behind is off.
    const val FROST = 0xE61C1C1E.toInt()

    fun params(wm: WindowManager, windowType: Int, bounds: Rect): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val params = WindowManager.LayoutParams(
            bounds.width().coerceAtLeast(1),
            bounds.height().coerceAtLeast(1),
            windowType,
            flags,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = bounds.left
        params.y = bounds.top
        applyBlur(wm, params)
        return params
    }

    fun applyBlur(wm: WindowManager, params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT < 31) return
        if (!wm.isCrossWindowBlurEnabled) return
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        params.blurBehindRadius = 80
    }

    fun bind(view: View) {
        view.setBackgroundColor(FROST)
        view.isClickable = true
        view.isFocusable = false
    }

    fun place(params: WindowManager.LayoutParams, bounds: Rect) {
        params.x = bounds.left
        params.y = bounds.top
        params.width = bounds.width().coerceAtLeast(1)
        params.height = bounds.height().coerceAtLeast(1)
    }
}
