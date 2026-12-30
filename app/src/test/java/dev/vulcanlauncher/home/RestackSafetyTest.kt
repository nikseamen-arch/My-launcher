package dev.vulcanlauncher.home

import dev.vulcanlauncher.model.Item
import org.junit.Assert.assertEquals
import org.junit.Test

class RestackSafetyTest {
    private val app = Item(0, 0, 0, pkg = "app")
    private val widget = Item(0, 1, 0, widgetId = 42)

    @Test
    fun staleWidgetKeepsAllItems() {
        val list = mutableListOf(app, widget)
        val gone = widget.copy(widgetId = 43)
        restackInPlace(list, gone, front = true)
        assertEquals(listOf(app, widget), list)
        restackInPlace(list, gone, front = false)
        assertEquals(listOf(app, widget), list)
    }

    @Test
    fun existingWidgetMovesInBothDirections() {
        val list = mutableListOf(widget, app)
        restackInPlace(list, widget, front = true)
        assertEquals(listOf(app, widget), list)
        restackInPlace(list, widget, front = false)
        assertEquals(listOf(widget, app), list)
    }
}
