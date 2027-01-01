package com.noreellife.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.View

/**
 * Draws a colored border and the remaining time.
 *
 * Touches pass through this view. It is a reminder, not a lock.
 */
class OverlayTimerView(context: Context) : View(context) {

    var remainingText: String = "5:00"
        set(value) {
            field = value
            invalidate()
        }

    var guideText: String? = null
        set(value) {
            field = value
            invalidate()
        }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFF4A261.toInt()
        strokeWidth = dp(10f)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = dp(18f)
        setShadowLayer(dp(4f), 0f, 0f, 0xCC000000.toInt())
    }

    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = dp(14f)
        setShadowLayer(dp(4f), 0f, 0f, 0xCC000000.toInt())
    }

    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val inset = borderPaint.strokeWidth / 2f
        rect.set(inset, inset, width - inset, height - inset)
        canvas.drawRect(rect, borderPaint)

        val top = borderPaint.strokeWidth + dp(18f)
        canvas.drawText(remainingText, width / 2f, top, textPaint)

        val guide = guideText
        if (!guide.isNullOrBlank()) {
            val bottom = height - borderPaint.strokeWidth - dp(8f)
            canvas.drawText(guide, width / 2f, bottom, guidePaint)
        }
    }

    private fun dp(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        )
    }
}
