package dev.vulcanlauncher.model

/** Parts of a cell that [Free]'s insets count in. */
const val FINE = 10_000

/** How far a widget may reach into a cell and still leave it to an icon: an icon doesn't fill its cell. */
const val REACH = FINE * 12 / 100

/** Rounding left over when two widgets' edges meet. */
private const val TOUCH = FINE / 100

/**
 * A home widget's own size, free of the grid: how far its edges sit inside the cells it takes ([Item.x], [Item.w]…), in
 * [FINE] parts of a cell, on the grid of [cols]×[rows] (sub-)cells those cells belong to. An edge up to [REACH] outside
 * them is negative. On another grid the widget keeps its place on the page and takes other cells ([onGrid]).
 */
data class Free(val cols: Int, val rows: Int, val l: Int = 0, val t: Int = 0, val r: Int = 0, val b: Int = 0)

/** A rectangle on a page, in [FINE] parts of a cell from its top start corner. */
data class Fine(val l: Int, val t: Int, val r: Int, val b: Int)

/** The cells ([x], [y], [w], [h]) less the insets of [free]. */
fun fine(x: Int, y: Int, w: Int, h: Int, free: Free?) =
    Fine(
        x * FINE + (free?.l ?: 0),
        y * FINE + (free?.t ?: 0),
        (x + w) * FINE - (free?.r ?: 0),
        (y + h) * FINE - (free?.b ?: 0),
    )

val Item.fine
    get() = fine(x, y, w, h, free)

/** Whether [a] and [b] cover each other. Only two [widgets] may share a cell; near an icon a widget has [REACH]. */
fun clash(a: Fine, b: Fine, widgets: Boolean): Boolean {
    val slack = if (widgets) TOUCH else REACH + TOUCH
    return a.l < b.r - slack && b.l < a.r - slack && a.t < b.b - slack && b.t < a.b - slack
}

/** Whether two items of one page cover each other. */
fun clash(a: Item, b: Item) = clash(a.fine, b.fine, widgets = a.free != null && b.free != null)

/** Whether two widgets are about as large, to stack them: within a quarter of a cell each way. */
fun Fine.sameSize(o: Fine) =
    Math.abs((r - l) - (o.r - o.l)) < FINE / 4 && Math.abs((b - t) - (o.b - o.t)) < FINE / 4

/** A rectangle in px. */
data class PageBox(val l: Float, val t: Float, val r: Float, val b: Float) {
    fun hits(o: PageBox) = l < o.r - 1f && o.l < r - 1f && t < o.b - 1f && o.t < b - 1f
}

/**
 * Where a widget let go at [at] lands on a [width]×[height] page: just there, but whole on the page, its edges caught
 * by the page's and the [others]' within [pull], and off the others: the nearest place beside them. Null: no place.
 */
fun looseSpot(at: PageBox, width: Float, height: Float, others: List<PageBox>, pull: Float, overlapOk: Boolean): PageBox? {
    val w = at.r - at.l
    val h = at.b - at.t
    val maxX = width - w
    val maxY = height - h
    if (maxX < -1f || maxY < -1f) return null
    fun box(x: Float, y: Float) = PageBox(x, y, x + w, y + h)
    fun caught(v: Float, size: Float, max: Float, lines: List<Float>): Float {
        val spots = lines.flatMap { listOf(it, it - size) } + 0f + max
        return (spots.minByOrNull { Math.abs(it - v) }?.takeIf { Math.abs(it - v) <= pull } ?: v)
            .coerceIn(0f, maxOf(0f, max))
    }
    val x = caught(at.l, w, maxX, others.flatMap { listOf(it.l, it.r) })
    val y = caught(at.t, h, maxY, others.flatMap { listOf(it.t, it.b) })
    if (overlapOk || others.none { it.hits(box(x, y)) }) return box(x, y)
    val xs = (others.flatMap { listOf(it.r, it.l - w) } + x).filter { it > -1f && it < maxX + 1f }
    val ys = (others.flatMap { listOf(it.b, it.t - h) } + y).filter { it > -1f && it < maxY + 1f }
    return xs.flatMap { a -> ys.map { b -> box(a, b) } }
        .filter { c -> others.none { it.hits(c) } }
        .minByOrNull { (it.l - at.l) * (it.l - at.l) + (it.t - at.t) * (it.t - at.t) }
}

/** A line that shows how a moved widget stands: down the page at x = [at] px or, not [upright], across it at y. */
data class Guide(val upright: Boolean, val at: Float, val middle: Boolean)

/**
 * The lines a widget at [box] meets, within [near] px, on a [width]×[height] page: its edges with the [others]' edges,
 * and its middle with the page's. They only show; nothing is moved to them.
 */
