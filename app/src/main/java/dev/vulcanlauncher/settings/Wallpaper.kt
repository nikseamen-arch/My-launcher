package dev.vulcanlauncher.settings

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.WallpaperActivity
import dev.vulcanlauncher.model.Crop
import dev.vulcanlauncher.model.foldable
import dev.vulcanlauncher.model.place
import java.io.File

/** The longest side kept of a picked picture: enough for a foldable's inner screen. */
private const val MAX_SIDE = 3000
const val MAX_SATURATION = 150

/**
 * One wallpaper of the phone, with a photo, a crop and a saturation of its own: home or the lock screen, on the cover
 * screen or on a foldable's inner one.
 */
enum class WallpaperSpot(val key: String, val lock: Boolean, val inner: Boolean) {
    HOME("home", false, false),
    LOCK("lock", true, false),
    INNER_HOME("innerHome", false, true),
    INNER_LOCK("innerLock", true, true);

    companion object {
        fun of(lock: Boolean, inner: Boolean) = entries.first { it.lock == lock && it.inner == inner }
    }
}

/** Whether this is a foldable's inner screen, whatever home's layout there. */
fun Context.onInnerScreen() = foldable(this) && resources.configuration.smallestScreenWidthDp >= 600

private fun Context.wallpaperPrefs() = getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

/** The photo of [spot] as it was picked, to be placed anew later. */
private fun Context.photoOf(spot: WallpaperSpot) = File(filesDir, "wallpaper_${spot.key}.jpg")

/** What [spot], a home one, shows: the photo cropped to the screen, for weather to fall on. */
private fun Context.shownOn(spot: WallpaperSpot) = File(filesDir, "wallpaper_${spot.key}_shown.jpg")

/** A photo just picked for one of the screens, not set anywhere yet. */
fun Context.pickedPhoto(inner: Boolean) =
    File(filesDir, if (inner) "wallpaper_picked_inner.jpg" else "wallpaper_picked.jpg")

/** Before each spot had its own: the one picture, set uncropped. */
private fun Context.oldPicture() = File(filesDir, "wallpaper_source.jpg")

/** [spot]'s photo, or the one of before; null when none was set from here. */
fun Context.setPhoto(spot: WallpaperSpot): File? =
    listOf(photoOf(spot), photoOf(WallpaperSpot.of(false, spot.inner)), oldPicture()).firstOrNull { it.exists() }

fun Context.cropOf(spot: WallpaperSpot) = Crop.of(wallpaperPrefs().getString("crop.${spot.key}", null))

fun Context.saturationOf(spot: WallpaperSpot): Int =
    wallpaperPrefs().let { it.getInt("saturation.${spot.key}", it.getInt("saturation", 100)) }

/**
 * The home spot whose picture the screen shows now, by Android's number of the wallpaper: this screen's, or the other
 * one's where the phone keeps one for both. Null: not set from here, or set before the spots.
 */
private fun Context.shownSpot(): WallpaperSpot? {
    val now = WallpaperManager.getInstance(this).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    val here = WallpaperSpot.of(false, onInnerScreen())
    val there = WallpaperSpot.of(false, !here.inner)
    fun id(spot: WallpaperSpot) = if (shownOn(spot).exists()) wallpaperPrefs().getInt("id.${spot.key}", -1) else null
    // Samsung's foldables keep a wallpaper for each screen, whatever number they give it.
    val apart = android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)
    return when (shownPhoto(id(here), id(there), now, apart)) {
        Shown.HERE -> here
        Shown.THERE -> there
        Shown.NONE -> null
    }
}

enum class Shown {
    HERE,
    THERE,
    NONE,
}

/**
 * Whose photo a screen shows: [here] and [there] are the numbers of the wallpapers set from here on it and on the other
 * screen (null: none), [now] the one Android gives. With the screens' wallpapers [apart], the other's number means that
 * the number is common, not the picture: this screen's own photo still stands.
 */
fun shownPhoto(here: Int?, there: Int?, now: Int, apart: Boolean): Shown =
    when {
        here == now -> Shown.HERE
        there != now -> Shown.NONE
        here != null && apart -> Shown.HERE
        else -> Shown.THERE
    }

