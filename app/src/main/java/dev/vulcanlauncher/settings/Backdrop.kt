package dev.vulcanlauncher.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.model.Crop
import dev.vulcanlauncher.model.place
import dev.vulcanlauncher.model.softBlur
import dev.vulcanlauncher.ui.glassFor

/** The picture is drawn this many times smaller than the screen: under a blur nobody sees it, and it is quick. */
private const val SMALLER = 8

/** The last backdrop and what it was made of. */
private var kept: Pair<String, Bitmap>? = null

/**
 * The wallpaper as Settings shows it, blurred by [blur] px for a screen of [w]×[h]: a picture of our own, so nothing
 * behind the window can flash through it. As the window opened, the system lost the live wallpaper for one frame, and
 * the page blinked black. Null when the wallpaper wasn't set from here: only the system has that picture.
 */
fun Context.wallpaperBackdrop(w: Int, h: Int, blur: Int): Bitmap? {
    if (w <= 0 || h <= 0 || blur <= 0) return null
    return runCatching {
            if (!ownWallpaper()) return null
            val file = wallpaperSource()
            val saturation = wallpaperSaturation()
            val key = "${file.path} ${file.lastModified()} $w $h $blur $saturation"
            kept?.takeIf { it.first == key }?.let { return it.second }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            val sw = maxOf(1, w / SMALLER)
            val sh = maxOf(1, h / SMALLER)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= sw && bounds.outHeight / (sample * 2) >= sh) sample *= 2
            val small = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })!!
            val out = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            // In the middle and filling the screen, as the system draws it.
            val at = place(Crop(), small.width, small.height, sw, sh)
            val matrix = Matrix().apply {
                setScale(at.scale, at.scale)
                postTranslate(at.x, at.y)
            }
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = saturationFilter(saturation) }
            Canvas(out).drawBitmap(small, matrix, paint)
            val pixels = IntArray(sw * sh)
            out.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            out.setPixels(softBlur(pixels, sw, sh, maxOf(1, blur / SMALLER / 2)), 0, sw, 0, 0, sw, sh)
            kept = key to out
            out
        }
        .getOrNull()
}

/** The backdrop of [MainActivity]'s screen under the settings' glass; null as [wallpaperBackdrop], or with Glass off. */
fun MainActivity.settingsBackdrop(): Bitmap? {
    val style = glassFor("settings") ?: return null
    return wallpaperBackdrop(root.width, root.height, (style.blur * dp).toInt())
}

/** Makes [settingsBackdrop] ahead, off the main thread, for Settings to open without waiting for it. */
fun MainActivity.warmBackdrop() {
    val style = glassFor("settings") ?: return
    val (w, h) = root.width to root.height
    val blur = (style.blur * dp).toInt()
    val context = this
    Thread { context.wallpaperBackdrop(w, h, blur) }.start()
}
