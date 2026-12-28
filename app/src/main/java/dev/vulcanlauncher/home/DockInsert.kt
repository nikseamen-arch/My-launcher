package dev.vulcanlauncher.home

import android.view.View
import dev.vulcanlauncher.FolderChild
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.model.Motion
import dev.vulcanlauncher.model.isDock
import kotlin.math.abs

/**
 * What has to move (old cell to new) for an icon to land on cell [at] of a row of [cols] with [taken] cells: the icons
 * from there to the nearest free cell step over by one. Empty when [at] is free, null when the row is full.
 */
fun shiftsForInsert(taken: Set<Int>, cols: Int, at: Int): Map<Int, Int>? {
    if (at !in taken) return emptyMap()
    val free = (0 until cols).filter { it !in taken }.minByOrNull { abs(it - at) } ?: return null
    return if (free > at) (at until free).associateWith { it + 1 } else (free + 1..at).associateWith { it - 1 }
}

/** Where a drop on the dock goes: into [merge] (a folder), or onto cell [x] after [moves]. */
class DockPlan(val merge: Item?, val x: Int, val moves: Map<Int, Int>)

/** Dragging an icon along the dock: the others slide apart to make room where the finger is. */
class DockInsert(private val a: MainActivity) {
    private var shown: CellLayout? = null
    private var wanted: Pair<CellLayout, Int>? = null
    private var timer: Runnable? = null

    /**
     * Null where the usual rules apply: not the dock, a widget dragged or in the row, or a full row. The middle of an
     * icon, where it is drawn now, makes a folder; its edges and the space between insert.
     */
    fun plan(cell: CellLayout, px: Float, py: Float, payload: Any?): DockPlan? {
        if (!isDock(cell.page) || !a.drag.dragMoved) return null
        if ((payload as? Item)?.isBlock == true || a.drag.asChild(payload) == null) return null
        // An item that isn't drawn keeps its cell, which this can't move.
        if (cell.held().any { it.page == cell.page }) return null
        val source = (payload as? Item)?.let { a.views[it] }
        val others = children(cell).filter { it !== source }
        if (others.any { params(it).w != 1 }) return null
        val at = cell.cellAt(px, py).first
        val along = if (cell.transposed) py else px
        for (v in others) {
            val middle =
                if (cell.transposed) v.top + v.translationY + v.height / 2f
                else v.left + v.translationX + v.width / 2f
            if (abs(along - middle) >= cell.cellW * 0.3f) continue
            val item = a.viewItems[v] ?: return null
            if (merges(item, payload)) return DockPlan(item, at, emptyMap())
        }
        val moves = shiftsForInsert(others.map { params(it).x }.toSet(), cell.cols, at) ?: return null
        return DockPlan(null, at, moves)
    }

    private fun merges(item: Item, payload: Any?) =
        item != payload &&
            !(payload is FolderChild &&
                item.folder &&
                item.page == payload.page &&
                item.x == payload.x &&
                item.y == payload.y) &&
            (item.isApp || item.folder || item.isShortcut || item.isAction || item.action == "activity")

    /** Slides the icons for [plan] once the finger has stayed there a moment, so one passing by doesn't push them. */
    fun preview(cell: CellLayout, plan: DockPlan) {
        if (wanted == cell to plan.x) return
        hold()
        wanted = cell to plan.x
        timer =
            a.later(180) {
                shown?.takeIf { it !== cell }?.let { slide(it, emptyMap()) }
                shown = cell
                slide(cell, plan.moves)
            }
    }

    /** Stops a slide still waiting; what has slid stays. */
    fun hold() {
        a.cancelLater(timer)
        timer = null
        wanted = null
    }

    /** Everything back in its place. */
    fun reset() {
        hold()
        shown?.let { slide(it, emptyMap()) }
        shown = null
    }

    private fun slide(cell: CellLayout, moves: Map<Int, Int>) {
        for (v in children(cell)) {
            val x = params(v).x
            val to = moves[x] ?: x
            val by =
                if (cell.transposed) ((to - x) * cell.cellW).toFloat()
                else (cell.spanLeft(to, 1) - cell.spanLeft(x, 1)).toFloat()
            v
                .animate()
                .translationX(if (cell.transposed) 0f else by)
                .translationY(if (cell.transposed) by else 0f)
                .setDuration(Motion.ms(180L))
                .start()
        }
    }

    private fun children(cell: CellLayout): List<View> = (0 until cell.childCount).map(cell::getChildAt)

    private fun params(v: View) = v.layoutParams as CellLayout.CellParams
}