/**
 * Home's picture on the cover or the [inner] screen as last set from here, to show it small. Null when there is none,
 * or when the number Android gives fits neither screen's: another app has set one since, and which screen's is not known.
 */
fun Context.homePicture(inner: Boolean): File? {
    val spot = WallpaperSpot.of(false, inner)
    val now = WallpaperManager.getInstance(this).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    val known = listOf(false, true).any { wallpaperPrefs().getInt("id.${WallpaperSpot.of(false, it).key}", -1) == now }
    return shownOn(spot).takeIf { known && it.exists() }
}

/** The picture home shows, as set from here ([ownWallpaper]). */
fun Context.wallpaperSource(): File = shownSpot()?.let(::shownOn) ?: oldPicture()

/** True while the home screen still shows the picture set from here: only then can weather fall on it. */
fun Context.ownWallpaper(): Boolean =
    shownSpot() != null ||
        oldPicture().exists() &&
            wallpaperPrefs().getInt("setId", -1) ==
                WallpaperManager.getInstance(this).getWallpaperId(WallpaperManager.FLAG_SYSTEM)

/** The saturation still to be given to [wallpaperSource]: a cropped picture is kept with its own. */
fun Context.wallpaperSaturation() = if (shownSpot() != null) 100 else wallpaperPrefs().getInt("saturation", 100)

/** The key of the outline drawn on the picture home shows: each screen's picture has its own. */
fun Context.outlineKey() = outlineKey(shownSpot()?.inner == true)

private fun outlineKey(inner: Boolean) = if (inner) "outline.inner" else "outline"

/** Placing a photo as the wallpaper ([WallpaperActivity]). */
fun SettingsActivity.chooseWallpaper() = startActivity(Intent(this, WallpaperActivity::class.java))

/** [uri] turned upright, scaled to [MAX_SIDE] and saved in [to], a [pickedPhoto]. Off the main thread. */
fun Context.keepPicked(uri: Uri, to: File) {
    val bitmap = decode(uri)
    to.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
}

private fun Context.decode(uri: Uri): Bitmap {
    if (android.os.Build.VERSION.SDK_INT >= 28)
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > MAX_SIDE)
                decoder.setTargetSize(
                    maxOf(1, info.size.width * MAX_SIDE / long),
                    maxOf(1, info.size.height * MAX_SIDE / long),
                )
        }
    // ponytail: Android 8 ignores the picture's EXIF rotation.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options)!! }
}

fun saturationFilter(percent: Int) =
    ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(percent / 100f) })

/**
 * Sets [photo], read from [file], on [spots] of the screen of [w]×[h] px that is open now. Off the main thread. False,
 * with nothing noted, when that screen is no longer the open one ([still]): the picture may be on neither or the other.
 */
fun Context.setWallpaper(
    photo: Bitmap,
    file: File,
    spots: List<WallpaperSpot>,
    crop: Crop,
    saturation: Int,
    w: Int,
    h: Int,
    still: () -> Boolean,
): Boolean {
    val at = place(crop, photo.width, photo.height, w, h)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val matrix = Matrix().apply {
        setScale(at.scale, at.scale)
        postTranslate(at.x, at.y)
    }
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = saturationFilter(saturation) }
    Canvas(out).drawBitmap(photo, matrix, paint)
    val manager = WallpaperManager.getInstance(this)
    var which = 0
    for (spot in spots) which = which or if (spot.lock) WallpaperManager.FLAG_LOCK else WallpaperManager.FLAG_SYSTEM
    if (!still()) return false
    manager.setBitmap(out, null, true, which)
    if (!still()) return false
    val prefs = wallpaperPrefs()
    for (spot in spots) {
        val kept = photoOf(spot)
        val same = kept == file && cropOf(spot) == crop
        if (kept != file) file.copyTo(kept, overwrite = true)
        val edit = prefs.edit().putString("crop.${spot.key}", crop.toString())
        edit.putInt("saturation.${spot.key}", saturation)
        if (!spot.lock) {
            shownOn(spot).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            edit.putInt("id.${spot.key}", manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM))
            // The outline was drawn on another picture.
            if (!same)
                getSharedPreferences("weather", Context.MODE_PRIVATE).edit().remove(outlineKey(spot.inner)).apply()
        }
        edit.apply()
    }
    return true
}
