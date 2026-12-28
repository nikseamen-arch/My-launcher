package dev.vulcanlauncher.model

import dev.vulcanlauncher.home.edgeStop
import dev.vulcanlauncher.home.fitItems
import dev.vulcanlauncher.home.scaleItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeSizeTest {
    private fun widget(x: Int, y: Int, w: Int, h: Int, id: Int = 7, page: Int = 0) =
        Item(page, x, y, w, h, widgetId = id)

    /** Where [i] is on the page, in thousandths of it. */
    private fun share(i: Item): List<Int> {
        val f = i.free!!
        val at = i.fine
        fun part(v: Int, n: Int) = Math.round(v / (n * FINE / 1000.0)).toInt()
        return listOf(part(at.l, f.cols), part(at.t, f.rows), part(at.r, f.cols), part(at.b, f.rows))
    }

    @Test
    fun aWidgetKeepsItsSizeOnAnyGrid() {
        val clock = widget(0, 0, 5, 2).onGrid(5, 6)
        val was = share(clock)
        val more = clock.onGrid(5, 8)
        assertEquals(was, share(more))
        // Two of six rows are 2.67 of eight: three cells taken, the last one in part.
        assertEquals(3, more.h)
        assertEquals(was, share(more.onGrid(4, 5).onGrid(7, 12)))
        assertEquals(clock, more.onGrid(5, 6))
    }

    @Test
    fun widgetsThatMetStillMeet() {
        val top = widget(0, 0, 5, 2).onGrid(5, 6)
        val under = widget(0, 2, 3, 1, id = 8).onGrid(5, 6)
        val (a, b) = onGrid(listOf(top, under), 5, 8)
        assertEquals(2, b.y) // the row the first one ends in
        assertFalse(clash(a, b))
        val fitted = fitItems(listOf(a, b), 1, 5, 8, 5, overlapOk = false)
        assertEquals(setOf(a, b), fitted.toSet())
    }

    @Test
    fun anIconGetsOutFromUnderAWidget() {
        val clock = widget(0, 0, 5, 2).onGrid(5, 6)
        val icon = Item(0, 0, 2, pkg = "a", cls = "A")
        for (overlap in listOf(true, false)) {
            val out = fitItems(onGrid(listOf(clock, icon), 5, 8), 1, 5, 8, 5, overlapOk = overlap)
            val (w, i) = out.partition { it.isWidget }
            assertFalse(clash(w[0], i[0]))
            assertTrue(i[0].y < 8)
        }
    }

    @Test
    fun aSmallReachLeavesTheCellToAnIcon() {
        val w = widget(0, 0, 2, 2).placed(Fine(0, 0, 2 * FINE + REACH, 2 * FINE), 5, 6)
        assertEquals(2, w.w)
        assertFalse(clash(w, Item(0, 2, 0, pkg = "a")))
        assertEquals(3, widget(0, 0, 2, 2).placed(Fine(0, 0, 2 * FINE + 2 * REACH, 2 * FINE), 5, 6).w)
    }

    @Test
    fun onlyHomeWidgetsHaveASize() {
        assertNull(Item(0, 0, 0, pkg = "a").onGrid(5, 6).free)
        assertNull(widget(0, 0, 2, 1, page = -1).copy(free = Free(5, 6)).onGrid(5, 6).free)
        assertNull(widget(4, 0, 3, 1).onGrid(5, 6).free) // past the edge: fitItems first
    }

    @Test
    fun theSubgridChangesNoSize() {
        val w = widget(0, 0, 5, 2).onGrid(5, 6).onGrid(5, 8)
        val fine = scaleItems(listOf(w), 2)[0]
        assertEquals(share(w), share(fine))
        assertEquals(w, scaleItems(listOf(fine), -2)[0])
    }

    @Test
    fun theSizeIsStored() {
        val w = widget(0, 0, 5, 2).onGrid(5, 6).onGrid(5, 8)
        assertEquals(w, itemsFromJson(itemsToJson(listOf(w)))[0])
        assertNull(wellFormed(w.copy(free = w.free!!.copy(b = 9 * FINE)))!!.free)
        assertNull(wellFormed(w.copy(free = w.free!!.copy(cols = 0)))!!.free)
    }

    @Test
    fun theUnfoldedScreenStartsInTheSameCells() {
        val w = widget(0, 0, 5, 2).onGrid(5, 6)
        assertEquals(listOf(0, 0, 5, 2), besideFolded(listOf(w))[0].onGrid(10, 6).let { listOf(it.x, it.y, it.w, it.h) })
    }

    @Test
    fun aDraggedEdgeCatchesAndStops() {
        val lines = listOf(100f, 200f)
        assertEquals(150f, edgeStop(150f, 90f, true, emptyList(), lines, 8f))
        assertEquals(200f, edgeStop(195f, 90f, true, emptyList(), lines, 8f))
        assertEquals(170f, edgeStop(195f, 90f, true, listOf(170f), lines, 8f))
        assertEquals(120f, edgeStop(40f, 300f, false, listOf(120f), lines, 8f))
        // What it already covers doesn't hold it.
        assertEquals(150f, edgeStop(150f, 90f, true, listOf(60f), lines, 8f))
    }

    private val clock = PageBox(0f, 0f, 1000f, 616f)

    private fun drop(x: Float, y: Float, w: Float = 600f, h: Float = 250f, overlapOk: Boolean = false) =
        looseSpot(PageBox(x, y, x + w, y + h), 1000f, 2000f, listOf(clock), 18f, overlapOk)?.let { it.l to it.t }

    @Test
    fun aWidgetLandsWhereItIsLetGo() {
        assertEquals(133f to 911f, drop(133f, 911f))
        // Close to the widget above, right under it, with no gap whatever the rows.
        assertEquals(0f to 616f, drop(7f, 630f))
        assertEquals(0f to 616f, drop(7f, 605f))
        // Let go over it, beside it; past the page's edge, whole on the page.
        assertEquals(200f to 616f, drop(200f, 500f))
        assertEquals(400f to 1750f, drop(900f, 1900f))
        assertEquals(200f to 500f, drop(200f, 500f, overlapOk = true))
        assertNull(drop(0f, 0f, w = 1000f, h = 1500f))
    }

    @Test
    fun iconsMakeRoomForAWidget() {
        val w = widget(0, 0, 5, 1).placed(Fine(0, 15_000, 5 * FINE, 25_000), 5, 6)
        val under = Item(0, 2, 2, pkg = "a")
        val far = Item(0, 0, 5, pkg = "b")
        val out = clearedFor(w, listOf(under, far), 5, 6, 1)!!
        assertEquals(far, out[1])
        assertEquals(2 to 3, out[0].let { it.x to it.y })
        assertNull(clearedFor(widget(0, 0, 5, 6).onGrid(5, 6), listOf(under), 5, 6, 1))
    }

    @Test
    fun widgetsOfAboutOneSizeStack() {
        assertTrue(Fine(0, 0, 100_00, 200_00).sameSize(Fine(500, 0, 11_000, 21_000)))
        assertFalse(Fine(0, 0, 10_000, 20_000).sameSize(Fine(0, 0, 10_000, 25_000)))
    }
}
