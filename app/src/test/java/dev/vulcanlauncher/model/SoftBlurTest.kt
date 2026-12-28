package dev.vulcanlauncher.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftBlurTest {
    @Test
    fun aPlainPictureStaysAsItIs() {
        val plain = IntArray(12 * 7) { 0xFF204060.toInt() }
        assertArrayEquals(plain, softBlur(plain, 12, 7, 3))
        assertArrayEquals(plain, softBlur(plain, 12, 7, 0))
    }

    @Test
    fun aSpotSpreadsEvenlyRoundIt() {
        val w = 31
        val h = 41
        val spot = IntArray(w * h) { 0xFF000000.toInt() }
        for (y in 17..23) for (x in 12..18) spot[y * w + x] = 0xFFFFFFFF.toInt()
        val out = softBlur(spot, w, h, 2)
        fun at(x: Int, y: Int) = out[y * w + x] and 255
        assertTrue(at(15, 20) in 100..254)
        assertTrue(at(15, 20) > at(15, 25) && at(15, 25) > at(15, 27))
        for (d in 1..8) {
            assertEquals(at(15 - d, 20).toFloat(), at(15 + d, 20).toFloat(), 1f)
            assertEquals(at(15, 20 - d).toFloat(), at(15 + d, 20).toFloat(), 2f)
        }
        assertEquals(0, at(0, 0))
        assertTrue(out.all { it ushr 24 == 255 })
    }
}
