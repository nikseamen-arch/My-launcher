package dev.vulcanlauncher.model

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// The object on the wallpaper that weather falls on: found by AI, cut out here, or drawn by hand. Pure parts.
// An outline is x, y pairs in shares (0..1) of the picture.

private val DETECT_REST = Regex("https://api\\.cloudflare\\.com(/client/v4/accounts/[a-fA-F0-9]{32}/ai)/v1(/chat/completions)?/?")
private val DETECT_GATEWAY =
    Regex("https://gateway\\.ai\\.cloudflare\\.com(/v1/[A-Za-z0-9_-]+/[A-Za-z0-9_-]+)/compat(/chat/completions)?/?")
private const val DETECTOR = "@cf/facebook/detr-resnet-50"

/** The object detector's URL on the same account as [endpoint]; null for any address but Cloudflare's. */
fun detectTarget(endpoint: String): String? {
    val url = endpoint.trim()
    DETECT_REST.matchEntire(url)?.let { return "https://api.cloudflare.com${it.groupValues[1]}/run/$DETECTOR" }
    DETECT_GATEWAY.matchEntire(url)?.let {
        return "https://gateway.ai.cloudflare.com${it.groupValues[1]}/workers-ai/$DETECTOR"
    }
    return null
}

data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int, val label: String)

private val VEHICLES = setOf("car", "truck", "bus", "motorcycle")

/** The detector's answer: the surest, largest vehicle, else the surest, largest thing of any kind. */
fun pickBox(body: String): Box? {
    val found = runCatching { JSONObject(body).getJSONArray("result") }.getOrNull() ?: return null
    val all =
        (0 until found.length()).mapNotNull {
            val o = found.optJSONObject(it) ?: return@mapNotNull null
            val b = o.optJSONObject("box") ?: return@mapNotNull null
            val score = o.optDouble("score", 0.0)
            val box =
                Box(b.optInt("xmin"), b.optInt("ymin"), b.optInt("xmax"), b.optInt("ymax"), o.optString("label"))
            if (score < 0.5 || box.right <= box.left || box.bottom <= box.top) null
            else box to score * (box.right - box.left) * (box.bottom - box.top)
        }
    return (all.filter { it.first.label in VEHICLES }.ifEmpty { all }).maxByOrNull { it.second }?.first
}

/**
 * The outline of what fills [box]: pixels whose colours are commoner in the box's middle than around the box, the
 * largest connected patch of them, traced by each row's ends. Null when the colours don't tell them apart.
 */
fun cutOut(pixels: IntArray, w: Int, h: Int, box: Box): FloatArray? {
    val l = box.left.coerceIn(0, w - 1)
    val t = box.top.coerceIn(0, h - 1)
    val r = box.right.coerceIn(l + 1, w)
    val b = box.bottom.coerceIn(t + 1, h)
    val bw = r - l
    val bh = b - t
    fun bin(c: Int) = (c shr 12 and 0xF00) or (c shr 8 and 0xF0) or (c shr 4 and 0xF)
    val inside = FloatArray(4096)
    val outside = FloatArray(4096)
    var ni = 0
    var no = 0
    for (y in max(0, t - bh / 5) until min(h, b + bh / 5)) for (x in max(0, l - bw / 5) until min(w, r + bw / 5)) {
        val c = bin(pixels[y * w + x])
        if (x < l || x >= r || y < t || y >= b) {
            outside[c]++
            no++
        } else if (x > l + bw / 4 && x < r - bw / 4 && y > t + bh / 4 && y < b - bh / 4) {
            inside[c]++
            ni++
        }
    }
    if (ni == 0) return null
    val on = BooleanArray(bw * bh) {
        val c = bin(pixels[(t + it / bw) * w + l + it % bw])
        inside[c] / ni > (if (no > 0) outside[c] / no else 0f)
    }
    // The largest connected patch.
    val patch = IntArray(on.size)
    val queue = IntArray(on.size)
    var best = 0
    var bestSize = 0
    var id = 0
    for (start in on.indices) {
        if (!on[start] || patch[start] != 0) continue
        id++
        var head = 0
        var tail = 0
        queue[tail++] = start
        patch[start] = id
        while (head < tail) {
            val at = queue[head++]
            fun visit(next: Int) {
                if (on[next] && patch[next] == 0) {
                    patch[next] = id
                    queue[tail++] = next
                }
            }
            if (at % bw > 0) visit(at - 1)
            if (at % bw < bw - 1) visit(at + 1)
            if (at >= bw) visit(at - bw)
            if (at < on.size - bw) visit(at + bw)
        }
        if (tail > bestSize) {
            bestSize = tail
            best = id
        }
    }
    if (bestSize < on.size / 8) return null
    val left = ArrayList<Float>()
    val right = ArrayList<Float>()
    val step = max(1, bh / 40)
    for (y in 0 until bh step step) {
        var first = -1
        var last = -1
        for (x in 0 until bw) if (patch[y * bw + x] == best) {
            if (first < 0) first = x
            last = x
        }
        if (first < 0) continue
        left.add((l + first) / w.toFloat())
        left.add((t + y) / h.toFloat())
        right.add((l + last + 1) / w.toFloat())
        right.add((t + y) / h.toFloat())
    }
    if (left.size < 6) return null
    val out = ArrayList<Float>(left)
    for (i in right.size - 2 downTo 0 step 2) {
        out.add(right[i])
        out.add(right[i + 1])
    }
    return out.toFloatArray()
}

