package dev.vulcanlauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import dev.vulcanlauncher.model.GlassStyle
import kotlin.math.abs

/** Size of a legacy icon on its glass backing, as a part of the backing. */
private const val LEGACY_ON_GLASS = 0.7f

/** An adaptive logo is drawn a little larger on glass than on its own plate. */
private const val LOGO_ON_GLASS = 1.08f

private fun channels(c: Int) = intArrayOf(c shr 16 and 0xFF, c shr 8 and 0xFF, c and 0xFF)

private fun luma(c: Int) = channels(c).let { (r, g, b) -> (r * 299 + g * 587 + b * 114) / 1000 }

private fun chroma(c: Int) = channels(c).let { it.max() - it.min() }

/**
 * Whether a logo (ARGB pixels) stays readable on glass of [glass] once its own background is gone: nearly all of its
 * solid pixels are colourful or clearly lighter or darker than the glass. A logo with no solid pixel doesn't.
 */
fun readsOnGlass(logo: IntArray, glass: Int): Boolean {
    val base = luma(glass)
    var solid = 0
    var clear = 0
    for (c in logo) {
        if (c ushr 24 <= 200) continue
        solid++
        if (chroma(c) >= 64 || abs(luma(c) - base) >= 80) clear++
    }
    return solid > 0 && clear * 5 >= solid * 4
}

/** Part of an icon's square that solid pixels must cover to count as a plate of its own. */
private const val PLATE_COVER = 0.6f

/** Whether these pixels already are a plate with a logo on it: glass behind it would be a frame inside a frame. */
fun isPlate(px: IntArray): Boolean = px.isNotEmpty() && px.count { it ushr 24 > 200 } >= px.size * PLATE_COVER

/** Whether [icon] brings its own plate: a legacy picture, or an adaptive foreground, that fills its square. */
fun hasOwnPlate(icon: Drawable): Boolean {
    val adaptive = icon as? AdaptiveIconDrawable
    val logo = if (adaptive != null) adaptive.foreground else icon
    // The adaptive layer's visible window is the 32px sample; a legacy icon is its whole picture.
    val bounds = if (adaptive != null) Rect(-8, -8, 40, 40) else Rect(0, 0, 32, 32)
    val old = logo?.let { Rect(it.bounds) }
    return isPlate(sample(logo, bounds)).also { old?.let { logo.bounds = it } }
}

/**
 * The colour of an icon's glass: the theme's own, unless the icon's background [plate] is coloured, or its [logo] would
 * fade into the theme's glass; then the glass takes the background's colour.
 */
fun backingColor(plate: Int?, logo: IntArray, glass: Int): Int =
    if (plate == null || (chroma(plate) < 40 && readsOnGlass(logo, glass))) glass else plate

private fun sample(d: Drawable?, bounds: Rect): IntArray {
    val n = 32
    val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    if (d != null) {
        d.bounds = bounds
        d.draw(Canvas(bmp))
    }
    val px = IntArray(n * n).also { bmp.getPixels(it, 0, n, 0, 0, n, n) }
    bmp.recycle()
    return px
}

/** The mean colour of the solid pixels, or null when there are none. */
private fun meanColor(px: IntArray): Int? {
    var n = 0
    val sum = IntArray(3)
    for (c in px) {
        if (c ushr 24 <= 200) continue
        n++
        channels(c).forEachIndexed { i, v -> sum[i] += v }
    }
    return if (n == 0) null else Color.rgb(sum[0] / n, sum[1] / n, sum[2] / n)
}

/**
 * [icon] as a logo on one pane of glass in the icon shape: the pane replaces the icon's own background, so there is no
 * frame inside a frame. [shape] is the icon shape setting.
 */
class GlassIcon(
    private val icon: Drawable,
    private val shape: String,
    private val style: GlassStyle,
    private val density: Float,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val path = shapePath(shape, b)
        val adaptive = icon as? AdaptiveIconDrawable
        // Adaptive layers extend 25% past the visible window on each side.
        val layer = Rect(b).apply { inset(-b.width() / 4, -b.height() / 4) }
        var color = style.rgb
        if (adaptive != null) {
            val window = Rect(-8, -8, 40, 40) // the 32px sample is the visible window
            val plate = meanColor(sample(adaptive.background, window))
            color = backingColor(plate, sample(adaptive.foreground, window), style.rgb)
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        // Without blur behind an icon, very clear glass would lose the logo in the wallpaper.
        paint.color = color and 0xFFFFFF or (style.opacity.coerceAtLeast(45) * 255 / 100 shl 24)
        canvas.drawPath(path, paint)

        canvas.save()
        canvas.clipPath(path)
        if (adaptive != null) {
            canvas.scale(LOGO_ON_GLASS, LOGO_ON_GLASS, b.exactCenterX(), b.exactCenterY())
            adaptive.foreground?.let {
                it.bounds = layer
                it.draw(canvas)
            }
        } else {
            val inset = (b.width() * (1 - LEGACY_ON_GLASS) / 2).toInt()
            icon.setBounds(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
            icon.draw(canvas)
        }
        canvas.restore()

        paint.color = Color.BLACK
        paint.shader =
            LinearGradient(
                0f,
                b.top.toFloat(),
                0f,
                b.exactCenterY(),
                style.gloss * 255 / 100 shl 24 or 0xFFFFFF,
                0x00FFFFFF,
                Shader.TileMode.CLAMP,
            )
        canvas.drawPath(path, paint)
        paint.shader = null

        if (style.edgeWidth > 0) {
            paint.style = Paint.Style.STROKE
            // Twice the width, clipped to the shape: the inner half stays.
            paint.strokeWidth = 2 * style.edgeWidth * density
            paint.color = style.edge * 255 / 100 shl 24 or 0xFFFFFF
            canvas.save()
            canvas.clipPath(path)
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }

    override fun getIntrinsicWidth() = icon.intrinsicWidth

    override fun getIntrinsicHeight() = icon.intrinsicHeight

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(filter: ColorFilter?) {}

    @Deprecated("Required override") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
