package dev.vulcanlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldTest {
    @Test
    fun onlyAnUnfoldedFoldableWithTheSettingOnTakesTheSecondLayout() {
        assertTrue(useInnerLayout(true, true, 700))
        assertFalse(useInnerLayout(false, true, 700))
        assertFalse(useInnerLayout(true, false, 800)) // a tablet
        assertFalse(useInnerLayout(true, true, 411)) // folded
    }

    @Test
    fun theUnfoldedGridIsTwoFoldedOnes() {
        assertEquals(10, innerCols(5))
        assertEquals(16, innerCols(8))
        // What the grid sheet shows on each screen for the number it saves.
        assertEquals(10, shownCols(inner = true, stored = 5))
        assertEquals(5, shownCols(inner = false, stored = 5))
    }

    @Test
    fun theUnfoldedDockClosesItsGaps() {
        val items = listOf(Item(-1, 4, 0, pkg = "b"), Item(-1, 1, 0, pkg = "a"), Item(0, 3, 2, pkg = "home"))
        assertEquals(listOf(1, 0, 3), packDock(items).map { it.x })
    }

    @Test
    fun theSecondLayoutSitsBesideTheFirst() {
        val inner = asInner(layoutFile(emptyList(), 1, 2, 1))
        assertEquals("2", inner["innerPages"])
        assertEquals(layoutFile(emptyList(), 1, 2, 1), innerOf(inner + ("items" to "other")))
        assertTrue(innerOf(mapOf("items" to "[]")).isEmpty())
    }
}
