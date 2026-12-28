package dev.vulcanlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionTest {
    @Test
    fun durationsFollowTheEffectsLevel() {
        assertEquals(240L, motionMs("full", 240))
        assertEquals(180L, motionMs("saver", 240))
        assertEquals(1L, motionMs("off", 240))
    }

    @Test
    fun savingLightensTheGlass() {
        val full = glassStyle("smoked") { "theme" }!!
        val saver = glassStyle("smoked") { if (it == "effects") "saver" else "theme" }!!
        assertEquals(full.blur / 2, saver.blur)
        assertEquals(0, saver.gloss)
    }
}
