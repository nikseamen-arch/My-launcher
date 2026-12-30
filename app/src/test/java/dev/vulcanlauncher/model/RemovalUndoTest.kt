package dev.vulcanlauncher.model

import dev.vulcanlauncher.home.undoRemovalAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemovalUndoTest {
    private val first = Item(0, 0, 0, pkg = "first")
    private val widget = Item(1, 2, 1, 2, 2, widgetId = 7, free = Free(6, 6, 100, 120, 80, 60))
    private val last = Item(1, 5, 5, pkg = "last")
    private val layout = PageLayout(listOf(first, last), 2, 0)

    @Test
    fun undoRestoresExactWidgetAndDrawingOrder() {
        val restored = undoRemovalAt(layout, widget, 1, 6, 6, 5, 1, false)
        assertEquals(layout.copy(items = listOf(first, widget, last)), restored)
    }

    @Test
    fun intentionalOverlapKeepsOriginalLayer() {
        val overlapping = layout.copy(items = listOf(first, widget.copy(widgetId = 8), last))
        assertEquals(listOf(first, widget, widget.copy(widgetId = 8), last),
            undoRemovalAt(overlapping, widget, 1, 6, 6, 5, 1, true)?.items)
        assertNull(undoRemovalAt(overlapping, widget, 1, 6, 6, 5, 1, false))
    }

    @Test
    fun unavailablePageOrGridDoesNotRestoreAtInvalidCoordinates() {
        assertNull(undoRemovalAt(layout.copy(pages = 1), widget, 1, 6, 6, 5, 1, false))
        assertNull(undoRemovalAt(layout, widget, 1, 3, 6, 5, 1, false))
    }

    @Test
    fun repeatedUndoDoesNotDuplicateWidget() {
        val restored = layout.copy(items = listOf(first, widget, last))
        assertEquals(restored, undoRemovalAt(restored, widget, 1, 6, 6, 5, 1, false))
    }
}
