package dev.vulcanlauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassIconTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFEA4335.toInt()
    private val green = 0xFF25D366.toInt()
    private val frost = 0xF2F3F7
    private val smoked = 0x393B42

    private fun logo(c: Int) = IntArray(16) { c }

    @Test
    fun readableLogos() {
        assertTrue(readsOnGlass(logo(red), frost))
        assertTrue(readsOnGlass(logo(white), smoked))
        assertFalse(readsOnGlass(logo(white), frost))
        assertFalse(readsOnGlass(IntArray(16), frost))
    }

    @Test
    fun backingKeepsColouredAndNeededPlates() {
        assertEquals(frost, backingColor(white, logo(red), frost))
        assertEquals(green, backingColor(green, logo(white), frost))
        assertEquals(black, backingColor(black, logo(white), frost))
        assertEquals(smoked, backingColor(black, logo(white), smoked))
        assertEquals(smoked, backingColor(null, logo(white), smoked))
    }

    @Test
    fun aFilledSquareIsItsOwnPlate() {
        val filled = IntArray(100) { if (it < 75) black else 0 }
        val logoOnly = IntArray(100) { if (it < 35) white else 0 }
        assertTrue(isPlate(filled))
        assertFalse(isPlate(logoOnly))
        assertFalse(isPlate(IntArray(0)))
    }
}
