package com.longvon.android_sdk_demo

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.LruCache
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.LinearLayout
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import kotlin.math.max
import kotlin.math.min

/**
 * iOS HIG 材质层。
 *
 * AmbientBackgroundDrawable 负责绘制页面底层的柔和弥散色（-systemMaterial 背景）；
 * GlassMaterialDrawable 会按卡片屏幕位置采样该底层，执行真实的高斯近似模糊（三次盒式模糊），
 * 再叠加半透明 material 填充。不是单纯给容器设置 alpha。
 */
object AmbientBackground {
    fun render(canvas: Canvas, width: Int, height: Int, context: Context) {
        if (width <= 0 || height <= 0) return
        canvas.drawColor(ContextCompat.getColor(context, R.color.ios_ambient_base))
        val span = max(width, height).toFloat()
        blob(
            canvas, context, width * 0.16f, height * 0.10f, span * 0.72f,
            R.color.ios_ambient_blue
        )
        blob(
            canvas, context, width * 0.88f, height * 0.38f, span * 0.62f,
            R.color.ios_ambient_teal
        )
        blob(
            canvas, context, width * 0.38f, height * 0.98f, span * 0.68f,
            R.color.ios_ambient_purple
        )
    }

    private fun blob(canvas: Canvas, context: Context, x: Float, y: Float, r: Float, colorRes: Int) {
        if (r <= 0f) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                x, y, r,
                ContextCompat.getColor(context, colorRes), Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(x - r, y - r, x + r, y + r, paint)
    }
}

class AmbientBackgroundDrawable(context: Context) : Drawable() {
    private val appContext = context.applicationContext

    override fun draw(canvas: Canvas) {
        AmbientBackground.render(canvas, bounds.width(), bounds.height(), appContext)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) = Unit
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}

