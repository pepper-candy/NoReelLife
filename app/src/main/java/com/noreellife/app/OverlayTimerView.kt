package com.noreellife.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.TypedValue
import android.view.View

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

    override fun onDraw(canvas: Canvas) {
        val inset = borderPaint.strokeWidth / 2f
        val radius = dp(36f)
        val left = inset
        val right = width - inset
        val top = inset
        // Stop above the gesture bar. Do not draw the bottom edge.
        val bottom = height - dp(28f)

        topLeft.set(left, top, left + radius * 2f, top + radius * 2f)
        topRight.set(right - radius * 2f, top, right, top + radius * 2f)

        path.reset()
        path.moveTo(left, bottom)
        path.lineTo(left, top + radius)
        path.arcTo(topLeft, 180f, 90f, false)
        path.lineTo(right - radius, top)
        path.arcTo(topRight, 270f, 90f, false)
        path.lineTo(right, bottom)
        canvas.drawPath(path, borderPaint)
    }

    private fun dp(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }
}
