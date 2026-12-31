package dev.vulcanlauncher.settings

import android.view.View
import android.widget.LinearLayout
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.home.slideSelection
import dev.vulcanlauncher.model.Looks
import dev.vulcanlauncher.model.SLIDE_MAX_APPS
import dev.vulcanlauncher.model.foldable
import dev.vulcanlauncher.model.pruneSlideKeys
import dev.vulcanlauncher.model.slideCapacity
import dev.vulcanlauncher.panel
import dev.vulcanlauncher.showPage
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.text

const val SLIDE_PANEL_PAGE = "Slide panel"

fun SettingsActivity.slidePanelLink(): View = listItem(
    null, getString(R.string.slide_title),
    if (looks.on("slidePanel")) getString(R.string.on) else getString(R.string.off),
    trailing = pageArrow(),
) { showPage(SLIDE_PANEL_PAGE) }

fun SettingsActivity.slidePanelPage(list: LinearLayout) {
    val separate = foldable(this) && looks.on("foldLayout")
    val inner = separate && (slideProfile ?: looks.inner)
    // A separate Looks reader writes the chosen profile without switching home's own layout/profile.
    val profile = Looks(this).apply { this.inner = inner }
    fun set(key: String, value: String, redraw: Boolean = true) {
        profile[key] = value
        home.stale = true
        if (redraw) refresh()
    }
    val enabled = profile.on("slidePanel")
    val rows = profile.int("slideRows")
    val cols = profile.int("slideCols")
    val capacity = slideCapacity(rows, cols)
    val items = if (inner == store.inner) home.items else store.slideHomeItems(inner)
    val automatic = profile.str("slideApps") == "auto"
    // The repo checks actual package installation in the specific Android profile. Missing launcher activities
    // alone are not proof: keep locked/paused profiles and anything Android cannot reliably answer.
    fun prune(keys: List<String>) = pruneSlideKeys(keys) { item ->
        runCatching { home.repo.uninstalled(item) }.getOrDefault(false)
    }
    val keys = prune(home.slideSelection(profile.str("slideApps"), items, capacity))
    val on = mutableListOf<View>()
    if (separate) on += segmentedRow(
        getString(R.string.slide_profile),
        listOf(getString(R.string.slide_outer), getString(R.string.slide_inner)),
        if (inner) 1 else 0,
    ) { slideProfile = it == 1; refresh() }
    on += sheetToggle(getString(R.string.slide_enable), getString(R.string.slide_hint), enabled) {
        set("slidePanel", if (it) "on" else "off")
    }
    panel(list, null, on)
    val selectionSummary = buildString {
        append(getString(R.string.slide_count, keys.size, capacity))
        if (automatic) append("\n").append(getString(R.string.slide_auto))
        if (keys.size > capacity) append("\n").append(getString(R.string.slide_overflow, capacity))
    }
    val choose = listItem(
        null, getString(R.string.slide_apps),
        selectionSummary,
        trailing = pageArrow(),
    ) {
        // One confirmation saves this profile directly, keeping the previous order of retained apps.
        val current = prune(keys)
        appSwitches(
            getString(R.string.slide_apps), current, focusSearchOnOpen = false, maxSelected = SLIDE_MAX_APPS,
        ) { picked ->
            val keep = current.filter { it in picked } + picked.filter { it !in current }
            set("slideApps", prune(keep).joinToString(","))
        }
    }
    // Reordering is optional and never opened automatically after saving the picker.
    val orderRow = if (keys.count { home.repo.app(it) != null } > 1) listItem(
        null, getString(R.string.arrange_apps), trailing = pageArrow(),
    ) {
        arrangeApps(getString(R.string.slide_apps), keys, columns = cols) { order ->
            set("slideApps", prune(order + keys.filter { it !in order }).joinToString(","))
        }
    } else null
    panel(list, null, listOfNotNull(
        choose,
        orderRow,
        if (!automatic) listItem(
            null, getString(R.string.slide_auto), getString(R.string.slide_auto_hint),
        ) { set("slideApps", "auto") } else null,
        stepperRow(getString(R.string.slide_rows), null, rows, 1, 3) { set("slideRows", it.toString()) },
        stepperRow(getString(R.string.slide_cols), null, cols, 2, 9) { set("slideCols", it.toString()) },
        sheetToggle(getString(R.string.slide_labels), checked = profile.on("slideLabels")) {
            set("slideLabels", if (it) "on" else "off")
        },
    ))
    val notices = listOf("off", "dot", "count", "mini")
    panel(list, null, listOf(
        wrappingChipsRow(
            getString(R.string.slide_notice),
            listOf(getString(R.string.off), getString(R.string.slide_notice_dot),
                getString(R.string.slide_notice_count), getString(R.string.slide_notice_mini)),
            notices.indexOf(profile.str("slideNotice")).coerceAtLeast(0),
            footer = text(getString(R.string.slide_notice_hint), 13f, m3.onSurfaceVariant),
        ) { set("slideNotice", notices[it]) },
    ))
    val styles = listOf("glass", "bare", "graphite")
    val style = profile.str("slideStyle")
    val alpha = profile.int("slideAlpha")
    val speed = profile.int("slideSpeed")
    panel(list, null, listOf(
        segmentedRow(getString(R.string.slide_style),
            listOf(getString(R.string.slide_glass), getString(R.string.slide_bare), getString(R.string.slide_graphite)),
            styles.indexOf(style).coerceAtLeast(0),
        ) { set("slideStyle", styles[it]) },
        sheetSlider(getString(R.string.slide_transparency), "$alpha%", 10, alpha / 10, enabled = style != "bare") { v, label ->
            val value = v * 10
            label.text = "$value%"
            set("slideAlpha", value.toString(), redraw = false)
        },
        sheetSlider(getString(R.string.slide_speed), getString(R.string.slide_ms, speed), 8, (speed - 100) / 50) { v, label ->
            val value = 100 + v * 50
            label.text = getString(R.string.slide_ms, value)
            set("slideSpeed", value.toString(), redraw = false)
        },
    ))
}
