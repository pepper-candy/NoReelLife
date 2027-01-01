package com.noreellife.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets

/**
 * Instagram-colored bar on the top edge. Taps pass through.
 * Length is remaining time. It shrinks toward the middle of the screen.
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

    private val shifted = IntArray(colors.size)
    private var topInset = 0f
    private var phase = 0f
    private var totalMillis = 1L
    private var endElapsed = 0L

    private val colorTick = object : Runnable {
        override fun run() {
            phase += 0.02f
            val n = colors.size.toFloat()
            if (phase >= n) phase -= n
            invalidate()
            postDelayed(this, 16L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(colorTick)
        post(colorTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(colorTick)
        super.onDetachedFromWindow()
    }

    fun setRemaining(remaining: Long, total: Long) {
        totalMillis = total.coerceAtLeast(1L)
        endElapsed = SystemClock.elapsedRealtime() + remaining.coerceAtLeast(0L)
        invalidate()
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
        val side = dp(8f)
        val maxWidth = (width - side * 2f).coerceAtLeast(0f)
        val barWidth = maxWidth * remainingFraction()
        if (barWidth <= 0f) return
        val x = (width - barWidth) / 2f
        val y = inset + dp(2f)
        shiftColors()
        barPaint.shader = LinearGradient(
            x,
            y,
            x + barWidth,
            y,
            shifted,
            null,
            Shader.TileMode.CLAMP
        )
        val radius = barHeight / 2f
        canvas.drawRoundRect(x, y, x + barWidth, y + barHeight, radius, radius, barPaint)
    }

    private fun remainingFraction(): Float {
        val left = (endElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        return (left.toFloat() / totalMillis).coerceIn(0f, 1f)
    }

    private fun shiftColors() {
        val n = colors.size
        for (i in 0 until n) {
            val t = phase + i
            val i0 = t.toInt() % n
            val i1 = (i0 + 1) % n
            val f = t - t.toInt()
            shifted[i] = lerpColor(colors[i0], colors[i1], f)
        }
    }

    private fun lerpColor(from: Int, to: Int, t: Float): Int {
        val a = t.coerceIn(0f, 1f)
        return Color.argb(
            255,
            (Color.red(from) + (Color.red(to) - Color.red(from)) * a).toInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * a).toInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * a).toInt()
        )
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
