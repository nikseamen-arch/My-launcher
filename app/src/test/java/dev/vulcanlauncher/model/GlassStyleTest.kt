package dev.vulcanlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlassStyleTest {
    @Test
    fun ownValuesReplaceTheThemes() {
        assertNull(glassStyle("off") { "theme" })
        assertEquals(GLASS_THEMES["smoked"], glassStyle("smoked") { "theme" })
        val own = glassStyle("frost") { if (it == "glassAlpha") "40" else if (it == "glassEdgeWidth") "20" else "theme" }
        assertEquals(60, own?.opacity)
        assertEquals(2f, own?.edgeWidth)
        assertEquals(36, own?.blur)
    }
}
