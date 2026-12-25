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
import android.graphics.Paint
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import java.io.File

/** The longest side kept of a picked picture: enough for a foldable's inner screen. */
private const val MAX_SIDE = 3000
private const val MAX_SATURATION = 150
private const val STEP = 5
private const val SATURATION = "saturation"

/** The picked picture as it came, so its saturation can change later without picking it again. */
private fun SettingsActivity.source() = File(filesDir, "wallpaper_source.jpg")

private fun SettingsActivity.wallpaperPrefs() = getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

/** The wallpaper sheet, or the picture picker first when there is no picture yet. */
fun SettingsActivity.chooseWallpaper() {
    if (source().exists()) showWallpaperSheet() else pickWallpaperImage()
}

private fun SettingsActivity.pickWallpaperImage() {
    val intent = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
    runCatching { startActivityForResult(intent, MainActivity.REQ_WALLPAPER) }
        .onFailure { toast(R.string.no_app_handles) }
}

/** [uri] turned upright, scaled to [MAX_SIDE] and saved; then the sheet. */
fun SettingsActivity.wallpaperPicked(uri: Uri) {
    Thread {
            val saved = runCatching {
                val bitmap = decode(uri)
                source().outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (saved.isSuccess) showWallpaperSheet() else toast(R.string.wallpaper_failed)
            }
        }
        .start()
}

private fun SettingsActivity.decode(uri: Uri): Bitmap {
    if (android.os.Build.VERSION.SDK_INT >= 28)
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > MAX_SIDE)
                decoder.setTargetSize(info.size.width * MAX_SIDE / long, info.size.height * MAX_SIDE / long)
        }
    // ponytail: Android 8 ignores the picture's EXIF rotation.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options)!! }
}

private fun saturationFilter(percent: Int) =
    ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(percent / 100f) })

private fun SettingsActivity.showWallpaperSheet() {
    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
    val small = BitmapFactory.decodeFile(source().path, options) ?: return pickWallpaperImage()
    var saturation = wallpaperPrefs().getInt(SATURATION, 100)
    var alsoLock = false
    val preview =
        ImageView(this).apply {
            setImageBitmap(small)
            scaleType = ImageView.ScaleType.CENTER_CROP
            colorFilter = saturationFilter(saturation)
        }
    val body =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(preview, LinearLayout.LayoutParams(-1, (220 * dp).toInt()))
            addView(
                sheetSlider(
                    getString(R.string.wallpaper_saturation),
                    "$saturation%",
                    MAX_SATURATION / STEP,
                    saturation / STEP,
                ) { i, value ->
                    saturation = i * STEP
                    value.text = "$saturation%"
                    preview.colorFilter = saturationFilter(saturation)
                },
            )
            addView(sheetToggle(getString(R.string.wallpaper_lock_too), checked = alsoLock) { alsoLock = it })
        }
    sheet()
        .setTitle(R.string.wallpaper_saturation_title)
        .setView(body)
        .setNegativeButton(R.string.cancel, null)
        .setNeutralButton(R.string.wallpaper_other) { _, _ -> pickWallpaperImage() }
        .setPositiveButton(R.string.wallpaper_set) { _, _ -> setSaturated(saturation, alsoLock) }
        .show()
}

private fun SettingsActivity.setSaturated(saturation: Int, alsoLock: Boolean) {
    wallpaperPrefs().edit().putInt(SATURATION, saturation).apply()
    val file = source()
    val manager = WallpaperManager.getInstance(applicationContext)
    val context = applicationContext
    Thread {
            val done = runCatching {
                val picture = BitmapFactory.decodeFile(file.path)!!
                val out = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = saturationFilter(saturation) }
                Canvas(out).drawBitmap(picture, 0f, 0f, paint)
                val which =
                    WallpaperManager.FLAG_SYSTEM or (if (alsoLock) WallpaperManager.FLAG_LOCK else 0)
                manager.setBitmap(out, null, true, which)
            }
            android.os.Handler(context.mainLooper).post {
                android.widget.Toast.makeText(
                        context,
                        if (done.isSuccess) R.string.wallpaper_done else R.string.wallpaper_failed,
                        android.widget.Toast.LENGTH_SHORT,
                    )
                    .show()
            }
        }
        .start()
}
