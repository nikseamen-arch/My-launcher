package dev.vulcanlauncher.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossfadeTest {
    @Test
    fun glassIsNotFaded() {
        assertTrue(seeThrough(IntArray(64) { 153 }))
        assertTrue(seeThrough(IntArray(64) { if (it < 13) 210 else 0 }))
    }

    @Test
    fun solidAndEmptyWidgetsFade() {
        assertFalse(seeThrough(IntArray(64) { 255 }))
        assertFalse(seeThrough(IntArray(64)))
        // The soft edges of a solid card.
        assertFalse(seeThrough(IntArray(64) { if (it < 8) 100 else 255 }))
    }
}
