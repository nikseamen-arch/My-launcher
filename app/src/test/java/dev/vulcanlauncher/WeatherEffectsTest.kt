package dev.vulcanlauncher

import dev.vulcanlauncher.model.lightGain
import dev.vulcanlauncher.model.gradeFor
import dev.vulcanlauncher.model.without
import dev.vulcanlauncher.model.Fx
import dev.vulcanlauncher.model.Mode
import dev.vulcanlauncher.model.Phase
import dev.vulcanlauncher.model.fxAlpha
import dev.vulcanlauncher.model.touchAlpha
import dev.vulcanlauncher.model.TOUCH_FADE
import dev.vulcanlauncher.model.fxFor
import dev.vulcanlauncher.model.phaseOf
import dev.vulcanlauncher.model.scene
import dev.vulcanlauncher.model.windSlant
import dev.vulcanlauncher.model.windStrength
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

    @Test
    fun aTouchTakesItAwaySmoothly() {
        assertEquals(0.8f, touchAlpha(0.8f, 0), 0.001f)
        assertEquals(0f, touchAlpha(0.8f, TOUCH_FADE), 0f)
        assertEquals(0f, touchAlpha(0.8f, 10 * TOUCH_FADE), 0f)
        val steps = (0..6).map { touchAlpha(0.8f, it * 100L) }
        assertEquals(steps.sortedDescending(), steps)
    }

    @Test
    fun windTiltsByItsSideAndSpeed() {
        assertTrue(windSlant(10f, 270) > 0)
        assertTrue(windSlant(10f, 90) < 0)
        assertTrue(windSlant(10f, -1) < 0)
        assertTrue(windSlant(12f, 270) > windSlant(2f, 270))
        assertEquals(1f, windStrength(30f), 0f)
    }

    @Test
    fun modesAndTimeOfDayShapeTheScene() {
        val sun = setOf(Fx.SUN)
        assertTrue(Fx.DEW in scene(sun, Phase.MORNING, Mode.REALISTIC))
        assertTrue(Fx.RAYS in scene(sun, Phase.DAY, Mode.CINEMATIC))
        assertEquals(setOf(Fx.DROPS), scene(setOf(Fx.RAIN, Fx.DROPS), Phase.DAY, Mode.MINIMAL))
        assertEquals(emptySet<Fx>(), scene(setOf(Fx.CLOUDS), Phase.DAY, Mode.MINIMAL))
        assertEquals(Phase.EVENING, phaseOf(17))
        assertEquals(Phase.NIGHT, phaseOf(4))
    }

    @Test
    fun turnedOffEffectsTakeTheirCompanions() {
        val drawn = setOf(Fx.SUN, Fx.RAYS, Fx.DUST, Fx.CLOUDS, Fx.DEW)
        assertEquals(setOf(Fx.CLOUDS), without(drawn, setOf(Fx.SUN, Fx.DROPS)))
        assertEquals(drawn, without(drawn, emptySet()))
    }

    @Test
    fun theWorstWeatherSetsTheColour() {
        assertEquals(gradeFor(setOf(Fx.STORM)), gradeFor(setOf(Fx.STORM, Fx.RAIN)))
        assertEquals(0, gradeFor(emptySet()))
    }

    @Test
    fun effectsSoftenInTheDark() {
        assertEquals(0.45f, lightGain(0f), 0.001f)
        assertEquals(1f, lightGain(500f), 0.001f)
    }
}
