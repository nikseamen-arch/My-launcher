package dev.vulcanlauncher.settings

import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.applyChoice
import dev.vulcanlauncher.home.newsAvailable
import dev.vulcanlauncher.home.trafficPackage
import dev.vulcanlauncher.model.Choice
import dev.vulcanlauncher.model.GLASS_PARTS
import dev.vulcanlauncher.model.GLASS_THEMES
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.model.Motion
import dev.vulcanlauncher.model.choiceOf
import dev.vulcanlauncher.model.glassParts
import dev.vulcanlauncher.model.glassPartsText
import dev.vulcanlauncher.model.glassStyle
import dev.vulcanlauncher.offered
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import kotlin.math.roundToInt

private val ADJUSTMENTS =
    listOf(
        "glassAlpha" to "%",
        "glassBlur" to " dp",
        "glassGloss" to "%",
        "glassEdge" to "%",
        "glassEdgeWidth" to " dp",
        "glassRadius" to " dp",
        "glassShadow" to "%",
        "glassDim" to "%",
    )

/** What [style] has for [key], in the setting's own units. */
private fun themeValue(style: GlassStyle, key: String) =
    when (key) {
        "glassAlpha" -> 100 - style.opacity
        "glassBlur" -> style.blur
        "glassGloss" -> style.gloss
        "glassEdge" -> style.edge
        "glassEdgeWidth" -> (style.edgeWidth * 10).roundToInt()
        "glassRadius" -> style.radius
        "glassDim" -> style.dim
        else -> style.shadow
    }

private val PART_NAMES =
    mapOf(
        "dock" to R.string.glass_part_dock,
        "news" to R.string.glass_part_news,
        "menu" to R.string.glass_part_menu,
        "folder" to R.string.glass_part_folder,
        "drawer" to R.string.glass_part_drawer,
        "settings" to R.string.glass_part_settings,
    )

private fun SettingsActivity.themeName(c: Choice, value: String) = getString(c.names[c.values.indexOf(value)])

/** Look & feel's Glass row: the theme by name, opening its sheet. */
fun SettingsActivity.glassRow(): View {
    val c = choiceOf("glassTheme")!!
    val style = GLASS_THEMES[looks[c]]
    val sample =
        rounded(style?.let { it.rgb or 0xFF000000.toInt() } ?: m3.surfaceContainer, 12 * dp, m3.outline, dp)
    return thumbRow(getString(c.title), themeName(c, looks[c]), sample) { showGlassSheet() }
}

