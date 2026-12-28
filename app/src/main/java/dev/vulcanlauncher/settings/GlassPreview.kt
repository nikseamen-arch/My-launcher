package dev.vulcanlauncher.settings

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import dev.vulcanlauncher.icons.shapePath
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkQuiet

/** A sample wallpaper in bright spots, so transparency, blur and dimming show. */
private fun Canvas.sampleWallpaper(w: Float, h: Float, paint: Paint) {
    drawColor(0xFF2B3550.toInt())
    listOf(
            floatArrayOf(0.2f, 0.25f, 0.34f) to 0xFFD8484E.toInt(),
            floatArrayOf(0.78f, 0.2f, 0.26f) to 0xFFF2B84B.toInt(),
            floatArrayOf(0.62f, 0.8f, 0.4f) to 0xFF3BA7A0.toInt(),
            floatArrayOf(0.06f, 0.92f, 0.22f) to 0xFFE8E4DC.toInt(),
        )
        .forEach { (at, color) ->
            paint.color = color
            drawCircle(at[0] * w, at[1] * h, at[2] * h, paint)
        }
}

/** One pane of [style] over the sample wallpaper: shadow, blurred backdrop, tint, gloss and edge. */
private fun Canvas.samplePane(style: GlassStyle, path: Path, box: RectF, w: Float, h: Float, dp: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (style.shadow > 0) {
        paint.color = 0x01000000
        paint.setShadowLayer(10 * dp, 0f, 4 * dp, style.shadow * 200 / 100 shl 24)
        drawPath(path, paint)
        paint.clearShadowLayer()
    }
    save()
    clipPath(path)
    paint.maskFilter =
        if (style.blur > 0) BlurMaskFilter(style.blur * dp / 2, BlurMaskFilter.Blur.NORMAL) else null
    sampleWallpaper(w, h, paint)
    paint.maskFilter = null
    drawColor(style.dim * 255 / 100 shl 24)
    drawColor(style.opacity * 255 / 100 shl 24 or style.rgb)
    paint.color = 0xFF000000.toInt()
    paint.shader =
        LinearGradient(
            0f,
            box.top,
            0f,
            box.centerY(),
            style.gloss * 255 / 100 shl 24 or 0xFFFFFF,
            0x00FFFFFF,
            Shader.TileMode.CLAMP,
        )
    drawRect(box, paint)
    paint.shader = null
    if (style.edgeWidth > 0) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2 * style.edgeWidth * dp
        paint.color = style.edge * 255 / 100 shl 24 or 0xFFFFFF
        drawPath(path, paint)
    }
    restore()
}

private fun rounded(box: RectF, radius: Float) = Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) }

/** A live example of [style]: a card, an icon and a dock over a sample wallpaper. */
@SuppressLint("ViewConstructor")
class GlassPreview(context: Context, style: GlassStyle, private val shape: String) : View(context) {
    var style = style
        set(value) {
            field = value
            invalidate()
        }

    private val dp = resources.displayMetrics.density

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (170 * dp).toInt())

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        canvas.clipPath(rounded(RectF(0f, 0f, w, h), 18 * dp))
        canvas.sampleWallpaper(w, h, paint)
        canvas.drawColor(style.dim * 255 / 100 shl 24)

        val radius = style.radius * dp
        val card = RectF(12 * dp, 12 * dp, w - 92 * dp, 82 * dp)
        canvas.samplePane(style, rounded(card, radius), card, w, h, dp)
        paint.color = style.ink
        paint.textSize = 26 * dp
        canvas.drawText("14:56", card.left + 14 * dp, card.top + 34 * dp, paint)
        // A quieter line under the time, without words to translate.
        paint.color = style.inkQuiet
        canvas.drawRoundRect(card.left + 14 * dp, card.top + 46 * dp, card.centerX(), card.top + 54 * dp, 4 * dp, 4 * dp, paint)

        val icon = RectF(w - 72 * dp, 22 * dp, w - 20 * dp, 74 * dp)
        val outline = Rect().also { icon.round(it) }
        canvas.samplePane(style, shapePath(shape, outline), icon, w, h, dp)
        paint.color = style.ink
        canvas.drawCircle(icon.centerX(), icon.centerY(), 11 * dp, paint)

        val dock = RectF(12 * dp, h - 76 * dp, w - 12 * dp, h - 12 * dp)
        canvas.samplePane(style, rounded(dock, radius), dock, w, h, dp)
        val colors = intArrayOf(0xFF34C759.toInt(), 0xFF2F80ED.toInt(), 0xFFEA4335.toInt(), 0xFFF2A93B.toInt())
        val step = dock.width() / colors.size
        colors.forEachIndexed { i, color ->
            paint.color = color
            val x = dock.left + step * (i + 0.5f)
            val y = dock.centerY()
            canvas.drawRoundRect(x - 20 * dp, y - 20 * dp, x + 20 * dp, y + 20 * dp, 11 * dp, 11 * dp, paint)
        }
        canvas.restore()
    }
}

/** A theme's card in the picker: its glass over the sample wallpaper; no [style] is the bare wallpaper. */
class GlassSwatch(private val style: GlassStyle?, private val dp: Float) : Drawable() {
    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.clipPath(rounded(RectF(0f, 0f, w, h), 10 * dp))
        canvas.sampleWallpaper(w, h, paint)
        if (style != null) {
            val pane = RectF(6 * dp, 8 * dp, w - 6 * dp, h - 8 * dp)
            canvas.samplePane(style, rounded(pane, 9 * dp), pane, w, h, dp)
        }
        canvas.restore()
    }

    override fun getIntrinsicWidth() = (60 * dp).toInt()

    override fun getIntrinsicHeight() = (56 * dp).toInt()

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(filter: android.graphics.ColorFilter?) {}

    @Deprecated("Required override") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
