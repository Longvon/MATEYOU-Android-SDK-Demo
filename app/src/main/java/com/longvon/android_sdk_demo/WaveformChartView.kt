package com.longvon.android_sdk_demo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/**
 * 轻量动态数据图表：环形缓冲 + 定时重绘，无第三方依赖。
 *
 * 心率使用青绿色主曲线（40~180 bpm 自适应），血氧使用橙色次曲线（80~100%）。
 * 实时流 / OSA 持续监测期间持续调用 add() 即可形成滚动折线；无数据时显示提示文本。
 */
class WaveformChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val handler = Handler(Looper.getMainLooper())
    private val capacity = 180
    private val hr = FloatArray(capacity) { Float.NaN }
    private val spo2 = FloatArray(capacity) { Float.NaN }
    private var cursor = -1
    private var running = false

    var emptyText: String = "Waiting for stream data..."
    /** ECG 风格脉冲模式：在心率和血氧曲线之上叠加与心率间隔对应的尖峰。 */
    var pulseMode: Boolean = false

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ios_chart_grid)
        strokeWidth = 1f
    }
    private val hrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ios_chart_hr)
        strokeWidth = 3f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val spo2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ios_chart_spo2)
        strokeWidth = 2f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ios_chart_axis)
        textSize = 26f
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ios_chart_hr)
        textSize = 30f
        isFakeBoldText = true
    }
    private val chartFillColor = ContextCompat.getColor(context, R.color.ios_chart_fill)

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            invalidate()
            handler.postDelayed(this, 50L)
        }
    }

    fun addSample(hrValue: Float?, spo2Value: Float?) {
        if (hrValue == null && spo2Value == null) return
        cursor = (cursor + 1) % capacity
        hr[cursor] = hrValue ?: Float.NaN
        spo2[cursor] = spo2Value ?: Float.NaN
    }

    fun hasData(): Boolean = cursor >= 0

    fun clear() {
        hr.fill(Float.NaN)
        spo2.fill(Float.NaN)
        cursor = -1
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        running = false
        handler.removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        canvas.drawColor(ContextCompat.getColor(context, R.color.ios_bg_elevated))
        // 医疗监护风格网格：横向 4 格、纵向 8 格
        for (i in 1..4) {
            val y = h * i / 5f
            canvas.drawLine(0f, y, w, y, gridPaint)
        }
        for (i in 1..8) {
            val x = w * i / 9f
            canvas.drawLine(x, 0f, x, h, gridPaint)
        }

        if (!hasData()) {
            val x = (w - textPaint.measureText(emptyText)) / 2f
            canvas.drawText(emptyText, x, h / 2f, textPaint)
            return
        }

        drawSeries(canvas, hr, 40f, 180f, hrPaint, w, h, fillIt = true)
        drawSeries(canvas, spo2, 80f, 100f, spo2Paint, w, h, fillIt = false)

        val lastIndex = (cursor + capacity) % capacity
        val lastHr = hr[lastIndex]
        val lastSpo2 = spo2[lastIndex]
        val value = buildString {
            if (!lastHr.isNaN()) append("HR ${lastHr.roundToInt()} bpm")
            if (!lastSpo2.isNaN()) {
                if (isNotEmpty()) append("   ")
                append("SpO₂ ${lastSpo2.roundToInt()}%")
            }
        }
        canvas.drawText(value, 12f, 34f, valuePaint)
    }

    private fun drawSeries(
        canvas: Canvas, data: FloatArray, min: Float, max: Float,
        paint: Paint, w: Float, h: Float, fillIt: Boolean
    ) {
        val path = Path()
        var started = false
        var lastX = 0f
        var lastY = h
        for (i in 0 until capacity) {
            val value = data[(cursor + 1 + i) % capacity]
            if (value.isNaN()) continue
            val x = i * w / (capacity - 1).toFloat()
            val normalized = ((value - min) / (max - min)).coerceIn(0f, 1f)
            val y = h - 12f - normalized * (h - 28f)
            if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
            lastX = x
            lastY = y
        }
        if (!started) return
        if (fillIt) {
            val fillPath = Path(path)
            fillPath.lineTo(lastX, h)
            fillPath.lineTo(0f, h)
            fillPath.close()
            val fillTop = chartFillColor
            val fillBottom = chartFillColor and 0x00FFFFFF
            fillPaint.shader = LinearGradient(0f, 0f, 0f, h,
                fillTop, fillBottom, Shader.TileMode.CLAMP)
            canvas.drawPath(fillPath, fillPaint)
        }
        canvas.drawPath(path, paint)
        canvas.drawCircle(lastX, lastY, 4f, paint)
    }
}
