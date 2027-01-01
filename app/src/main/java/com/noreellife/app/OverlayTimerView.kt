package com.noreellife.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.util.TypedValue
import android.view.RoundedCorner
import android.view.View
import android.view.WindowInsets

/**
 * Rounded top-and-side outline. Taps pass through.
 * No bottom edge, so the gesture bar stays clear.
 */
class OverlayTimerView(context: Context) : View(context) {

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFF4A261.toInt()
        strokeWidth = dp(6f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val path = Path()
    private val topLeft = RectF()
    private val topRight = RectF()
    private var hardwareTopLeft = 0f
    private var hardwareTopRight = 0f
    private var bottomClearance = 0f

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        readHardwareCorners(insets)
        bottomClearance = bottomInset(insets)
        invalidate()
        return super.onApplyWindowInsets(insets)
    }

    override fun onDraw(canvas: Canvas) {
        val fallback = dp(40f)
        val leftHardware = if (hardwareTopLeft > 0f) hardwareTopLeft else fallback
        val rightHardware = if (hardwareTopRight > 0f) hardwareTopRight else fallback
        val inset = dp(2f) + borderPaint.strokeWidth / 2f
        val leftRadius = (leftHardware - inset).coerceAtLeast(dp(12f))
        val rightRadius = (rightHardware - inset).coerceAtLeast(dp(12f))
        val left = inset
        val right = width - inset
        val top = inset
        val bottomPad = if (bottomClearance > 0f) bottomClearance else dp(28f)
        val bottom = height - bottomPad

        topLeft.set(left, top, left + leftRadius * 2f, top + leftRadius * 2f)
        topRight.set(right - rightRadius * 2f, top, right, top + rightRadius * 2f)

        path.reset()
        path.moveTo(left, bottom)
        path.lineTo(left, top + leftRadius)
        path.arcTo(topLeft, 180f, 90f, false)
        path.lineTo(right - rightRadius, top)
        path.arcTo(topRight, 270f, 90f, false)
        path.lineTo(right, bottom)
        canvas.drawPath(path, borderPaint)
    }

    private fun readHardwareCorners(insets: WindowInsets) {
        val fallback = dp(40f)
        if (Build.VERSION.SDK_INT >= 31) {
            val left = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            val right = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
            hardwareTopLeft = if (left > 0) left.toFloat() else fallback
            hardwareTopRight = if (right > 0) right.toFloat() else fallback
        } else {
            hardwareTopLeft = fallback
            hardwareTopRight = fallback
        }
    }

    private fun bottomInset(insets: WindowInsets): Float {
        val minClear = dp(28f)
        val gesture = if (Build.VERSION.SDK_INT >= 29) {
            insets.systemGestureInsets.bottom.toFloat()
        } else {
            0f
        }
        val nav = if (Build.VERSION.SDK_INT >= 30) {
            insets.getInsets(WindowInsets.Type.navigationBars()).bottom.toFloat()
        } else {
            insets.systemWindowInsetBottom.toFloat()
        }
        return maxOf(minClear, gesture, nav)
    }

    private fun dp(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }
}
