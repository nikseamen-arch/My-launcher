package dev.vulcanlauncher.model

import dev.vulcanlauncher.R
import org.json.JSONArray
import org.json.JSONObject

/** data key of the looks the user saved. */
const val SAVED_THEMES = "savedThemes"

/**
 * The settings a theme sets, all of them each time, so one theme leaves nothing behind under the next. Not the grid,
 * apps, widgets, gestures, wallpaper or icon pack.
 */
// ponytail: the Colors page's own colours aren't here either; add their colorKey()s if a theme should carry them.
val THEME_KEYS =
    listOf(
        "glassTheme",
        "glassAlpha",
        "glassBlur",
        "glassGloss",
        "glassEdge",
        "glassEdgeWidth",
        "glassRadius",
        "glassShadow",
        "glassDim",
        "glassParts",
        "accent",
        "drawerTheme",
        "shape",
        "themedIcons",
        "iconGlass",
        "iconShadow",
        "folderBg",
        "folderIconColor",
        "folderColor",
        "folderAlpha",
        "folderRadius",
        "dockBg",
        "dockColor",
        "dockAlpha",
        "dockRadius",
        "dockBlur",
        "dockShadow",
        "labels",
        "drawerLabels",
    )

/** Where [THEME_KEYS] are stored: a foldable's two screens each have some of their own ([PER_SCREEN]). */
val THEME_STORED: List<String> = THEME_KEYS.flatMap { listOf(it, screenKey(true, it)) }.distinct()

/** A look by [name]; [values] by stored key ([THEME_STORED]), a missing one at its default. */
data class LookTheme(val name: String, val values: Map<String, String>)

private fun choiceOfStored(key: String) = LOOKS_BY_KEY.getValue(key.removePrefix("inner."))

/** What the stored [key] is in this look. */
fun Map<String, String>.look(key: String): String = this[key] ?: choiceOfStored(key).default

/** What a theme says of the icons; a ready one changes them only when asked. */
val THEME_ICON_KEYS = setOf("shape", "themedIcons", "iconGlass", "iconShadow")

/** The look [theme] with the icons as they are in [now]. */
fun keepIcons(theme: Map<String, String>, now: Map<String, String>): Map<String, String> =
    theme.filterKeys { it !in THEME_ICON_KEYS } + now.filterKeys { it in THEME_ICON_KEYS }

/** Whether both looks show the same on either screen. */
fun sameLook(a: Map<String, String>, b: Map<String, String>) =
    THEME_STORED.all { a.look(it).equals(b.look(it), ignoreCase = true) }

/** The same on both screens. */
private fun ready(vararg values: Pair<String, String>): Map<String, String> =
    values.flatMap { (k, v) -> listOf(k to v, screenKey(true, k) to v) }.toMap()

/** The themes the launcher comes with, by name. */
val READY_THEMES: List<Pair<Int, Map<String, String>>> =
    listOf(
        R.string.look_dark to
            ready(
                "glassTheme" to "graphite",
                "accent" to "system",
                "shape" to "squircle",
                "folderIconColor" to "#D1191B20",
                "dockBg" to "card",
                "dockAlpha" to "80",
            ),
        R.string.look_smoke to
            ready(
                "glassTheme" to "smoked",
                "accent" to "system",
                "shape" to "squircle",
                "folderIconColor" to "#99393B42",
                "dockBg" to "card",
                "dockAlpha" to "60",
            ),
        R.string.look_light to
            ready(
                "glassTheme" to "frost",
                "accent" to "system",
                "shape" to "circle",
                "folderIconColor" to "#C2F2F3F7",
                "dockBg" to "card",
                "dockAlpha" to "80",
            ),
        R.string.look_amoled to
            ready(
                "glassTheme" to "off",
                "accent" to "amoled",
                "drawerTheme" to "dark",
                "shape" to "squircle",
                "iconGlass" to "off",
                "folderIconColor" to "#000000",
                "dockBg" to "card",
                "dockColor" to "#000000",
                "dockAlpha" to "100",
            ),
        R.string.look_wallpaper to
            ready(
                "glassTheme" to "off",
                "accent" to "wallpaper",
                "shape" to "circle",
                "themedIcons" to "on",
                "iconGlass" to "off",
                "dockBg" to "card",
                "dockAlpha" to "90",
            ),
        R.string.look_minimal to
            ready(
                "glassTheme" to "graphite",
                "accent" to "system",
                "shape" to "squircle",
                "themedIcons" to "on",
                "iconGlass" to "off",
                "folderIconColor" to "#40FFFFFF",
                "dockBg" to "none",
                "labels" to "off",
            ),
    )

/** [name], or with the first number after it that none of [taken] has. */
fun freeName(name: String, taken: List<String>): String =
    if (name !in taken) name else generateSequence(2) { it + 1 }.map { "$name $it" }.first { it !in taken }

fun themesToJson(themes: List<LookTheme>): String =
    JSONArray(themes.map { JSONObject().put("name", it.name).put("values", JSONObject(it.values)) }).toString()

/** The saved looks in [text], without the values that aren't a theme's or that their setting can't take. */
fun themesFromJson(text: String?): List<LookTheme> {
    // fallback: a list that can't be read counts as empty
    val list = text?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
    val seen = ArrayList<String>()
    return (0 until list.length()).mapNotNull { i ->
        val o = list.optJSONObject(i) ?: return@mapNotNull null
        val name = o.optString("name").trim().ifEmpty { return@mapNotNull null }
        val values = o.optJSONObject("values") ?: return@mapNotNull null
        val kept = THEME_STORED.mapNotNull { k ->
            (values.opt(k) as? String)?.takeIf { choiceOfStored(k).accepts(it) }?.let { k to it }
        }
        LookTheme(freeName(name, seen).also { seen += it }, kept.toMap())
    }
}
