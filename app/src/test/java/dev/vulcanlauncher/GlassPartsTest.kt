package dev.vulcanlauncher

import dev.vulcanlauncher.model.glassParts
import dev.vulcanlauncher.model.glassPartsText
import dev.vulcanlauncher.model.glassPartsValid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassPartsTest {
    @Test
    fun readsAndWritesElements() {
        val value = "dock.glassAlpha=40,news.glassBlur=20"
        assertEquals(mapOf("dock.glassAlpha" to 40, "news.glassBlur" to 20), glassParts(value))
        assertEquals(value, glassPartsText(glassParts(value)))
        assertEquals("theme", glassPartsText(emptyMap()))
        assertTrue(glassPartsValid(value) && glassPartsValid("theme"))
        assertTrue(!glassPartsValid("drawer.glassShadow=5") && !glassPartsValid("junk"))
    }
}
