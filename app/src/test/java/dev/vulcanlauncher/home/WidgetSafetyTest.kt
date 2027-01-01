package dev.vulcanlauncher.home

import dev.vulcanlauncher.icons.photoTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSafetyTest {
    @Test
    fun aWidgetStaysWhileTheHostOwnsIt() {
        // Its provider can't be read (an update, a paused profile): the host's list decides.
        assertTrue(ownedWidget(7, setOf(7), { false }) { error("the list was given") })
        assertTrue(ownedWidget(7, null, { false }) { setOf(7) })
        assertFalse(ownedWidget(7, setOf(8), { true }) { null })
        assertFalse(ownedWidget(7, null, { false }) { setOf(8) })
        // A list that can't be read never means gone.
        assertTrue(ownedWidget(7, null, { false }) { null })
        // A known provider is enough, without asking for the list.
        assertTrue(ownedWidget(7, null, { true }) { error("not asked") })
        assertFalse(ownedWidget(0, setOf(0), { true }) { setOf(0) })
        assertFalse(ownedWidget(-1, null, { true }) { null })
    }

    @Test
    fun onlyAWidgetsOwnFaultsAreCaught() {
        assertTrue(widgetFault(NullPointerException()))
        assertTrue(widgetFault(StackOverflowError()))
        assertTrue(widgetFault(OutOfMemoryError()))
        assertFalse(widgetFault(NoSuchMethodError()))
        assertFalse(widgetFault(InterruptedException()))
    }

    @Test
    fun aPhotoIconIsTurnedUpright() {
        assertEquals(0 to false, photoTurn(1))
        assertEquals(90 to false, photoTurn(6))
        assertEquals(180 to false, photoTurn(3))
        assertEquals(270 to false, photoTurn(8))
        assertEquals(0 to true, photoTurn(2))
        // No note, or one that isn't EXIF's: as it is.
        assertEquals(0 to false, photoTurn(0))
        assertEquals(0 to false, photoTurn(99))
    }
}
