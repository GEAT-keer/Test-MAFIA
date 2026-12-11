package com.mafia.game.ui.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

class MafiaEmblemLoaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5B94C")
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
    }

    private val goldFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5B94C")
        style = Paint.Style.FILL
    }

    private val ringRect = RectF()
    private var rotationAngle = 0f
    private var animator: ValueAnimator? = null

    init {
        startRotation()
    }

    private fun startRotation() {
        animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 2400
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                rotationAngle = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (animator?.isRunning == false) {
            animator?.start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (width.coerceAtMost(height) / 2f) - (8f * resources.displayMetrics.density)

        canvas.save()
        canvas.rotate(rotationAngle, cx, cy)

        // Outer ring
        ringRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(ringRect, 0f, 360f, false, goldPaint)

        // Inner nodes
        val innerRadius = radius * 0.6f
        for (i in 0 until 4) {
            val angle = (i * 90f) * (Math.PI / 180f).toFloat()
            val x = cx + innerRadius * cos(angle)
            val y = cy + innerRadius * sin(angle)
            canvas.drawCircle(x, y, 4f * resources.displayMetrics.density, goldFillPaint)
        }

        // Center rhombus / emblem
        val diamondRadius = radius * 0.35f
        val path = Path().apply {
            moveTo(cx, cy - diamondRadius)
            lineTo(cx + diamondRadius, cy)
            lineTo(cx, cy + diamondRadius)
            lineTo(cx - diamondRadius, cy)
            close()
        }
        goldPaint.style = Paint.Style.FILL
        canvas.drawPath(path, goldPaint)
        goldPaint.style = Paint.Style.STROKE

        canvas.restore()
    }
}
