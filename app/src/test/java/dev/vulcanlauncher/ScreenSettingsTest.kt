package dev.vulcanlauncher

import dev.vulcanlauncher.model.LOOKS_BY_KEY
import dev.vulcanlauncher.model.PER_SCREEN
import dev.vulcanlauncher.model.screenKey
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenSettingsTest {
    @Test
    fun unfoldedScreenKeepsItsOwnDock() {
        assertEquals("inner.dockCols", screenKey(true, "dockCols"))
        assertEquals("dockCols", screenKey(false, "dockCols"))
        assertEquals("foldLayout", screenKey(true, "foldLayout"))
        assertEquals(emptyList<String>(), PER_SCREEN.filter { it !in LOOKS_BY_KEY })
    }
}
