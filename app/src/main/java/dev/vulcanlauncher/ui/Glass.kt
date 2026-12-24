package dev.vulcanlauncher.ui

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.model.glassStyle

/** The chosen glass theme with the owner's adjustments; null with Glass off. */
fun MainActivity.glass(): GlassStyle? = glassStyle(looks.str("glassTheme")) { looks.str(it) }

private fun argb(percent: Int, rgb: Int) = (percent.coerceIn(0, 100) * 255 / 100 shl 24) or (rgb and 0xFFFFFF)

/** The glass fill's colour. Without real blur it is nearly opaque, so text stays readable over the wallpaper. */
fun GlassStyle.tint(blurred: Boolean, alphaPercent: Int = 100): Int =
    argb((if (blurred) opacity else maxOf(opacity, 88)) * alphaPercent / 100, rgb)

fun GlassStyle.edgeColor(): Int = argb(edge, 0xFFFFFF)

/**
 * [v] as a pane of glass: the tint and real blur (Samsung) behind its content, the top gloss and the hairline edge over
 * it, since Samsung's blur draws instead of the background.
 */
fun MainActivity.glassSurface(v: View, style: GlassStyle, radius: Float, alphaPercent: Int = 100) {
    val tint = style.tint(viewBlur, alphaPercent)
    v.background = rounded(tint, radius)
    val gloss =
        GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(argb(style.gloss * alphaPercent / 100, 0xFFFFFF), 0x00FFFFFF, 0x00FFFFFF),
            )
            .apply { cornerRadius = radius }
    val edge =
        GradientDrawable().apply {
            cornerRadius = radius
            if (style.edgeWidth > 0) setStroke(maxOf(1, (style.edgeWidth * dp).toInt()), style.edgeColor())
        }
    v.foreground = LayerDrawable(arrayOf(gloss, edge))
    if (viewBlur) v.semBlur((style.blur * dp).toInt(), tint, radius)
}