fun alignGuides(box: PageBox, width: Float, height: Float, others: List<PageBox>, near: Float): List<Guide> {
    fun along(from: Float, to: Float, page: Float, upright: Boolean, edges: List<Float>): List<Guide> {
        fun met(v: Float) = edges.filter { Math.abs(it - v) <= near }.minByOrNull { Math.abs(it - v) }
        val sides = listOfNotNull(met(from), met(to)).distinct().map { Guide(upright, it, middle = false) }
        val centred = Math.abs((from + to - page) / 2) <= near
        return if (centred) sides + Guide(upright, page / 2, middle = true) else sides
    }
    return along(box.l, box.r, width, true, others.flatMap { listOf(it.l, it.r) }) +
        along(box.t, box.b, height, false, others.flatMap { listOf(it.t, it.b) })
}

/**
 * [items] with the icons [widget] covers moved to the nearest free cells of its page, in [step]s; null when they don't
 * all fit.
 */
fun clearedFor(widget: Item, items: List<Item>, cols: Int, rows: Int, step: Int): List<Item>? {
    fun covered(i: Item) = i.page == widget.page && !i.isBlock && clash(widget, i)
    val placed = (items.filter { it.page == widget.page && !covered(it) } + widget).toMutableList()
    return items.map { i ->
        if (!covered(i)) i
        else {
            val spots =
                (0..rows - i.h step step).flatMap { y -> (0..cols - i.w step step).map { x -> i.copy(x = x, y = y) } }
            val to =
                spots
                    .filter { c -> placed.none { clash(it, c) } }
                    .minByOrNull { Math.abs(it.x - i.x) + Math.abs(it.y - i.y) } ?: return null
            placed += to
            to
        }
    }
}

/** The cells from [from] to [to] ([FINE] parts) on an axis of [n]: the first and how many. */
private fun cells(from: Int, to: Int, n: Int): Pair<Int, Int> {
    val first = Math.floorDiv(from + REACH, FINE).coerceIn(0, maxOf(0, n - 1))
    val end = -Math.floorDiv(-(to - REACH), FINE)
    return first to end.coerceIn(first + 1, maxOf(first + 1, n)) - first
}

/** This widget at [at] on a grid of [cols]×[rows]. */
fun Item.placed(at: Fine, cols: Int, rows: Int): Item {
    val (x, w) = cells(at.l, at.r, cols)
    val (y, h) = cells(at.t, at.b, rows)
    return copy(
        x = x,
        y = y,
        w = w,
        h = h,
        free = Free(cols, rows, at.l - x * FINE, at.t - y * FINE, (x + w) * FINE - at.r, (y + h) * FINE - at.b),
    )
}

/**
 * This item for a home grid of [cols]×[rows]: a widget keeps its size and place on the page whatever grid it was put on;
 * one that has no size of its own yet takes that of its cells. In the dock, and for anything else, only cells count.
 */
fun Item.onGrid(cols: Int, rows: Int): Item {
    val f = free
    if (isDock(page) || !isBlock) return if (f == null) this else copy(free = null)
    if (f != null && f.cols == cols && f.rows == rows) return this
    if (f == null || x + w > f.cols || y + h > f.rows)
        return if (x + w > cols || y + h > rows) copy(free = null) else copy(free = Free(cols, rows))
    fun across(v: Int) = Math.round(v.toDouble() * cols / f.cols).toInt()
    fun down(v: Int) = Math.round(v.toDouble() * rows / f.rows).toInt()
    val at = fine
    return placed(Fine(across(at.l), down(at.t), across(at.r), down(at.b)), cols, rows)
}

/**
 * [items] on a home grid of [cols]×[rows] ([onGrid]). Icons a widget comes to cover by taking other cells are put off
 * the grid, for fitItems to give them a free one, even where widgets may overlap.
 */
fun onGrid(items: List<Item>, cols: Int, rows: Int): List<Item> {
    val out = items.map { it.onGrid(cols, rows) }
    val changed = out.indices.filter { items[it].free != null && out[it].free != null && out[it] != items[it] }
    if (changed.isEmpty()) return out
    return out.mapIndexed { n, i ->
        if (
            !i.isBlock &&
                !isDock(i.page) &&
                changed.any { w -> out[w].page == i.page && clash(out[w], i) && !clash(items[w], i) }
        )
            i.copy(x = MAX_CELL, y = MAX_CELL)
        else i
    }
}

/** [free] as stored, or null when it makes no sense for a [w]×[h] widget. */
fun checkedFree(free: Free?, w: Int, h: Int): Free? = free?.takeIf {
    it.cols in 1..MAX_CELL &&
        it.rows in 1..MAX_CELL &&
        listOf(it.l, it.t, it.r, it.b).all { v -> v >= -FINE } &&
        it.l.toLong() + it.r < w.toLong() * FINE &&
        it.t.toLong() + it.b < h.toLong() * FINE
}
