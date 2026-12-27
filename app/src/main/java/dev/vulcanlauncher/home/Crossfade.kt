package dev.vulcanlauncher.home

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.view.View
import dev.vulcanlauncher.model.Motion

/** A picture of [v] as it looks now; null when it can't be drawn (no size yet, or a widget's hardware bitmap). */
fun snapshot(v: View): Bitmap? {
    if (v.width <= 0 || v.height <= 0) return null
    return runCatching {
            Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
        }
        .getOrNull()
}

/**
 * Fades [old], a [snapshot] taken before [v]'s content changed, out over the new content, so it melts into place instead
 * of jumping. It stretches with [v], whatever size that now is. Glass changes at once: two see-through layers over each
 * other are darker than one, so each fade was a flash of another shade.
 */
fun crossfadeFrom(v: View, old: Bitmap) {
    if (seeThrough(alphaSamples(old))) return
    val d = BitmapDrawable(v.resources, old)
    d.setBounds(0, 0, v.width, v.height)
    v.overlay.add(d)
    ValueAnimator.ofInt(255, 0).apply {
        duration = Motion.ms(250)
        addUpdateListener {
            d.setBounds(0, 0, v.width, v.height)
            d.alpha = it.animatedValue as Int
            v.invalidate()
            if (it.animatedFraction >= 1f) v.overlay.remove(d)
        }
        start()
    }
}

private const val SAMPLES = 8

/** The opacity of [b] at points spread evenly over it, 0..255. */
private fun alphaSamples(b: Bitmap): IntArray =
    IntArray(SAMPLES * SAMPLES) { i ->
        val x = (2 * (i % SAMPLES) + 1) * b.width / (2 * SAMPLES)
        val y = (2 * (i / SAMPLES) + 1) * b.height / (2 * SAMPLES)
        b.getPixel(x, y) ushr 24
    }

/** Whether a good part of what is drawn is glass, neither solid nor empty. */
fun seeThrough(alphas: IntArray): Boolean = alphas.count { it in 16..239 } * 5 >= alphas.size
