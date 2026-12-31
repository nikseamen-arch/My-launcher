package dev.vulcanlauncher.model

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * The unfolded screen of a foldable can have a home layout of its own (setting "foldLayout"). It lives in the `layout`
 * preferences beside the usual one, under keys prefixed "inner", so both are written, backed up and reset together.
 */
fun foldable(context: Context) =
    Build.VERSION.SDK_INT >= 30 && context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)

/** Whether [context]'s screen right now takes the second layout. */
fun innerScreen(context: Context, looks: Looks) =
    useInnerLayout(looks.on("foldLayout"), foldable(context), context.resources.configuration.smallestScreenWidthDp)

fun useInnerLayout(on: Boolean, foldable: Boolean, smallestWidthDp: Int) = on && foldable && smallestWidthDp >= 600

/** The unfolded grid is two folded ones side by side, so a widget keeps its size and the halves are equal. */
fun innerCols(cols: Int) = cols * 2

/** The columns a screen shows for the [stored] ones; a sheet shows these and saves the stored. */
fun shownCols(inner: Boolean, stored: Int) = if (inner) innerCols(stored) else stored

/** The folded screen's [items] as the unfolded one starts with them: in the same cells, on a grid twice as wide. */
fun besideFolded(items: List<Item>): List<Item> = items.map { i ->
    i.copy(free = i.free?.let { it.copy(cols = innerCols(it.cols)) })
}

/** The unfolded app drawer holds at least this many columns. */
const val INNER_DRAWER_COLS = 7

/** The unfolded dock holds at least this many, so there's room beside a usual dock's five. */
const val INNER_DOCK_COLS = 7

/** The unfolded dock's icons closed up from the left: it is only as wide as they are, so a gap would sit off centre. */
fun packDock(items: List<Item>): List<Item> {
    val at = HashMap<Item, Int>()
    for (page in items.filter { isDock(it.page) }.groupBy { it.page }.values) {
        var x = 0
        for (i in page.sortedBy { it.x }) {
            at[i] = x
            x += i.w
        }
    }
    return items.map { i -> at[i]?.takeIf { it != i.x }?.let { i.copy(x = it) } ?: i }
}

/** Settings the unfolded screen keeps for itself: the grid, sizes, labels and the dock. The style stays shared. */
val PER_SCREEN =
    setOf(
        "cols", "rows", "pageMargin", "iconSize", "labels", "labelSize", "labelColor", "labelFont", "labelLines",
        "labelShadow", "searchBar", "indicator", "widgetRadius", "widgetPadding", "dock", "dockCols", "dockPages",
        "dockIconSize", "dockLabels", "dockPadding", "dockBg", "dockColor", "dockAlpha", "dockShadow", "dockRadius",
        "dockBlur", "dockHeight", "dockBehindNav", "swipeIndicator", "dockOverlay", "drawerCols", "drawerRows",
        "drawerIconSize", "drawerLabels", "drawerLabelSize", "folderIconSize", "folderLabelSize",
        "folderCols", "folderRows", "slidePanel", "slideApps", "slideRows", "slideCols", "slideLabels",
        "slideStyle", "slideAlpha", "slideSpeed", "slideNotice",
    )

/** Where [key] is stored for this screen. */
fun screenKey(inner: Boolean, key: String) = if (inner && key in PER_SCREEN) "inner.$key" else key

private fun innerKey(key: String) = "inner" + key.replaceFirstChar { it.uppercase() }

private val LAYOUT_KEYS = listOf("items", "version", "sub", "pages", "defaultPage")

/** [file]'s layout values under the second layout's keys. */
fun <V> asInner(file: Map<String, V>): Map<String, V> =
    file.filterKeys { it in LAYOUT_KEYS }.mapKeys { innerKey(it.key) }

/** The second layout held in the preferences [all], under the usual keys; empty when there is none. */
fun <V> innerOf(all: Map<String, V>): Map<String, V> =
    LAYOUT_KEYS.mapNotNull { k -> all[innerKey(k)]?.let { k to it } }.toMap()
