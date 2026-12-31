package dev.vulcanlauncher.home

import android.view.View
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.model.PageLayout
import dev.vulcanlauncher.model.isDock
import dev.vulcanlauncher.ui.snackbar

/**
 * What can be open over home. Panels (all but [MENU]) take one slot, a menu its own slot above them, so a folder's ⋮
 * menu opens over its folder. [darkScrim]: it sits on a dark scrim, which keeps light status bar icons over it.
 */
enum class OverlayKind(val darkScrim: Boolean = false) {
    FOLDER,
    OVERVIEW(darkScrim = true),
    RESIZE,
    NOW,
    SLIDE_PANEL,
    MENU,
}

/**
 * One thing open over home: its [view] in the root, and its one way to close ([close]): [exit] plays its exit animation
 * (null: it just goes), then [closed] runs. [refresh] shows home's data again after it changed (see refreshOverlay);
 * false means what it showed is gone, and it closes. Opened and closed only through [OverlayHost].
 */
class Overlay(
    val kind: OverlayKind,
    val view: View,
    private val exit: ((done: () -> Unit) -> Unit)? = null,
    val refresh: (() -> Boolean)? = null,
    val coversTop: Boolean = true,
    val closed: () -> Unit = {},
) {
    internal var host: OverlayHost? = null

    fun close(animate: Boolean = true) {
        host?.close(this, animate)
    }

    /** Back inside it closes it, with its exit animation. */
    fun onBack() = close()

    internal fun playExit(done: () -> Unit) =
        exit?.let {
            it(done)
            true
        } ?: false
}

/** Home's open panel and menu: the only code that sets or clears them. */
class OverlayHost(private val a: MainActivity) {
    var panel: Overlay? = null
        private set

    var menu: Overlay? = null
        private set

    /** Opens [o], closing the panel (or menu) it replaces. */
    fun show(o: Overlay) {
        // The resize handles go under a widget's open menu; anything else replaces what's open.
        var at = -1
        if (o.kind == OverlayKind.MENU) close(menu)
        else if (o.kind == OverlayKind.RESIZE && menu != null && panel == null) at = a.root.indexOfChild(menu!!.view)
        else {
            close(menu, animate = false)
            close(panel)
        }
        a.root.addView(o.view, at)
        o.host = this
        if (o.kind == OverlayKind.MENU) menu = o else panel = o
        a.chrome.reconcile()
    }

    /** [animate] false: it goes at once (a reopen in place, a rebuild, its view already removed). */
    fun close(o: Overlay?, animate: Boolean = true) {
        when {
            o == null -> return
            o === panel -> {
                panel = null
                close(menu, animate = false)
            }
            o === menu -> menu = null
            else -> return // closed already
        }
        // Cleared first, so the root's onViewRemoved doesn't close it a second time.
        a.root.removeView(o.view)
        // An exit animation plays in the root's overlay layer: drawn, but already gone for touch, drags and Back.
        if (animate) {
            a.root.overlay.add(o.view)
            if (!o.playExit { a.root.overlay.remove(o.view) }) a.root.overlay.remove(o.view)
        }
        o.closed()
        a.chrome.reconcile()
    }

    /** Everything open, without animation: home is about to be built again. */
    fun closeAll() {
        close(menu, animate = false)
        close(panel, animate = false)
    }

    /**
     * The root lost [v]: an overlay whose view it was is closed, so the state never says open for a view that's gone.
     */
    fun removed(v: View) {
        listOfNotNull(menu, panel).firstOrNull { it.view === v }?.let { close(it, animate = false) }
    }
}

fun MainActivity.showOverlay(o: Overlay) = overlays.show(o)

/** Closes the open panel (not a menu over it). */
fun MainActivity.closeOverlay(animate: Boolean = true) = overlays.close(overlay, animate)

/**
 * Home's data changed (items, apps, labels, icons): the open panel shows it again, or closes when what it showed is
 * gone. The one call after a change; render() and the app callbacks make it.
 */
fun MainActivity.refreshOverlay() {
    overlay?.let { o -> if (o.refresh?.invoke() == false) o.close() }
}

