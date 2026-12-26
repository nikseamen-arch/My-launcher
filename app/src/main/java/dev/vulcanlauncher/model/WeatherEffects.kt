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

private const val FADE_IN = 700f
private const val FADE_OUT = 3500f

/** Opacity [elapsed] ms into a show of [show] ms (0: no end): in quickly, out slowly and smoothly. */
fun fxAlpha(elapsed: Long, show: Long): Float {
    val rise = (elapsed / FADE_IN).coerceIn(0f, 1f)
    if (show <= 0) return rise
    val left = ((show - elapsed) / minOf(FADE_OUT, show / 2f)).coerceIn(0f, 1f)
    return rise * left * left * (3 - 2 * left)
}