/** 三次盒式模糊：在 1/4 分辨率上执行，视觉上等价于柔和高斯雾化。 */
private object GaussianBlur {
    fun blur(source: Bitmap, radiusPx: Float): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 1 || h <= 1 || radiusPx <= 0.5f) return source

        val scale = 0.25f
        val sw = max(1, (w * scale).toInt())
        val sh = max(1, (h * scale).toInt())
        val small = Bitmap.createScaledBitmap(source, sw, sh, true)
        val radius = max(2, min(18, (radiusPx * scale).toInt()))

        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        repeat(3) {
            boxBlurHorizontal(pixels, sw, sh, radius)
            boxBlurVertical(pixels, sw, sh, radius)
        }
        small.setPixels(pixels, 0, sw, 0, 0, sw, sh)
        val result = Bitmap.createScaledBitmap(small, w, h, true)
        small.recycle()
        return result
    }

    private fun boxBlurHorizontal(pixels: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(pixels.size)
        val div = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sumA = 0; var sumR = 0; var sumG = 0; var sumB = 0
            for (x in -r..r) {
                val c = pixels[row + clampIndex(x, w)]
                sumA += c ushr 24; sumR += (c shr 16) and 0xFF
                sumG += (c shr 8) and 0xFF; sumB += c and 0xFF
            }
            for (x in 0 until w) {
                tmp[row + x] = argb(sumA / div, sumR / div, sumG / div, sumB / div)
                val out = pixels[row + clampIndex(x - r, w)]
                val inc = pixels[row + clampIndex(x + r + 1, w)]
                sumA += (inc ushr 24) - (out ushr 24)
                sumR += ((inc shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                sumG += ((inc shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                sumB += (inc and 0xFF) - (out and 0xFF)
            }
        }
        System.arraycopy(tmp, 0, pixels, 0, pixels.size)
    }

    private fun boxBlurVertical(pixels: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(pixels.size)
        val div = 2 * r + 1
        for (x in 0 until w) {
            var sumA = 0; var sumR = 0; var sumG = 0; var sumB = 0
            for (y in -r..r) {
                val c = pixels[clampIndex(y, h) * w + x]
                sumA += c ushr 24; sumR += (c shr 16) and 0xFF
                sumG += (c shr 8) and 0xFF; sumB += c and 0xFF
            }
            for (y in 0 until h) {
                tmp[y * w + x] = argb(sumA / div, sumR / div, sumG / div, sumB / div)
                val out = pixels[clampIndex(y - r, h) * w + x]
                val inc = pixels[clampIndex(y + r + 1, h) * w + x]
                sumA += (inc ushr 24) - (out ushr 24)
                sumR += ((inc shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                sumG += ((inc shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                sumB += (inc and 0xFF) - (out and 0xFF)
            }
        }
        System.arraycopy(tmp, 0, pixels, 0, pixels.size)
    }

    private fun clampIndex(i: Int, size: Int): Int = when {
        i < 0 -> 0
        i >= size -> size - 1
        else -> i
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b
}

enum class GlassVariant(
    internal val cornerDp: Float,
    internal val blurDp: Float,
    internal val fillRes: Int
) {
    HEADER(0f, 18f, R.color.ios_glass_header),
    CARD(22f, 20f, R.color.ios_glass_fill),
    DOCK(24f, 24f, R.color.ios_glass_fill_strong)
}

/**
 * iOS 磨砂玻璃卡片：采样 AmbientBackground 后做高斯近似模糊，再叠半透明填充。
 * 使用连续圆角路径（贝塞尔近似 squircle），无实线描边、无高光、无渐变浮雕。
 */
class GlassMaterialDrawable(
    private val host: View,
    private val variant: GlassVariant
) : Drawable() {

    private val context: Context = host.context.applicationContext
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val cornerPath = Path()
    private val rectF = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return

        val radius = if (variant == GlassVariant.HEADER) 0f else {
            min(cornerPx(), min(b.width(), b.height()) / 2f)
        }
        buildContinuousPath(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), radius)

        canvas.save()
        canvas.clipPath(cornerPath)
        backdrop(b.left, b.top, b.width(), b.height())?.let { bitmap ->
            canvas.drawBitmap(bitmap, b.left.toFloat(), b.top.toFloat(), bitmapPaint)
        }
        fillPaint.color = ContextCompat.getColor(context, variant.fillRes)
        canvas.drawPath(cornerPath, fillPaint)
        canvas.restore()
    }

    override fun getOutline(outline: Outline) {
        val b = bounds
        if (b.width() > 0 && b.height() > 0 && variant != GlassVariant.HEADER) {
            outline.setRoundRect(b, cornerPx())
        } else {
            super.getOutline(outline)
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        bitmapPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        bitmapPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT

    private fun cornerPx(): Float = variant.cornerDp * context.resources.displayMetrics.density

    /** iOS 连续圆角：用三次贝塞尔近似 squircle，控制点比 0.5523 更柔和。 */
    private fun buildContinuousPath(l: Float, t: Float, r: Float, b: Float, radius: Float) {
        cornerPath.reset()
        if (radius <= 0.5f) {
            cornerPath.addRect(l, t, r, b, Path.Direction.CW)
            return
        }
        val k = radius * 0.45f
        cornerPath.moveTo(l + radius, t)
        cornerPath.lineTo(r - radius, t)
        cornerPath.cubicTo(r - radius + k, t, r, t + radius - k, r, t + radius)
        cornerPath.lineTo(r, b - radius)
        cornerPath.cubicTo(r, b - radius + k, r - radius + k, b, r - radius, b)
        cornerPath.lineTo(l + radius, b)
        cornerPath.cubicTo(l + radius - k, b, l, b - radius + k, l, b - radius)
        cornerPath.lineTo(l, t + radius)
        cornerPath.cubicTo(l, t + radius - k, l + radius - k, t, l + radius, t)
        cornerPath.close()
    }

    private fun backdrop(left: Int, top: Int, width: Int, height: Int): Bitmap? {
        val root = host.rootView ?: return null
        if (width <= 0 || height <= 0 || root.width <= 0 || root.height <= 0) return null

        val hostLoc = IntArray(2)
        val rootLoc = IntArray(2)
        host.getLocationOnScreen(hostLoc)
        root.getLocationOnScreen(rootLoc)
        val offsetX = hostLoc[0] - rootLoc[0]
        val offsetY = hostLoc[1] - rootLoc[1]
        // 量化到 32px，滚动时避免为每个像素位置重建位图。
        val qx = (offsetX / 32) * 32
        val qy = (offsetY / 32) * 32
        // 深浅主题切换时底层色不同，缓存键必须区分，否则进程内切主题会残留旧配色模糊图。
        val night = context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val key = listOf(width, height, qx, qy, root.width, root.height, variant.name, if (night) "n" else "l").joinToString("-")

        cache.get(key)?.let { return it }

        val tile = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        canvas.translate(-qx.toFloat(), -qy.toFloat())
        AmbientBackground.render(canvas, root.width, root.height, context)
        val blurred = GaussianBlur.blur(tile, variant.blurDp * context.resources.displayMetrics.density)
        if (blurred !== tile) tile.recycle()
        cache.put(key, blurred)
        return blurred
    }

    companion object {
        // sizeOf 以 KB 计，16 * 1024 KB = 16MB，足够容纳首页/二级页所有卡片位图。
        private val cache = object : LruCache<String, Bitmap>(16 * 1024) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }
}

/** 带磨砂背景的 LinearLayout 基类。 */
abstract class GlassLinearLayout(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int,
    variant: GlassVariant
) : LinearLayout(context, attrs, defStyleAttr) {
    init {
        background = GlassMaterialDrawable(this, variant)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = variant != GlassVariant.HEADER
        elevation = when (variant) {
            GlassVariant.HEADER -> 0f
            GlassVariant.CARD -> 2f * resources.displayMetrics.density
            GlassVariant.DOCK -> 3f * resources.displayMetrics.density
        }
        // XML 未显式指定 padding 时提供 iOS 列表卡片的标准内边距；XML 指定值会覆盖这里。
        if (variant != GlassVariant.HEADER && paddingLeft == 0 && paddingTop == 0 &&
            paddingRight == 0 && paddingBottom == 0
        ) {
            val p = (14f * resources.displayMetrics.density).toInt()
            setPadding(p, (12f * resources.displayMetrics.density).toInt(), p, (12f * resources.displayMetrics.density).toInt())
        }
    }
}

class GlassHeaderLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : GlassLinearLayout(context, attrs, defStyleAttr, GlassVariant.HEADER)

class GlassCardLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : GlassLinearLayout(context, attrs, defStyleAttr, GlassVariant.CARD)

class GlassDockLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : GlassLinearLayout(context, attrs, defStyleAttr, GlassVariant.DOCK)

/** iOS 风格胶囊按钮：系统语义色、柔和按压态、无厚重描边和浮起阴影。 */
object IosButtonStyle {
    fun apply(
        button: Button,
        @ColorInt color: Int,
        @ColorInt textColor: Int,
        radiusDp: Float = 14f
    ) {
        val pressed = blendWithBlack(color, 0.10f)
        val radius = radiusDp * button.resources.displayMetrics.density
        val radii = FloatArray(8) { radius }
        val drawable = android.graphics.drawable.GradientDrawable().apply {
            cornerRadii = radii
            setColor(
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_pressed), IntArray(0)),
                    intArrayOf(pressed, color)
                )
            )
        }
        button.background = drawable
        button.backgroundTintList = null
        button.setTextColor(textColor)
        button.isAllCaps = false
        button.stateListAnimator = null
    }

    private fun blendWithBlack(@ColorInt color: Int, amount: Float): Int {
        val a = color ushr 24
        val r = ((color shr 16) and 0xFF) * (1f - amount)
        val g = ((color shr 8) and 0xFF) * (1f - amount)
        val b = (color and 0xFF) * (1f - amount)
        return (a shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    }
}

/** 弹窗统一套用 iOS 材质背景，避免系统默认白色硬边框。 */
object DialogStyling {
    fun apply(dialog: android.app.Dialog) {
        dialog.window?.apply {
            setBackgroundDrawableResource(R.drawable.bg_dialog)
            val lp = attributes
            lp.dimAmount = 0.26f
            attributes = lp
        }
    }
}
