package dev.vulcanlauncher.model

enum class Fx {
    RAIN,
    DROPS,
    SNOW,
    SUN,
    CLOUDS,
    FOG,
    STORM,
    NIGHT,
    /** Added by the time of day and the mode, not by the weather. */
    DEW,
    MIST,
    RAYS,
    DUST,
    GLOW,
    MOON,
    GLINT,
}

enum class Mode {
    REALISTIC,
    CINEMATIC,
    MINIMAL,
}

enum class Phase {
    MORNING,
    DAY,
    EVENING,
    NIGHT,
}

fun phaseOf(hour: Int) =
    when (hour) {
        in 5..9 -> Phase.MORNING
        in 10..16 -> Phase.DAY
        in 17..20 -> Phase.EVENING
        else -> Phase.NIGHT
    }

/** What is drawn for the [weather] at this time of day in this mode. */
fun scene(weather: Set<Fx>, phase: Phase, mode: Mode): Set<Fx> {
    if (weather.isEmpty()) return weather
    val clear = weather.none { it == Fx.RAIN || it == Fx.DROPS || it == Fx.SNOW || it == Fx.FOG || it == Fx.STORM }
    val out = HashSet<Fx>()
    if (mode == Mode.MINIMAL) {
        if (Fx.RAIN in weather || Fx.DROPS in weather) out.add(Fx.DROPS)
        out.addAll(weather.filter { it == Fx.SNOW || it == Fx.FOG || it == Fx.STORM })
        if (Fx.SUN in weather && phase == Phase.DAY) out.add(Fx.GLINT)
        // A storm's rain stays thin drops.
        if (Fx.STORM in weather) out.add(Fx.DROPS)
        return out
    }
    out.addAll(weather)
    if (phase == Phase.MORNING && clear) {
        out.add(Fx.MIST)
        out.add(Fx.DEW)
    }
    if (Fx.NIGHT in weather) out.add(Fx.MOON)
    if (mode == Mode.CINEMATIC) {
        if (phase == Phase.DAY && Fx.SUN in weather) {
            out.add(Fx.RAYS)
            out.add(Fx.DUST)
        }
        if (phase == Phase.EVENING) out.add(Fx.GLOW)
        if (phase == Phase.NIGHT && clear) {
            out.add(Fx.NIGHT)
            out.add(Fx.MOON)
        }
    }
    return out
}

/** The effects for a WMO weather [code], by day or night. */
fun fxFor(code: Int, day: Boolean): Set<Fx> =
    when (code) {
        0, 1 -> setOf(if (day) Fx.SUN else Fx.NIGHT)
        2 -> setOf(if (day) Fx.SUN else Fx.NIGHT, Fx.CLOUDS)
        3 -> setOf(Fx.CLOUDS)
        45, 48 -> setOf(Fx.FOG)
        51, 53, 55, 56, 57 -> setOf(Fx.DROPS)
        61, 63, 65, 66, 67, 80, 81, 82 -> setOf(Fx.RAIN, Fx.DROPS)
        71, 73, 75, 77, 85, 86 -> setOf(Fx.SNOW)
        95, 96, 99 -> setOf(Fx.STORM, Fx.RAIN)
        else -> emptySet()
    }

/** The wind, m/s: from this and up it shows at full strength. */
private const val STRONG_WIND = 14f

/** 0 (calm) to 1 (strong). */
fun windStrength(ms: Float) = (ms / STRONG_WIND).coerceIn(0f, 1f)

/**
 * How far rain moves sideways for each step down; positive: to the right. A wind [fromDeg] the west half blows right,
 * from the east half left; unknown direction: left.
 */
fun windSlant(ms: Float, fromDeg: Int): Float {
    val side = if (fromDeg in 181..359) 1 else -1
    return side * (0.05f + 0.55f * windStrength(ms))
}

private const val FADE_IN = 1500f
private const val FADE_OUT = 3500f

/** Opacity [elapsed] ms into a show of [show] ms (0: no end): in quickly, out slowly and smoothly. */
fun fxAlpha(elapsed: Long, show: Long): Float {
    val rise = (elapsed / FADE_IN).coerceIn(0f, 1f)
    if (show <= 0) return rise
    val left = ((show - elapsed) / minOf(FADE_OUT, show / 2f)).coerceIn(0f, 1f)
    return rise * left * left * (3 - 2 * left)
}

/** How long the weather takes to go once the screen is touched, in ms. */
const val TOUCH_FADE = 600L

/** Opacity [since] ms after a touch that found the weather at [from]: smoothly to nothing. */
fun touchAlpha(from: Float, since: Long): Float {
    val left = 1f - (since / TOUCH_FADE.toFloat()).coerceIn(0f, 1f)
    return from * left * left * (3 - 2 * left)
}

/** The effects the user can turn off one by one. */
val SWITCHABLE = listOf(Fx.RAIN, Fx.DROPS, Fx.SUN, Fx.SNOW, Fx.CLOUDS, Fx.FOG, Fx.STORM, Fx.NIGHT)

/** [drawn] without what is turned [off], along with what only came with it. */
fun without(drawn: Set<Fx>, off: Set<Fx>): Set<Fx> =
    drawn.filterTo(HashSet()) {
        val owner =
            when (it) {
                Fx.DEW -> Fx.DROPS
                Fx.MIST -> Fx.FOG
                Fx.RAYS,
                Fx.DUST,
                Fx.GLOW,
                Fx.GLINT -> Fx.SUN
                Fx.MOON -> Fx.NIGHT
                else -> it
            }
        owner !in off
    }

/** The colour laid over the screen for this [weather], ARGB; 0: none. The worst of it decides. */
fun gradeFor(weather: Set<Fx>): Int =
    when {
        Fx.STORM in weather -> 0x66101830
        Fx.RAIN in weather || Fx.DROPS in weather -> 0x4A1E3A60
        Fx.SNOW in weather -> 0x3CB8CCEA
        Fx.FOG in weather -> 0x48AAB2BC
        Fx.SUN in weather -> 0x36FF9A20
        Fx.CLOUDS in weather -> 0x3C5B6778
        Fx.NIGHT in weather -> 0x480A1440
        else -> 0
    }

/** How strong the effects are under [lux] of light around the phone: softer in the dark, full in a lit room. */
fun lightGain(lux: Float): Float = 0.45f + 0.55f * ((lux - 5f) / 195f).coerceIn(0f, 1f)
