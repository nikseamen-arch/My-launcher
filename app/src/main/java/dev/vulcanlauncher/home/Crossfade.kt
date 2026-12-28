package dev.vulcanlauncher.home

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import android.view.View
import dev.vulcanlauncher.model.Motion
import kotlin.math.sqrt

/** The most pixels a [snapshot] has: on an unfolded screen a whole page of widget would take 17 MB for a quick fade. */
private const val MOST_PIXELS = 1_500_000f

/** A picture of [v] as it looks now, a large one scaled down; null when it can't be drawn (no size yet, or a widget's hardware bitmap). */
fun snapshot(v: View): Bitmap? {
    if (v.width <= 0 || v.height <= 0) return null
    return runCatching {
            val by = minOf(1f, sqrt(MOST_PIXELS / v.width / v.height))
            val (w, h) = maxOf(1, (v.width * by).toInt()) to maxOf(1, (v.height * by).toInt())
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                if (by < 1f) canvas.scale(w / v.width.toFloat(), h / v.height.toFloat())
                v.draw(canvas)
            }
        }
        .getOrNull()
}

/** The fade each view is in: a view has one at a time, as they share its layer. An entry goes when its fade ends. */
private val fading = HashMap<View, Animator>()

/**
 * Fades [old], a [snapshot] taken before [v]'s content changed, out over the new content, so it melts into place instead
 * of jumping. It stretches with [v], whatever size that now is. The new content comes in as the old one goes, so glass
 * keeps its shade: two see-through pictures laid over each other are darker than one.
 */
fun crossfadeFrom(v: View, old: Bitmap) {
    fading[v]?.cancel()
    val d = Mix(old)
    d.setBounds(0, 0, v.width, v.height)
    // [Mix] dims what is drawn under it, which must be this view alone and not home behind it.
    v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
    v.overlay.add(d)
    val fade =
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = Motion.ms(250)
            addUpdateListener {
                d.setBounds(0, 0, v.width, v.height)
                d.shown = it.animatedValue as Float
                v.invalidate()
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        fading.remove(v)
                        v.overlay.remove(d)
                        v.setLayerType(View.LAYER_TYPE_NONE, null)
                    }
                },
            )
        }
    fading[v] = fade
    fade.start()
}

/** Drawn over new content in its own layer: leaves [shown] (0..1) of it and adds the rest of [old]. */
private class Mix(private val old: Bitmap) : Drawable() {
    var shown = 0f

    private val keep = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }

    override fun draw(canvas: Canvas) {
        val part = (shown * 255).toInt()
        keep.alpha = part
        add.alpha = 255 - part
        canvas.drawRect(bounds, keep)
        canvas.drawBitmap(old, null, bounds, add)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
