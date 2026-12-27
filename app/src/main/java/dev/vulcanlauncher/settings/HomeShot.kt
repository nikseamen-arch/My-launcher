package dev.vulcanlauncher.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.view.ViewGroup
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.icons.snapshot
import java.io.File

/** Home as it looks now, with nothing behind it: its page, dots and dock, as a picture of the whole screen. */
fun MainActivity.homeShot(width: Int, height: Int): Bitmap? {
    if (width <= 0 || height <= 0 || root.width != width || root.height != height || content.width <= 0) return null
    val (x, y) = content.placeIn(root)
    // Before Android 15 some widgets hold pictures a software canvas can't draw; the dock alone is shown then.
    return runCatching {
            snapshot(width, height) {
                it.translate(x.toFloat(), y.toFloat())
                content.draw(it)
            }
        }
        .onFailure { android.util.Log.w("Vulcan", "home preview not drawn", it) }
        .getOrNull()
}

/** The dock alone, for a screen home was never laid out for while the wallpaper is placed. */
fun MainActivity.dockShot(): Bitmap? {
    val box = dockBox.takeIf { it.visibility == View.VISIBLE && it.width > 0 && it.height > 0 } ?: return null
    // fallback: a dock that can't be drawn leaves the photo bare
    return runCatching { snapshot(box.width, box.height) { box.draw(it) } }.getOrNull()
}

/** Where this view is laid out in [top], without the moves and scales an animation gives it. */
private fun View.placeIn(top: ViewGroup): Pair<Int, Int> {
    var x = 0
    var y = 0
    var v: View = this
    while (v !== top) {
        x += v.left
        y += v.top
        v = v.parent as? View ?: break
    }
    return x to y
}

private fun MainActivity.shotFile(inner: Boolean) = File(cacheDir, if (inner) "home-inner.png" else "home-cover.png")

/** Keeps [shot] for when the phone is folded or unfolded over the wallpaper screen: home isn't laid out for it then. */
fun MainActivity.keepShot(shot: Bitmap, inner: Boolean) {
    val file = shotFile(inner)
    val whole = File(file.path + ".tmp")
    runCatching {
            whole.outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
            whole.renameTo(file)
        }
        .onFailure { android.util.Log.w("Vulcan", "home preview not kept", it) }
}

/** The picture [keepShot] kept, when it is of a screen this size. */
fun MainActivity.keptShot(inner: Boolean, width: Int, height: Int): Bitmap? =
    // fallback: with no picture kept the dock alone is shown
    runCatching { BitmapFactory.decodeFile(shotFile(inner).path) }
        .getOrNull()
        ?.takeIf { it.width == width && it.height == height }
