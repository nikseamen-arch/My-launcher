package dev.vulcanlauncher.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidePickerLimitTest {
    @Test
    fun rejectedTickPreservesAllPreviouslySelectedKeys() {
        val chosen = (1..27).map { "app$it" }.toMutableSet()
        val before = chosen.toSet()
        assertFalse(pickerToggle(chosen, "new", 27))
        assertEquals(before, chosen)
        assertTrue(pickerToggle(chosen, "app10", 27))
        assertTrue(pickerToggle(chosen, "new", 27))
        assertEquals(27, chosen.size)
        assertFalse("app10" in chosen)
        assertTrue("new" in chosen)
    }

    @Test
    fun unavailableKeysArePreservedAndOtherPickersHaveNoLimit() {
        val chosen = mutableSetOf("unavailable")
        assertFalse(pickerToggle(chosen, "new", 1))
        assertEquals(listOf("unavailable"), pickerResult(emptyList(), chosen))
        for (i in 0..35) assertTrue(pickerToggle(chosen, "app$i"))
        assertEquals(37, chosen.size)
        assertTrue(pickerToggle(chosen, "app0"))
        assertFalse("app0" in chosen)
    }
}
