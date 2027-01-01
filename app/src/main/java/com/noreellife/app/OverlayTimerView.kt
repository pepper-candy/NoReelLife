package com.noreellife.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets

/**
 * Short Instagram-colored bar on the top edge. Taps pass through.
 * It drifts left and right in the middle half of the screen.
 */
class OverlayTimerView(context: Context) : View(context) {

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val colors = intArrayOf(
        0xFF833AB4.toInt(),
        0xFFC13584.toInt(),
        0xFFE1306C.toInt(),
        0xFFF77737.toInt(),
        0xFFFCAF45.toInt()
    )

    private var topInset = 0f
    private var drift = 0f
    private var driftDir = 1f

    private val driftTick = object : Runnable {
        override fun run() {
            drift += driftDir * 0.012f
            if (drift >= 1f) {
                drift = 1f
                driftDir = -1f
            } else if (drift <= 0f) {
                drift = 0f
                driftDir = 1f
            }
            invalidate()
            postDelayed(this, 16L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(driftTick)
        post(driftTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(driftTick)
        super.onDetachedFromWindow()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        topInset = statusTop(insets)
        invalidate()
        return super.onApplyWindowInsets(insets)
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0) return
        val inset = if (topInset > 0f) topInset else fallbackStatusTop()
        val barHeight = dp(4f)
        val zoneLeft = width * 0.25f
        val zoneRight = width * 0.75f
        val barWidth = width * 0.22f
        val minX = zoneLeft
        val maxX = (zoneRight - barWidth).coerceAtLeast(minX)
        val x = minX + (maxX - minX) * drift
        val y = inset + dp(2f)
        barPaint.shader = LinearGradient(
            x,
            y,
            x + barWidth,
            y,
            colors,
            null,
            Shader.TileMode.CLAMP
        )
        val radius = barHeight / 2f
        canvas.drawRoundRect(x, y, x + barWidth, y + barHeight, radius, radius, barPaint)
    }

    private fun statusTop(insets: WindowInsets): Float {
        return if (Build.VERSION.SDK_INT >= 30) {
            insets.getInsets(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
            ).top.toFloat()
        } else {
            insets.systemWindowInsetTop.toFloat()
        }
    }

    private fun fallbackStatusTop(): Float {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id).toFloat() else dp(48f)
    }

    private fun dp(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }
}