/** The box itself with its corners cut, for when the colours can't be told apart. */
fun boxOutline(box: Box, w: Int, h: Int): FloatArray {
    val l = box.left / w.toFloat()
    val r = box.right / w.toFloat()
    val t = box.top / h.toFloat()
    val b = box.bottom / h.toFloat()
    val cx = (r - l) / 5
    val cy = (b - t) / 4
    return floatArrayOf(l, t + cy, l + cx, t, r - cx, t, r, t + cy, r, b - cy, r - cx, b, l + cx, b, l, b - cy)
}

/** For each of [columns] across the outline, the height of its highest point there; NaN where it has none. */
fun topEdge(outline: FloatArray, columns: Int): FloatArray =
    FloatArray(columns) { i ->
        val x = (i + 0.5f) / columns
        var top = Float.NaN
        val n = outline.size / 2
        for (a in 0 until n) {
            val b = (a + 1) % n
            val x1 = outline[2 * a]
            val x2 = outline[2 * b]
            if (x1 == x2 || x < min(x1, x2) || x > max(x1, x2)) continue
            val y = outline[2 * a + 1] + (outline[2 * b + 1] - outline[2 * a + 1]) * (x - x1) / (x2 - x1)
            if (top.isNaN() || y < top) top = y
        }
        top
    }

/**
 * Bright edges that face the sun, up and to the right: where light would catch. [luma] is 0..255 per pixel. Returns
 * x, y pairs in shares, the strongest first, spread out.
 */
fun glints(luma: IntArray, w: Int, h: Int, most: Int, keep: (Float, Float) -> Boolean): FloatArray {
    val found = ArrayList<Pair<Int, Int>>()
    for (y in 1 until h - 1) for (x in 1 until w - 1) {
        val at = y * w + x
        // Darker up and to the right than here: a lit rim.
        val edge = luma[at] - luma[at - w + 1]
        if (edge > 24 && luma[at] > 90 && keep(x / w.toFloat(), y / h.toFloat())) found.add(at to edge * luma[at])
    }
    found.sortByDescending { it.second }
    val gap = max(2, w / 14)
    val picked = ArrayList<Int>()
    for ((at, _) in found) {
        if (picked.none { abs(it % w - at % w) < gap && abs(it / w - at / w) < gap }) picked.add(at)
        if (picked.size == most) break
    }
    return FloatArray(picked.size * 2) {
        val at = picked[it / 2]
        if (it % 2 == 0) (at % w) / w.toFloat() else (at / w) / h.toFloat()
    }
}
