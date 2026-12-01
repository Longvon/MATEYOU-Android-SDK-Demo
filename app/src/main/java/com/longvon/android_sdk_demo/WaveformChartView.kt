package com.longvon.android_sdk_demo

import android.content.Context
import android.graphics.Canvas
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
 * 依据固件协议 §2.32，实时帧 AA 85 00 含 4 个字段：心率、血氧、运动量、PI 灌注指数。
 * 四项均绘制滚动折线，分别使用绿 / 橙 / 紫 / 青四色，并按各自量纲归一化到同一绘图区，
 * 左上角图例同步显示当前值，便于 OSA 持续监测时一眼区分。
 */
class WaveformChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val handler = Handler(Looper.getMainLooper())
    private val capacity = 180
    private val hr = FloatArray(capacity) { Float.NaN }
    private val spo2 = FloatArray(capacity) { Float.NaN }
    private val motionData = FloatArray(capacity) { Float.NaN }
    private val piData = FloatArray(capacity) { Float.NaN }
    /** 绿光原始 ADC 样本（协议 §2.42，u32 小端），量纲与 HR/血氧不同，单独一条曲线。 */
    private val greenData = FloatArray(capacity) { Float.NaN }
    private var cursor = -1
    private var running = false
    /** 当前图表模式：false=实时四项四色曲线；true=绿光原始样本单曲线。写入数据时自动切换。 */
    var greenMode: Boolean = false
        private set

    var emptyText: String = "Waiting for stream data..."
    /** 运动量标签，由 Activity 按当前语言设置。 */
    var motionLabel: String = "运动量"
    /** 绿光样本图例标签，由 Activity 按当前语言设置。 */
    var greenLabel: String = "绿光 ADC"
    /** ECG 风格脉冲模式：保留接口兼容，四色曲线本身已足以区分各字段。 */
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
    private val spo2Paint = linePaint(R.color.ios_chart_spo2, 2.5f)
    private val motionPaint = linePaint(R.color.ios_chart_motion, 2.5f)
    private val piPaint = linePaint(R.color.ios_chart_pi, 2.5f)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.ios_chart_axis)
        textSize = 26f
    }
    private val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 23f
        isFakeBoldText = true
    }
    private val legendDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val chartFillColor = ContextCompat.getColor(context, R.color.ios_chart_fill)

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            invalidate()
            handler.postDelayed(this, 50L)
        }
    }

    private fun linePaint(colorRes: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, colorRes)
        strokeWidth = width
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    fun addSample(hrValue: Float?, spo2Value: Float?) =
        addSample(hrValue, spo2Value, null, null)

    /** 协议 §2.32 实时帧的四个字段，全部进入折线缓冲；无值的字段写 NaN 断线。 */
    fun addSample(hrValue: Float?, spo2Value: Float?, motionValue: Float?, piValue: Float?) {
        if (hrValue == null && spo2Value == null && motionValue == null && piValue == null) return
        greenMode = false
        cursor = (cursor + 1) % capacity
        hr[cursor] = hrValue ?: Float.NaN
        spo2[cursor] = spo2Value ?: Float.NaN
        motionData[cursor] = motionValue ?: Float.NaN
        piData[cursor] = piValue ?: Float.NaN
        greenData[cursor] = Float.NaN
    }

    /** 绿光原始样本（0xDD）：一条曲线自适应量纲，不与 HR/血氧共用纵轴。 */
    fun addGreenSample(value: Float) {
        greenMode = true
        cursor = (cursor + 1) % capacity
        hr[cursor] = Float.NaN
        spo2[cursor] = Float.NaN
        motionData[cursor] = Float.NaN
        piData[cursor] = Float.NaN
        greenData[cursor] = value
    }

    fun hasData(): Boolean = cursor >= 0

    fun clear() {
        hr.fill(Float.NaN)
        spo2.fill(Float.NaN)
        motionData.fill(Float.NaN)
        piData.fill(Float.NaN)
        greenData.fill(Float.NaN)
        greenMode = false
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

        // 图例占据顶部，曲线从图例下方开始，避免文字与折线互相遮挡。
        val plotTop = if (h < 400f) 70f else 62f
        if (greenMode) {
            // 绿光原始样本量纲未知（协议仅说明 u32 小端），按当前窗口最大值自适应，单曲线 + 填充。
            val greenMax = maxOf(1f, maxValue(greenData) * 1.15f)
            drawSeries(canvas, greenData, 0f, greenMax, hrPaint, w, h, plotTop, fillIt = true)
            drawGreenLegend(canvas)
            return
        }
        val motionMax = maxOf(255f, maxValue(motionData) * 1.15f)
        val piMax = maxOf(10f, maxValue(piData) * 1.2f)
        drawSeries(canvas, hr, 40f, 180f, hrPaint, w, h, plotTop, fillIt = true)
        drawSeries(canvas, spo2, 80f, 100f, spo2Paint, w, h, plotTop, fillIt = false)
        drawSeries(canvas, motionData, 0f, motionMax, motionPaint, w, h, plotTop, fillIt = false)
        drawSeries(canvas, piData, 0f, piMax, piPaint, w, h, plotTop, fillIt = false)
        drawLegend(canvas, w)
    }

    private fun drawGreenLegend(canvas: Canvas) {
        legendDotPaint.color = hrPaint.color
        canvas.drawCircle(18f, 20f, 5f, legendDotPaint)
        legendTextPaint.color = hrPaint.color
        legendTextPaint.textSize = 26f
        val last = lastValue(greenData)?.toLong()?.toString() ?: "--"
        canvas.drawText("$greenLabel $last", 30f, 28f, legendTextPaint)
        legendTextPaint.textSize = 23f
    }

    private fun drawLegend(canvas: Canvas, w: Float) {
        val col2 = w / 2f + 4f
        drawLegendItem(canvas, 12f, 28f, hrPaint.color,
            "HR ${lastValue(hr)?.roundToInt() ?: "--"} bpm")
        drawLegendItem(canvas, col2, 28f, spo2Paint.color,
            "SpO₂ ${lastValue(spo2)?.roundToInt() ?: "--"}%")
        drawLegendItem(canvas, 12f, 58f, motionPaint.color,
            "$motionLabel ${lastValue(motionData)?.roundToInt() ?: "--"}")
        drawLegendItem(canvas, col2, 58f, piPaint.color,
            "PI ${lastValue(piData)?.let { "%.2f".format(it) } ?: "--"}")
    }

    private fun drawLegendItem(canvas: Canvas, x: Float, y: Float, color: Int, text: String) {
        legendDotPaint.color = color
        canvas.drawCircle(x + 5f, y - 8f, 5f, legendDotPaint)
        legendTextPaint.color = color
        canvas.drawText(text, x + 16f, y, legendTextPaint)
    }

    private fun maxValue(data: FloatArray): Float {
        var max = 0f
        for (v in data) if (!v.isNaN() && v > max) max = v
        return max
    }

    private fun lastValue(data: FloatArray): Float? {
        if (cursor < 0) return null
        for (i in 0 until capacity) {
            val index = (cursor - i + capacity) % capacity
            val value = data[index]
            if (!value.isNaN()) return value
        }
        return null
    }

    private fun drawSeries(
        canvas: Canvas, data: FloatArray, min: Float, max: Float,
        paint: Paint, w: Float, h: Float, plotTop: Float, fillIt: Boolean
    ) {
        val span = max - min
        if (span <= 0f) return
        val usableHeight = (h - plotTop - 12f).coerceAtLeast(10f)
        val path = Path()
        var started = false
        var lastX = 0f
        var lastY = h
        for (i in 0 until capacity) {
            val value = data[(cursor + 1 + i) % capacity]
            if (value.isNaN()) continue
            val x = i * w / (capacity - 1).toFloat()
            val normalized = ((value - min) / span).coerceIn(0f, 1f)
            val y = h - 12f - normalized * usableHeight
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
            fillPaint.shader = LinearGradient(0f, plotTop, 0f, h,
                chartFillColor, chartFillColor and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawPath(fillPath, fillPaint)
        }
        canvas.drawPath(path, paint)
        canvas.drawCircle(lastX, lastY, 4f, paint)
    }
}
