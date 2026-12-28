package dev.vulcanlauncher.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How a paused space's apps draw (#336, #337): a paused (or suspended) app greys out.
 */
class GreyedFaceTest {
    @Test
    fun aPausedSpaceGreysOut() {
        assertTrue(iconGreyed(SpaceState.OFF, suspended = false))
        assertFalse(iconGreyed(SpaceState.ON, suspended = false))
        // A space switching on, its storage not open yet, is not paused: its apps draw as usual, not greyed.
        assertFalse(iconGreyed(SpaceState.CHANGING, suspended = false))
    }

    @Test
    fun aSuspendedAppGreysOutInAnyState() {
        assertTrue(iconGreyed(SpaceState.ON, suspended = true))
        assertTrue(iconGreyed(SpaceState.CHANGING, suspended = true))
        assertTrue(iconGreyed(SpaceState.OFF, suspended = true))
    }
}
