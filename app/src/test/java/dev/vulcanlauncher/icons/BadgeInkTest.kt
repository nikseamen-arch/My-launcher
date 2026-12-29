package dev.vulcanlauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgeInkTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFE53935.toInt()

    @Test
    fun aChosenColourStaysOnEveryBadge() {
        for (fill in listOf(red, white, black)) {
            assertEquals(white, badgeInk("white", fill))
            assertEquals(black, badgeInk("black", fill))
        }
    }

    @Test
    fun autoTakesTheOneThatReadsBetter() {
        assertEquals(black, badgeInk("auto", red))
        assertEquals(black, badgeInk("auto", white))
        assertEquals(white, badgeInk("auto", black))
    }
}
