package dev.vulcanlauncher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import dev.vulcanlauncher.model.glints
import dev.vulcanlauncher.model.topEdge
import dev.vulcanlauncher.settings.ownWallpaper
import dev.vulcanlauncher.settings.wallpaperSaturation
import dev.vulcanlauncher.settings.wallpaperSource

private const val SIDE = 1600
private const val LUMA = 160
const val TOP_COLUMNS = 160

/** Our wallpaper as weather needs it: the pixels, the object on it (null: all of it) and where light catches. */
class WeatherPicture(val bitmap: Bitmap, val outline: FloatArray?, val top: FloatArray?, val glints: FloatArray)

/** The wallpaper's source, no larger than [side]; null if there is none. */
fun Context.pictureBitmap(side: Int): Bitmap? {
    val file = wallpaperSource()
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > side) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun inside(outline: FloatArray, x: Float, y: Float): Boolean {
    var hit = false
    val n = outline.size / 2
    var b = n - 1
    for (a in 0 until n) {
        val ay = outline[2 * a + 1]
        val by = outline[2 * b + 1]
        if ((ay > y) != (by > y) && x < (outline[2 * b] - outline[2 * a]) * (y - ay) / (by - ay) + outline[2 * a])
            hit = !hit
        b = a
    }
    return hit
}

/** Null when weather on the picture is off, or the wallpaper isn't ours. Off the main thread. */
fun Context.weatherPicture(): WeatherPicture? =
    runCatching {
            val prefs = WeatherPrefs(this)
            if (prefs.picture == 0 || !ownWallpaper()) return null
            val plain = pictureBitmap(SIDE) ?: return null
            val bitmap = Bitmap.createBitmap(plain.width, plain.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            paint.colorFilter =
                ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(wallpaperSaturation() / 100f) })
            Canvas(bitmap).drawBitmap(plain, 0f, 0f, paint)
            val outline = if (prefs.picture == 2) prefs.outline else null
            val w = LUMA
            val h = (LUMA * bitmap.height / bitmap.width).coerceAtLeast(3)
            val small = IntArray(w * h)
            Bitmap.createScaledBitmap(bitmap, w, h, true).getPixels(small, 0, w, 0, 0, w, h)
            val luma =
                IntArray(small.size) {
                    val c = small[it]
                    ((c shr 16 and 255) * 30 + (c shr 8 and 255) * 59 + (c and 255) * 11) / 100
                }
            WeatherPicture(
                bitmap,
                outline,
                outline?.let { topEdge(it, TOP_COLUMNS) },
                glints(luma, w, h, if (outline == null) 26 else 16) { x, y -> outline == null || inside(outline, x, y) },
            )
        }
        .getOrNull()
