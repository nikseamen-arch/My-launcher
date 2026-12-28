package dev.vulcanlauncher.ui

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.model.glassParts
import dev.vulcanlauncher.model.glassStyle

/** The chosen glass theme with the owner's adjustments; null with Glass off. */
fun MainActivity.glass(): GlassStyle? = glassStyle(looks.str("glassTheme")) { looks.str(it) }

/** [glass] as one element wears it: its own adjustments (`glassParts`) over the common ones. */
fun MainActivity.glassFor(part: String): GlassStyle? {
    val own = glassParts(looks.str("glassParts"))
    return glassStyle(looks.str("glassTheme")) { key -> own["$part.$key"]?.toString() ?: looks.str(key) }
        ?.copy(page = own["$part.glassAlpha"]?.let { 100 - it })
}

/** The folder window's corner (dp) set in the glass theme, which then stands in for Corner radius; null without one. */
fun MainActivity.folderGlassRadius(): Int? =
    if (glass() == null) null else glassParts(looks.str("glassParts"))["folder.glassRadius"]

private fun argb(percent: Int, rgb: Int) = (percent.coerceIn(0, 100) * 255 / 100 shl 24) or (rgb and 0xFFFFFF)

/** The glass fill's colour. Without real blur it is nearly opaque, so text stays readable over the wallpaper. */
fun GlassStyle.tint(blurred: Boolean, alphaPercent: Int = 100): Int =
    argb((if (blurred) opacity else maxOf(opacity, 88)) * alphaPercent / 100, rgb)

fun GlassStyle.edgeColor(): Int = argb(edge, 0xFFFFFF)

/** The glass itself: the [tint], the top gloss and the hairline edge. */
fun MainActivity.glassPane(style: GlassStyle, radius: Float, tint: Int, alphaPercent: Int = 100): LayerDrawable =
    LayerDrawable(arrayOf(rounded(tint, radius), glassGloss(style, radius, alphaPercent), glassRim(style, radius)))

/** [glassPane] over a picture, where nothing is blurred: dense enough for words. */
fun MainActivity.glassPaneOver(style: GlassStyle, radius: Float): LayerDrawable =
    style.copy(opacity = maxOf(style.opacity, 88)).let { glassPane(it, radius, it.tint(false)) }

/** The menus' glass as a bottom sheet wears it: only its top corners round. Null with Glass off, for the plain sheet. */
fun MainActivity.glassSheet(): SheetFace? {
    val style = glassFor("menu") ?: return null
    val radius = (glassParts(looks.str("glassParts"))["menu.glassRadius"] ?: 28) * dp
    val pane = glassPaneOver(style, radius)
    // Its round bottom runs on past the screen's edge.
    for (i in 0 until pane.numberOfLayers) pane.setLayerInsetBottom(i, -(radius.toInt() + 1))
    return SheetFace(pane, style.dark)
}

private fun MainActivity.glassGloss(style: GlassStyle, radius: Float, alphaPercent: Int) =
    GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(argb(style.gloss * alphaPercent / 100, 0xFFFFFF), 0x00FFFFFF, 0x00FFFFFF),
        )
        .apply { cornerRadius = radius }

/** The glass's hairline edge alone, to draw over a picture that fills the pane. */
fun MainActivity.glassRim(style: GlassStyle, radius: Float) =
    GradientDrawable().apply {
        cornerRadius = radius
        if (style.edgeWidth > 0) setStroke(maxOf(1, (style.edgeWidth * dp).toInt()), style.edgeColor())
    }

/**
 * [v] as a pane of glass: the tint and real blur (Samsung) behind its content, the top gloss and the hairline edge over
 * it, since Samsung's blur draws instead of the background.
 */
fun MainActivity.glassSurface(v: View, style: GlassStyle, radius: Float, alphaPercent: Int = 100) {
    val tint = style.tint(viewBlur, alphaPercent)
    v.background = rounded(tint, radius)
    v.foreground = LayerDrawable(arrayOf(glassGloss(style, radius, alphaPercent), glassRim(style, radius)))
    if (viewBlur) v.semBlur((style.blur * dp).toInt(), tint, radius)
}

/** Text on the glass: the main colour and the quieter one. */
val GlassStyle.ink
    get() = (if (dark) 0xFFF7F7F9 else 0xFF151518).toInt()

val GlassStyle.inkQuiet
    get() = 0xFF000000.toInt() or quiet

/** Labels that stand out from the text: cool blue on the dark glasses, plain dark on Light Frost. */
val GlassStyle.inkAccent
    get() = (if (dark) 0xFFBFCDF5 else 0xFF26262B).toInt()

/** A full page's colour over the blurred wallpaper: darkened or lightened so bright reflections don't fight the text. */
fun GlassStyle.pageTint(blurred: Boolean): Int =
    when {
        page != null ->
            argb(if (blurred) page else maxOf(page, 88), if (!dark) 0xE4E5EA else 0x101114)
        !blurred -> argb(97, if (dark) 0x101114 else 0xDFE0E5)
        !dark -> argb(86, 0xE4E5EA)
        opacity >= 75 -> argb(80, 0x0B0C0E)
        else -> argb(58, 0x121317)
    }

/**
 * The dock. It draws its glass itself, under its icons, and Samsung's blur only blurs: that blur kept the colour it was
 * first given, so a new theme didn't show.
 */
class GlassBox(context: android.content.Context) : android.widget.LinearLayout(context) {
    var pane: LayerDrawable? = null

    override fun dispatchDraw(canvas: android.graphics.Canvas) {
        pane?.let {
            it.setBounds(0, 0, width, height)
            it.draw(canvas)
        }
        super.dispatchDraw(canvas)
    }

    /** [exact]: keep the chosen opacity without blur too, instead of the readable minimum. */
    fun glass(a: MainActivity, style: GlassStyle, radius: Float, exact: Boolean = false) {
        pane = a.glassPane(style, radius, style.tint(exact || a.viewBlur))
        // Nearly clear: Samsung draws its blur in the background's place, so there must be one.
        background = a.rounded(0x01808080, radius)
        if (a.viewBlur) semBlur((style.blur * a.dp).toInt(), 0x01808080, radius)
        elevation = style.shadow * 16 / 100f * a.dp
        outlineProvider =
            object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) {
                    o.setRoundRect(0, 0, v.width, v.height, radius)
                    o.alpha = minOf(0.99f, style.opacity / 100f)
                }
            }
    }
}