/** "Item removed · Undo" for 2.5 seconds, just above the navigation bar; [finalize] runs if it wasn't undone. */
// Finalize is skipped if the activity is destroyed within the 2.5 s; the next start frees that widget ID
// (MainActivity.onCreate).
fun MainActivity.showUndo(item: Item, index: Int, previousOverlaps: Set<Item>, finalize: () -> Unit) {
    val inner = store.inner
    if (!looks.on("undoBar")) {
        finalize()
        return
    }
    val ids = item.widgetIds
    widgetFlow.undoWidgetIds += ids
    snackbar(
        getString(R.string.item_removed),
        onTimeout = {
            widgetFlow.undoWidgetIds -= ids
            finalize()
        },
    ) {
        widgetFlow.undoWidgetIds -= ids
        // A fold or a rebuild must not put an item from the other screen on this one.
        if (store.inner != inner) {
            finalize()
            toast(R.string.undo_too_late)
            return@snackbar
        }
        var restored = false
        editLayout { layout ->
            val next =
                undoRemovalAt(
                    layout,
                    item,
                    index,
                    looks.cols * sub,
                    looks.rows * sub,
                    looks.dockCols,
                    looks.dockPages,
                    looks.on("widgetOverlap"),
                    packedDock = inner,
                    previousOverlaps = previousOverlaps,
                )
            if (next != null) restored = true
            next ?: layout
        }
        // Only relocate if its page really disappeared or a new item blocks the original position.
        if (!restored) {
            // A dock item counts whole dock columns: on home it takes sub-cells.
            val (w, h) = dropSpan(item, toDock = false, sub, looks.cols * sub, looks.rows * sub)
            if (!addItem(if (isDock(item.page)) item.copy(w = w, h = h) else item, quiet = true)) {
                finalize()
                toast(R.string.no_room)
            }
        }
    }
}

/** The removed item keeps its fine offsets, stack and drawing order, including intentional overlap. */
internal fun undoRemovalAt(
    layout: PageLayout,
    item: Item,
    index: Int,
    cols: Int,
    rows: Int,
    dockCols: Int,
    dockPages: Int,
    overlapOk: Boolean,
    packedDock: Boolean = false,
    previousOverlaps: Set<Item> = emptySet(),
): PageLayout? {
    val fits =
        if (isDock(item.page))
            dev.vulcanlauncher.model.dockIndex(item.page) < dockPages &&
                item.x >= 0 && item.x + item.w <= dockCols && item.y == 0
        else
            item.page in 0 until layout.pages && item.x >= 0 && item.y >= 0 &&
                item.x + item.w <= cols && item.y + item.h <= rows
    if (!fits) return null
    if (item in layout.items) return layout
    if (packedDock && isDock(item.page)) {
        // Removing an item on the inner screen packs the dock. Reinsert at its old column boundary,
        // shifting the following entries as whole items; never spill or displace another dock page.
        val row = layout.items.withIndex().filter { it.value.page == item.page }.sortedBy { it.value.x }
        if (row.sumOf { it.value.w } + item.w > dockCols) return null
        val before = row.takeWhile { it.value.x + it.value.w <= item.x }
        val restored = item.copy(x = before.sumOf { it.value.w })
        val shifted = layout.items.toMutableList()
        var x = 0
        for ((rank, entry) in row.withIndex()) {
            if (rank == before.size) x += item.w
            shifted[entry.index] = entry.value.copy(x = x)
            x += entry.value.w
        }
        shifted.add(index.coerceIn(0, shifted.size), restored)
        return layout.copy(items = shifted)
    }
    if (!(overlapOk && item.isBlock) &&
        layout.items.any { it.page == item.page && it !in previousOverlaps && dev.vulcanlauncher.model.clash(item, it) }
    ) return null
    return layout.copy(items = layout.items.toMutableList().apply { add(index.coerceIn(0, size), item) })
}

/** "[message] · Undo" after a widget was moved or resized: puts home back as it was [before]. */
fun MainActivity.showChangeUndo(message: Int, before: PageLayout) {
    val after = pageLayout
    if (!looks.on("undoBar") || after == before) return
    snackbar(getString(message)) {
        // Something else changed home since (an app installed, the phone unfolded): that must not be undone with it.
        if (pageLayout != after) return@snackbar toast(R.string.undo_too_late)
        editLayout { before }
    }
}
