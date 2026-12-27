package dev.vulcanlauncher.settings

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.ui.PANEL_RADIUS
import dev.vulcanlauncher.ui.PANEL_REST
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.housing
import dev.vulcanlauncher.ui.pageTint
import dev.vulcanlauncher.ui.semBlur
import dev.vulcanlauncher.ui.tint
import dev.vulcanlauncher.ui.viewBlur

/** A card's fill on the blurred settings page, as a part of the glass theme's own opacity. */
private const val CARD_ALPHA = 60

/** A settings card: a pane of the glass theme, or the raised face with Glass off. */
fun SettingsActivity.card(v: View) {
    val style = home.glassFor("settings")
    if (style == null) {
        housing(v, PANEL_RADIUS * dp)
        v.elevation = PANEL_REST * dp
        return
    }
    val radius = style.radius * dp
    v.background = home.glassPane(style, radius, style.tint(true, CARD_ALPHA))
    v.outlineProvider =
        object : ViewOutlineProvider() {
            override fun getOutline(view: View, o: android.graphics.Outline) =
                o.setRoundRect(0, 0, view.width, view.height, minOf(radius, view.height / 2f))
        }
}

/**
 * With a glass theme, Settings shows the wallpaper behind it, blurred and tinted as the launcher's full pages are.
 * Call after the bars are coloured.
 */
@Suppress("DEPRECATION")
fun SettingsActivity.glassWindow() {
    val style = home.glassFor("settings")
    if (style == null) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        root.background = null
        root.semBlur(0, 0, 0f)
        return
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    window.setFormat(PixelFormat.TRANSLUCENT)
    window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT
    val picture = home.settingsBackdrop()
    if (picture != null) {
        root.semBlur(0, 0, 0f)
        val drawn = BitmapDrawable(resources, picture).apply { isFilterBitmap = true }
        root.background = LayerDrawable(arrayOf(drawn, ColorDrawable(style.pageTint(true))))
        return
    }
    val tint = style.pageTint(home.viewBlur)
    root.background = ColorDrawable(tint)
    if (home.viewBlur) root.semBlur((style.blur * dp).toInt(), tint, 0f)
}
