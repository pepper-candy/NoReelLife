package com.noreellife.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Middle-of-screen frost over home-feed posts.
 * Stories, the top bar, and the bottom tabs stay clear.
 * Touches pass through so the feed can still scroll.
 */
object FeedCover {

    fun params(windowType: Int, bounds: Rect): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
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
        return params
    }

    fun createView(context: Context): View = FrostView(context)

    fun place(params: WindowManager.LayoutParams, bounds: Rect) {
        params.x = bounds.left
        params.y = bounds.top
        params.width = bounds.width().coerceAtLeast(1)
        params.height = bounds.height().coerceAtLeast(1)
    }
}

/** Translucent frost. Not a dark sheet, and not a window blur-behind. */
private class FrostView(context: Context) : View(context) {
    private val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99F7F4F8.toInt()
    }
    private val haze = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55E8DFF0.toInt()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, wash)
        canvas.drawRect(0f, 0f, w, h, haze)
    }
}
