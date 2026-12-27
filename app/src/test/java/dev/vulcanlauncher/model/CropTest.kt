package dev.vulcanlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropTest {
    private val pw = 3000
    private val ph = 2000
    private val w = 1080
    private val h = 2520

    private fun covers(c: Crop) {
        val at = place(c, pw, ph, w, h)
        assertTrue("$c", at.x <= 0.01f && at.y <= 0.01f)
        assertTrue("$c", at.x + pw * at.scale >= w - 0.1f && at.y + ph * at.scale >= h - 0.1f)
    }

    @Test
    fun thePhotoAlwaysFillsTheScreen() {
        for (z in listOf(1f, 2.5f, MAX_ZOOM)) for (x in listOf(0f, 0.5f, 1f)) for (y in listOf(0f, 1f)) covers(Crop(z, x, y))
        val at = place(Crop(), pw, ph, w, h)
        assertEquals(1.26f, at.scale, 0.001f)
        assertEquals((1080 - 3780) / 2f, at.x, 0.1f)
    }

    @Test
    fun aDragMovesItUnderTheFinger() {
        val c = moved(Crop(), 100f, 0f, 1f, 0f, 0f, pw, ph, w, h)
        assertEquals(place(Crop(), pw, ph, w, h).x + 100f, place(c, pw, ph, w, h).x, 0.5f)
        // Past the edge it stops, and the way back starts at once.
        val edge = moved(Crop(), 9000f, 0f, 1f, 0f, 0f, pw, ph, w, h)
        assertEquals(0f, place(edge, pw, ph, w, h).x, 0.5f)
        assertEquals(-50f, place(moved(edge, -50f, 0f, 1f, 0f, 0f, pw, ph, w, h), pw, ph, w, h).x, 0.5f)
    }

    @Test
    fun aPinchKeepsThePointBetweenTheFingers() {
        val was = place(Crop(), pw, ph, w, h)
        val now = place(moved(Crop(), 0f, 0f, 2f, 400f, 900f, pw, ph, w, h), pw, ph, w, h)
        assertEquals((400f - was.x) / was.scale, (400f - now.x) / now.scale, 0.5f)
        assertEquals((900f - was.y) / was.scale, (900f - now.y) / now.scale, 0.5f)
        assertEquals(MAX_ZOOM, moved(Crop(), 0f, 0f, 99f, 0f, 0f, pw, ph, w, h).zoom, 0f)
        assertEquals(1f, moved(Crop(), 0f, 0f, 0.1f, 0f, 0f, pw, ph, w, h).zoom, 0f)
    }

    @Test
    fun itIsStoredAsText() {
        val c = Crop(1.5f, 0.25f, 0.75f)
        assertEquals(c, Crop.of(c.toString()))
        for (bad in listOf(null, "", "1,2", "NaN,0,0", "a,b,c")) assertEquals(Crop(), Crop.of(bad))
        assertEquals(Crop(MAX_ZOOM, 1f, 0f), Crop.of("99,7,-3"))
    }
}
