package dev.vulcanlauncher.model

/**
 * One glass look: the fill's colour and opacity (%), blur radius (dp), edge brightness (%) and width (dp), top gloss
 * (%), corner radius (dp), shadow (%), and whether its text is light.
 */
data class GlassStyle(
    val rgb: Int,
    val opacity: Int,
    val blur: Int,
    val edge: Int,
    val edgeWidth: Float,
    val gloss: Int,
    val radius: Int,
    val shadow: Int,
    val dark: Boolean,
    /** How much the wallpaper under home is darkened (%); no theme dims by itself. */
    val dim: Int = 0,
    /** The quieter text on the glass. */
    val quiet: Int = if (dark) 0xD1D1D6 else 0x505055,
    /** A full page's opacity (%) chosen for that page alone; null keeps the theme's own. */
    val page: Int? = null,
)

private val SURFACE_KEYS =
    listOf("glassAlpha", "glassBlur", "glassGloss", "glassEdge", "glassEdgeWidth", "glassRadius")

/** The elements that may look different from the rest, each with the adjustments that show on it. */
val GLASS_PARTS: Map<String, List<String>> =
    linkedMapOf(
        "dock" to SURFACE_KEYS + "glassShadow",
        "news" to SURFACE_KEYS,
        "menu" to SURFACE_KEYS,
        "folder" to SURFACE_KEYS,
        "drawer" to listOf("glassAlpha", "glassBlur"),
        "settings" to SURFACE_KEYS,
    )

private val PART_ENTRY = Regex("([a-z]+)\\.(glass[A-Za-z]+)=(\\d{1,3})")

/** The `glassParts` setting ("dock.glassAlpha=40,news.glassBlur=20", or "theme" for none) as "part.key" to value. */
fun glassParts(value: String): Map<String, Int> =
    value
        .split(',')
        .mapNotNull { PART_ENTRY.matchEntire(it)?.destructured }
        .filter { (part, key, _) -> GLASS_PARTS[part]?.contains(key) == true }
        .associate { (part, key, v) -> "$part.$key" to v.toInt() }

fun glassPartsText(parts: Map<String, Int>): String =
    if (parts.isEmpty()) "theme" else parts.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }

fun glassPartsValid(value: String) = value == "theme" || glassPartsText(glassParts(value)) == value

val GLASS_THEMES =
    mapOf(
        "graphite" to GlassStyle(0x191B20, 82, 18, 12, 0.7f, 8, 24, 30, true, quiet = 0xB8BAC2),
        "smoked" to GlassStyle(0x393B42, 60, 30, 24, 0.8f, 18, 24, 30, true),
        "frost" to GlassStyle(0xF2F3F7, 76, 36, 55, 0.8f, 15, 24, 30, false),
    )

/** The glass behind app icons under the iconGlass [mode]; null for the icons as they are. */
fun iconGlassStyle(mode: String, theme: String, value: (String) -> String): GlassStyle? =
    when (mode) {
        "on" -> glassStyle(theme, value)
        "dark" -> glassStyle("graphite", value)
        "light" -> glassStyle("frost", value)
        else -> null
    }

/** [theme] with the owner's adjustments from [value] ("theme" keeps the theme's own); null for no glass. */
fun glassStyle(theme: String, value: (String) -> String): GlassStyle? {
    val base = GLASS_THEMES[theme] ?: return null
    fun own(key: String) = value(key).toIntOrNull()
    val style =
        base.copy(
            opacity = own("glassAlpha")?.let { 100 - it } ?: base.opacity,
            blur = own("glassBlur") ?: base.blur,
            edge = own("glassEdge") ?: base.edge,
            edgeWidth = own("glassEdgeWidth")?.let { it / 10f } ?: base.edgeWidth,
            gloss = own("glassGloss") ?: base.gloss,
            radius = own("glassRadius") ?: base.radius,
            shadow = own("glassShadow") ?: base.shadow,
            dim = own("glassDim") ?: base.dim,
        )
    // Resource saving: less blur and no reflections, whatever the adjustments say.
    return when (value("effects")) {
        "saver" -> style.copy(blur = style.blur / 2, gloss = 0, edge = style.edge / 2, shadow = style.shadow / 2)
        "off" -> style.copy(blur = 0, gloss = 0, edge = style.edge / 2, shadow = 0)
        else -> style
    }
}
