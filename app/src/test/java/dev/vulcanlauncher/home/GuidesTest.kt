package dev.vulcanlauncher.home

import dev.vulcanlauncher.model.Guide
import dev.vulcanlauncher.model.PageBox
import dev.vulcanlauncher.model.alignGuides
import org.junit.Assert.assertEquals
import org.junit.Test

class GuidesTest {
    private val clock = PageBox(40f, 100f, 900f, 400f)

    private fun guides(box: PageBox) = alignGuides(box, 1080f, 2000f, listOf(clock), 4f)

    @Test
    fun edgesThatMeetANeighboursShowALine() {
        // Its left edge with the clock's left one, its top with the clock's bottom.
        assertEquals(
            listOf(Guide(true, 40f, false), Guide(false, 400f, false)),
            guides(PageBox(42f, 400f, 500f, 700f)),
        )
        assertEquals(emptyList<Guide>(), guides(PageBox(60f, 500f, 500f, 700f)))
    }

    @Test
    fun theMiddleOfThePageHasALineOfItsOwn() {
        assertEquals(listOf(Guide(true, 540f, true)), guides(PageBox(341f, 500f, 741f, 700f)))
        assertEquals(listOf(Guide(false, 1000f, true)), guides(PageBox(60f, 900f, 500f, 1100f)))
    }

    @Test
    fun marksStandWhereTheyArePlaced() {
        // 60 px of marks in 1000, 16 dp from the edge at a density of 2.
        assertEquals(0f, indicatorShift(1000f, 60f, "center", 2f), 0f)
        assertEquals(-438f, indicatorShift(1000f, 60f, "left", 2f), 0f)
        assertEquals(438f, indicatorShift(1000f, 60f, "right", 2f), 0f)
        // No room to move: they stay in the middle.
        assertEquals(0f, indicatorShift(100f, 90f, "left", 2f), 0f)
    }
}
