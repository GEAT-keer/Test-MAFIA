package com.mafia.game.ui.profile

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

data class ChartBarData(
    val label: String,
    val percent: Float,
    val colorHex: Int
)

class StatsChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var bars: List<ChartBarData> = emptyList()
    private var animatedValues: FloatArray = floatArrayOf()
    private var animator: ValueAnimator? = null

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F3F4F6")
        textSize = 13f * resources.displayMetrics.scaledDensity
        isFakeBoldText = true
    }

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.RIGHT
        isFakeBoldText = true
    }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#12141A")
    }

    private val trackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2B2F3A")
        style = Paint.Style.STROKE
        strokeWidth = 1f * resources.displayMetrics.density
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val glowDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    fun setBars(newBars: List<ChartBarData>) {
        animator?.cancel()
        val startValues = if (animatedValues.size == newBars.size) animatedValues.clone() else FloatArray(newBars.size) { 0f }
        bars = newBars
        animatedValues = FloatArray(newBars.size) { 0f }

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 750
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val fraction = anim.animatedValue as Float
                for (i in newBars.indices) {
                    val target = newBars[i].percent.coerceIn(0f, 100f)
                    val start = startValues.getOrNull(i) ?: 0f
                    animatedValues[i] = start + (target - start) * fraction
                }
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (bars.isEmpty()) return

        val density = resources.displayMetrics.density
        val rowHeight = (height.toFloat() / bars.size).coerceAtLeast(42f * density)
        val barHeight = 10f * density
        val radius = barHeight / 2f
        val leftPad = 2f * density
        val rightPad = 2f * density
        val chartWidth = (width - leftPad - rightPad).coerceAtLeast(10f)

        bars.forEachIndexed { index, bar ->
            val topY = index * rowHeight
            val textBaseline = topY + (16f * density)
            val barTop = textBaseline + (8f * density)
            val barBottom = barTop + barHeight

            val currentPercent = animatedValues.getOrNull(index) ?: bar.percent.coerceIn(0f, 100f)

            // Label
            canvas.drawText(bar.label, leftPad, textBaseline, labelPaint)

            // Percentage text
            val percentStr = "${currentPercent.toInt()}%"
            valuePaint.color = bar.colorHex
            canvas.drawText(percentStr, width - rightPad, textBaseline, valuePaint)

            // Track background
            val trackRect = RectF(leftPad, barTop, leftPad + chartWidth, barBottom)
            canvas.drawRoundRect(trackRect, radius, radius, trackPaint)
            canvas.drawRoundRect(trackRect, radius, radius, trackBorderPaint)

            // Filled progress bar
            val fillWidth = chartWidth * (currentPercent / 100f)
            if (fillWidth > 0f) {
                fillPaint.color = bar.colorHex
                val fillRect = RectF(leftPad, barTop, leftPad + fillWidth, barBottom)
                canvas.drawRoundRect(fillRect, radius, radius, fillPaint)

                // Glowing tip
                if (fillWidth > barHeight) {
                    val dotX = leftPad + fillWidth - radius
                    val dotY = barTop + radius
                    canvas.drawCircle(dotX, dotY, radius * 0.45f, glowDotPaint)
                }
            }
        }
    }
}
