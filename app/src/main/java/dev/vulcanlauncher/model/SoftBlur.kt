package dev.vulcanlauncher.model

/** One pass of a box blur of [r] px along rows of [w], read [from] and written turned on its side to [to]. */
private fun boxAcross(from: IntArray, to: IntArray, w: Int, h: Int, r: Int) {
    val n = 2 * r + 1
    for (y in 0 until h) {
        var red = 0
        var green = 0
        var blue = 0
        fun at(x: Int) = from[y * w + x.coerceIn(0, w - 1)]
        for (x in -r..r) {
            val c = at(x)
            red += c shr 16 and 255
            green += c shr 8 and 255
            blue += c and 255
        }
        for (x in 0 until w) {
            to[x * h + y] =
                -0x1000000 or ((red + r) / n shl 16) or ((green + r) / n shl 8) or ((blue + r) / n)
            val gone = at(x - r)
            val come = at(x + r + 1)
            red += (come shr 16 and 255) - (gone shr 16 and 255)
            green += (come shr 8 and 255) - (gone shr 8 and 255)
            blue += (come and 255) - (gone and 255)
        }
    }
}

/** The opaque picture [pixels] of [w]×[h] blurred by about [radius] px: three box blurs, close to a Gaussian one. */
fun softBlur(pixels: IntArray, w: Int, h: Int, radius: Int): IntArray {
    if (radius <= 0 || w <= 0 || h <= 0) return pixels
    val a = pixels.copyOf()
    val b = IntArray(a.size)
    repeat(3) {
        boxAcross(a, b, w, h, radius)
        boxAcross(b, a, h, w, radius)
    }
    return a
}
