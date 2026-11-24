package com.longvon.android_sdk_demo

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import kotlin.math.max

/**
 * 页眉科技动态光影。
 *
 * 基底颜色与原 bg_header_gradient 保持一致（#0C2C44 → #10536B → #0F8F86），
 * 只叠加半透明白色扫光与柔光，循环流动；不在 XML 里新增静态渐变资源。
 * 动画由持有方在二级页显示时 start，返回首页/销毁时 stop。
 */
class TechGlowDrawable : Drawable() {

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val baseColors = intArrayOf(
        0xFF0C2C44.toInt(),
        0xFF10536B.toInt(),
        0xFF0F8F86.toInt()
    )

    private var phase = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 5600L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidateSelf()
        }
    }

    override fun draw(canvas: Canvas) {
        val bounds: Rect = bounds
        val width = bounds.width().toFloat()
        val height = bounds.height().toFloat()
        if (width <= 0f || height <= 0f) return

        // 1) 原有配色基底：深蓝 → 青绿，风格不变。
        basePaint.shader = LinearGradient(
            bounds.left.toFloat(), 0f, bounds.right.toFloat(), 0f,
            baseColors, null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(bounds, basePaint)

        // 2) 斜向扫光：低透明度，周期性从左到右循环。
        val sweepWidth = width * 0.42f
        val sweepStart = bounds.left.toFloat() - sweepWidth + phase * (width + 2f * sweepWidth)
        sweepPaint.shader = LinearGradient(
            sweepStart, 0f, sweepStart + sweepWidth, 0f,
            intArrayOf(0x00000000, 0x1AFFFFFF.toInt(), 0x00000000),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(bounds, sweepPaint)

        // 3) 柔和光斑：跟随扫光移动，增加科技感但不改变整体色调。
        val glowX = bounds.left.toFloat() + phase * width
        glowPaint.shader = RadialGradient(
            glowX, bounds.centerY().toFloat(), max(height * 1.1f, 1f),
            intArrayOf(0x16FFFFFF.toInt(), 0x00000000),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(bounds, glowPaint)
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        sweepPaint.alpha = alpha
        glowPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        sweepPaint.colorFilter = colorFilter
        glowPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    fun start() {
        if (!animator.isRunning) animator.start()
    }

    fun stop() {
        animator.cancel()
    }
}
