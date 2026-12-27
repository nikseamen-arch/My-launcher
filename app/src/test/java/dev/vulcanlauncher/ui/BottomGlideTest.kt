package dev.vulcanlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BottomGlideTest {
    private fun BottomGlide.steps(vararg to: Int) = to.map {
        progress(it)
        bottom
    }

    @Test
    fun theBarWaitsForTheKeyboard() {
        val g = BottomGlide()
        g.insets(60)
        g.prepare()
        g.insets(900) // where it will end: not yet
        assertEquals(60, g.bottom)
        assertEquals(listOf(60, 300, 900), g.steps(60, 300, 900))
        g.end()
        assertEquals(900, g.bottom)
    }

    @Test
    fun aKeyboardThatStartsAnewMeetsTheBar() {
        val g = BottomGlide()
        g.insets(60)
        g.prepare()
        g.insets(900)
        g.steps(60, 200)
        g.prepare()
        g.end()
        g.insets(900)
        // No jump to the end, and none back to the bottom.
        assertEquals(listOf(200, 200, 400), g.steps(60, 150, 400))
        g.end()
        assertEquals(900, g.bottom)
    }

    @Test
    fun itLeavesWithTheKeyboard() {
        val g = BottomGlide()
        g.insets(900)
        g.prepare()
        g.insets(60)
        assertEquals(900, g.bottom)
        assertEquals(listOf(900, 500, 60), g.steps(900, 500, 60))
        g.end()
        assertEquals(60, g.bottom)
    }

    @Test
    fun withoutAGlideTheInsetsCount() {
        val g = BottomGlide()
        g.insets(900)
        assertEquals(900, g.bottom)
        g.prepare()
        g.insets(60)
        g.stop()
        assertEquals(60, g.bottom)
    }
}
