package dev.vulcanlauncher

import dev.vulcanlauncher.model.Fx
import dev.vulcanlauncher.model.fxAlpha
import dev.vulcanlauncher.model.fxFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherEffectsTest {
    @Test
    fun codes() {
        assertEquals(setOf(Fx.SUN), fxFor(0, true))
        assertEquals(setOf(Fx.NIGHT), fxFor(0, false))
        assertEquals(setOf(Fx.RAIN, Fx.DROPS), fxFor(63, true))
        assertEquals(emptySet<Fx>(), fxFor(-1, true))
    }

    @Test
    fun fadesInAndOut() {
        assertEquals(0f, fxAlpha(0, 15000), 0f)
        assertEquals(1f, fxAlpha(5000, 15000), 0f)
        assertEquals(0f, fxAlpha(15000, 15000), 0f)
        assertTrue(fxAlpha(13000, 15000) in 0.01f..0.99f)
        assertEquals(1f, fxAlpha(1_000_000, 0), 0f)
    }
}
