package dev.vulcanlauncher.home

import dev.vulcanlauncher.settings.Shown
import dev.vulcanlauncher.settings.shownPhoto
import org.junit.Assert.assertEquals
import org.junit.Test

class NearestHandleTest {
    @Test
    fun aSmallWidgetIsResizedByTheHandleUnderTheFinger() {
        // 40 wide and high: every handle is within reach of every other.
        val handles = listOf(0 to (0f to 20f), 1 to (20f to 0f), 2 to (40f to 20f), 3 to (20f to 40f))
        assertEquals(2, nearestHandle(handles, 38f, 21f, 32f))
        assertEquals(3, nearestHandle(handles, 20f, 44f, 32f))
        assertEquals(0, nearestHandle(handles, -5f, 20f, 32f))
        assertEquals(null, nearestHandle(handles, 100f, 100f, 32f))
    }

    @Test
    fun aScreenShowsItsOwnPhoto() {
        assertEquals(Shown.HERE, shownPhoto(here = 7, there = 8, now = 7, apart = true))
        // The number is common to both screens, the photos are not.
        assertEquals(Shown.HERE, shownPhoto(here = 7, there = 8, now = 8, apart = true))
        // One wallpaper for both screens, or only the other's was set from here.
        assertEquals(Shown.THERE, shownPhoto(here = 7, there = 8, now = 8, apart = false))
        assertEquals(Shown.THERE, shownPhoto(here = null, there = 8, now = 8, apart = true))
        // Another app's wallpaper.
        assertEquals(Shown.NONE, shownPhoto(here = 7, there = 8, now = 9, apart = true))
        assertEquals(Shown.NONE, shownPhoto(here = null, there = null, now = 9, apart = true))
    }
}
