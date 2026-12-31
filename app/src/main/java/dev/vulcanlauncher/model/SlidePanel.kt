package dev.vulcanlauncher.model

/** The slide-out panel stores a separate, ordered app selection, never changes the desktop layout. */
const val SLIDE_MAX_APPS = 27
private const val MAX_SLIDE_VALUE = 16384

fun slideAppsValid(value: String): Boolean {
    if (value == "auto" || value.isEmpty()) return true
    if (value.length > MAX_SLIDE_VALUE) return false
    val keys = value.split(',')
    return keys.size <= SLIDE_MAX_APPS && keys.all { parseAppKey(it) != null } && keys.distinct().size == keys.size
}

/** Automatic selection follows the available cells; explicitly saved keys are never truncated. */
fun slideKeys(
    value: String,
    items: List<Item>,
    autoLimit: Int = SLIDE_MAX_APPS,
    available: (String) -> Boolean = { true },
): List<String> =
    if (value == "auto")
        items.asSequence().filter { it.page >= 0 && it.isApp }
            .sortedWith(compareBy<Item> { it.page }.thenBy { it.y }.thenBy { it.x })
            .map { it.appKey }.distinct().filter(available)
            .take(autoLimit.coerceIn(0, SLIDE_MAX_APPS)).toList()
    else if (slideAppsValid(value) && value.isNotEmpty()) value.split(',')
    else emptyList()

/** Only confirmed removals are pruned. Paused, disabled, locked and otherwise unavailable apps keep their keys. */
fun pruneSlideKeys(keys: List<String>, uninstalled: (Item) -> Boolean): List<String> =
    keys.filterNot { key ->
        val (pkg, cls, serial) = parseAppKey(key) ?: return@filterNot false
        uninstalled(Item(0, 0, 0, pkg = pkg, cls = cls, user = serial))
    }

fun slideCapacity(rows: Int, cols: Int): Int = rows.coerceIn(1, 3) * cols.coerceIn(2, 9)

/** Editing must show the saved cells even when a drag does not zoom home. */
fun slideHidesIcons(enabled: Boolean, dockVisible: Boolean, normal: Boolean, dragging: Boolean, resizing: Boolean) =
    enabled && dockVisible && normal && !dragging && !resizing

/** Bounds in root coordinates, respecting the visible bottom or side dock and system inset margins. */
data class SlideBounds(val left: Int, val top: Int, val width: Int, val height: Int)

fun slideBounds(
    left: Int, top: Int, right: Int, bottom: Int,
    dockLeft: Int, dockTop: Int, side: Boolean,
    maxWidth: Int, height: Int, gap: Int,
): SlideBounds? {
    val endX = if (side) minOf(right, dockLeft - gap) else right
    val endY = if (side) bottom else minOf(bottom, dockTop - gap)
    val width = minOf(maxWidth, endX - left)
    val h = minOf(height, endY - top)
    if (width <= 0 || h <= 0) return null
    val x = if (side) endX - width else left + (endX - left - width) / 2
    return SlideBounds(x, endY - h, width, h)
}


/** One count per package/profile, in panel order. Aliases never inflate the total. */
fun <T> slideNotifications(apps: List<T>, key: (T) -> String, count: (String) -> Int): List<Pair<T, Int>> =
    apps.distinctBy(key).mapNotNull { app -> count(key(app)).takeIf { it > 0 }?.let { app to it } }

fun slideNoticeTotal(counts: List<Int>): Int =
    counts.sumOf { it.toLong() }.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

fun slideNoticeNumber(count: Int): String = if (count > 99) "99+" else count.toString()
