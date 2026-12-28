package dev.vulcanlauncher

import dev.vulcanlauncher.home.shiftsForInsert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DockInsertTest {
    @Test
    fun iconsStepTowardsTheNearestFreeCell() {
        // five icons in a dock of seven: the new one goes second
        assertEquals(mapOf(1 to 2, 2 to 3, 3 to 4, 4 to 5), shiftsForInsert(setOf(0, 1, 2, 3, 4), 7, 1))
        // the first icon dragged to the fourth place: the ones before it step back
        assertEquals(mapOf(1 to 0, 2 to 1, 3 to 2), shiftsForInsert(setOf(1, 2, 3, 4), 5, 3))
        assertEquals(emptyMap<Int, Int>(), shiftsForInsert(setOf(0, 1), 5, 3))
        assertNull(shiftsForInsert(setOf(0, 1, 2), 3, 1))
    }
}
