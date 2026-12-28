package dev.vulcanlauncher.model

/** The most a photo is enlarged past the size that just fills the screen. */
const val MAX_ZOOM = 4f

/**
 * Which part of a photo a wallpaper shows: [zoom] times the size that just fills the screen, with the point ([cx], [cy])
 * of the photo, in parts of its sides, in the middle.
 */
data class Crop(val zoom: Float = 1f, val cx: Float = 0.5f, val cy: Float = 0.5f) {
    override fun toString() = "$zoom,$cx,$cy"

    companion object {
        /** What [toString] wrote; the whole photo in the middle for anything else. */
        fun of(text: String?): Crop {
            val n = text?.split(',')?.mapNotNull { it.toFloatOrNull()?.takeIf(Float::isFinite) }.orEmpty()
            if (n.size != 3) return Crop()
            return Crop(n[0].coerceIn(1f, MAX_ZOOM), n[1].coerceIn(0f, 1f), n[2].coerceIn(0f, 1f))
        }
    }
}

/** A photo of [pw]×[ph] px drawn on a [w]×[h] px screen: [scale] times its size, its corner at ([x], [y]). */
data class Placed(val scale: Float, val x: Float, val y: Float)

/** Where the photo is drawn under [crop]: the screen is always covered whole. */
fun place(crop: Crop, pw: Int, ph: Int, w: Int, h: Int): Placed {
    val scale = maxOf(w / pw.toFloat(), h / ph.toFloat()) * crop.zoom
    return Placed(
        scale,
        (w / 2f - crop.cx * pw * scale).coerceIn(minOf(0f, w - pw * scale), 0f),
        (h / 2f - crop.cy * ph * scale).coerceIn(minOf(0f, h - ph * scale), 0f),
    )
}

/** The crop that draws the photo at [at] with [zoom], for the next step to start from what is seen. */
private fun cropAt(at: Placed, zoom: Float, pw: Int, ph: Int, w: Int, h: Int) =
    Crop(zoom, (w / 2f - at.x) / (pw * at.scale), (h / 2f - at.y) / (ph * at.scale))

/** [crop] dragged by ([dx], [dy]) px and zoomed [by] times round the point ([fx], [fy]) of the screen. */
fun moved(crop: Crop, dx: Float, dy: Float, by: Float, fx: Float, fy: Float, pw: Int, ph: Int, w: Int, h: Int): Crop {
    val was = place(crop, pw, ph, w, h)
    val zoom = (crop.zoom * by).coerceIn(1f, MAX_ZOOM)
    val k = zoom / crop.zoom
    val to = Placed(was.scale * k, fx - (fx - was.x) * k + dx, fy - (fy - was.y) * k + dy)
    val free = cropAt(to, zoom, pw, ph, w, h)
    return cropAt(place(free, pw, ph, w, h), zoom, pw, ph, w, h)
}