/** The glass of the whole launcher, or ([part] set) of one element over it, on a sheet of its own. */
private fun SettingsActivity.showGlassSheet(fade: Boolean = false, part: String? = null) {
    val theme = choiceOf("glassTheme")!!
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    var dialog: AlertDialog? = null
    // Home is built again, and the sheet opens again with the theme's values.
    fun reopen(fade: Boolean = false, to: String? = part) {
        dialog?.dismiss()
        changed()
        refresh()
        showGlassSheet(fade, to)
    }
    val parts = choiceOf("glassParts")!!
    fun own() = glassParts(looks.str("glassParts"))
    // The news glass is also that of the Wi-Fi page and its windows: left out when neither app is there.
    val ids = GLASS_PARTS.keys.filter { it != "news" || home.newsAvailable() || home.trafficPackage() != null }
    if (part != null) {
        body.addView(
            text(getString(R.string.glass_back), 14f, m3.primary, medium = true).apply {
                gravity = Gravity.CENTER_VERTICAL
                minHeight = (44 * dp).toInt()
                setOnClickListener { reopen(to = null) }
            },
        )
        body.addView(
            wrappingChipsRow(
                getString(R.string.glass_part_title),
                ids.map { getString(PART_NAMES.getValue(it)) },
                ids.indexOf(part),
            ) { i ->
                reopen(to = ids[i])
            },
        )
    }
    if (part == null) body.addView(
        visualCardGrid(
            theme.values.map { VisualCardItem(themeName(theme, it), GlassSwatch(GLASS_THEMES[it], dp)) },
            theme.values.indexOf(looks[theme]),
            columns = theme.values.size,
        ) { i ->
            applyChoice(theme, theme.values[i])
            reopen(fade = true)
        },
    )
    val style = GLASS_THEMES[looks[theme]]
    if (style != null) {
        /** The theme with the saved adjustments, and [value] in place of [key] while its slider moves. */
        fun styled(key: String = "", value: Int = 0) =
            glassStyle(looks[theme]) {
                if (it == key) value.toString() else own()["$part.$it"]?.toString() ?: looks.str(it)
            }!!
        val preview = GlassPreview(this, styled(), looks.str("shape"))
        body.addView(preview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * dp).toInt() })
        if (fade) {
            preview.alpha = 0f
            preview.animate().alpha(1f).setDuration(Motion.ms(300)).start()
        }
        val shownKeys = GLASS_PARTS[part]
        for ((key, unit) in ADJUSTMENTS.filter { (shownKeys == null || it.first in shownKeys) && offered(it.first) }) {
            val c = choiceOf(key)!!
            val steps = c.values.drop(1).map { it.toInt() }
            val current = own()["$part.$key"] ?: looks[c].toIntOrNull() ?: themeValue(style, key)
            val at = steps.indices.minByOrNull { kotlin.math.abs(steps[it] - current) } ?: 0
            fun shown(v: Int) = getString(c.title) + ": " + (if (key == "glassEdgeWidth") "${v / 10f}" else "$v") + unit
            val label = text(shown(steps[at]), 15f, m3.onSurface).apply { setPadding(0, (8 * dp).toInt(), 0, 0) }
            body.addView(label)
            body.addView(
                SeekBar(this).apply {
                    max = steps.lastIndex
                    progress = at
                    contentDescription = getString(c.title)
                    setOnSeekBarChangeListener(
                        object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                                label.text = shown(steps[p])
                                preview.style = styled(key, steps[p])
                                // A keyboard or TalkBack step has no release to wait for.
                                if (fromUser && !s.isPressed) save(steps[p])
                            }

                            override fun onStartTrackingTouch(s: SeekBar) = Unit

                            override fun onStopTrackingTouch(s: SeekBar) = save(steps[s.progress])

                            fun save(v: Int) {
                                if (part == null) applyChoice(c, v.toString())
                                else applyChoice(parts, glassPartsText(own() + ("$part.$key" to v)))
                                changed()
                            }
                        },
                    )
                },
            )
        }
        if (part == null) {
            val set = ids.filter { id -> own().keys.any { it.startsWith("$id.") } }
            val summary =
                if (set.isEmpty()) getString(R.string.glass_own_none)
                else getString(R.string.glass_own_some, set.joinToString { getString(PART_NAMES.getValue(it)) })
            body.addView(
                listItem(null, getString(R.string.glass_own_title), summary) {
                    reopen(to = set.firstOrNull() ?: ids.first())
                },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = (12 * dp).toInt() },
            )
        }
        body.addView(
            text(
                    getString(if (part == null) R.string.glass_reset else R.string.glass_part_reset),
                    14f,
                    m3.primary,
                    medium = true,
                )
                .apply {
                setPadding(0, (16 * dp).toInt(), 0, (12 * dp).toInt())
                setOnClickListener {
                    if (part == null) {
                        ADJUSTMENTS.forEach { (key, _) -> applyChoice(choiceOf(key)!!, "theme") }
                        applyChoice(parts, "theme")
                    } else {
                        applyChoice(parts, glassPartsText(own().filterKeys { !it.startsWith("$part.") }))
                    }
                    reopen()
                }
            },
        )
    }
    if (part == null)
        body.addView(
            listItem(
                null,
                getString(R.string.wallpaper_saturation_title),
                getString(R.string.wallpaper_saturation_info),
            ) {
                chooseWallpaper()
            },
        )
    dialog = compositeSheet(if (part == null) R.string.sec_glass else R.string.glass_own_title, body, staged = false)
}
