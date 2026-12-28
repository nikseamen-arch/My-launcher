package dev.vulcanlauncher.settings

import dev.vulcanlauncher.wifiPageRows
import dev.vulcanlauncher.home.newsAvailable
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.applyChoice
import dev.vulcanlauncher.home.NOW_MEDIA_HIDDEN
import dev.vulcanlauncher.home.csv
import dev.vulcanlauncher.model.choiceName
import dev.vulcanlauncher.model.choiceOf
import dev.vulcanlauncher.model.normalizeUrlInput
import dev.vulcanlauncher.model.searchTemplate
import dev.vulcanlauncher.panel
import dev.vulcanlauncher.ui.PANEL_RADIUS
import dev.vulcanlauncher.ui.field
import dev.vulcanlauncher.ui.legend
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.well
import kotlin.math.roundToInt

/**
 * Search and Now page settings UI (docs/SETTINGS-PATTERNS.md).
 *
 * - [searchEngineRow]: inline wrapping choice chips for all 7 search engines with AA-readable gating when Web search is
 *   turned off.
 * - [nowPage]: master Now page toggle, unified Cards panel (recessed & gated when Now page is off), and a calm outside
 *   footnote for card auto-hiding and drag-to-reorder.
 */
fun SettingsActivity.searchEngineRow(): View {
    val c = choiceOf("searchEngine")!!
    val webOn = looks.on("webSearch")
    // The last chip is a custom engine (Nova's custom search URL), named by its site once one is set.
    val custom = searchTemplate(looks[c])
    val options =
        c.values.indices.map { choiceName(c, it) } +
            (custom?.let { android.net.Uri.parse(it).host?.removePrefix("www.") } ?: getString(R.string.engine_custom))
    val chosen = if (custom != null) c.values.size else c.values.indexOf(looks[c]).coerceAtLeast(0)
    val gateNote = if (!webOn) text(getString(R.string.search_engine_unused), 13f, m3.onSurfaceVariant) else null
    return wrappingChipsRow(
            title = getString(c.title),
            options = options,
            chosen = chosen,
            enabled = webOn,
            footer = gateNote,
        ) { i ->
            if (i < c.values.size) {
                applyChoice(c, c.values[i])
                changed(c.reload)
            } else
                askSearchTemplate(custom.orEmpty()) {
                    applyChoice(c, it)
                    changed(c.reload)
                }
        }
        .apply {
            tag = c.key
        }
}

/** Asks for a custom engine's web address, with %s where the query goes. One that can't be used stays to be fixed. */
private fun SettingsActivity.askSearchTemplate(current: String, onPicked: (String) -> Unit) {
    val input =
        field(current, getString(R.string.engine_custom_hint)).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSelection(length())
        }
    val box =
        FrameLayout(this).apply {
            val p = (24 * dp).roundToInt()
            setPadding(p, (12 * dp).roundToInt(), p, (4 * dp).roundToInt())
            addView(input, FrameLayout.LayoutParams(-1, -2))
            addView(
                text(getString(R.string.engine_custom_info), 13f, m3.onSurfaceVariant),
                FrameLayout.LayoutParams(-1, -2).apply { topMargin = (64 * dp).roundToInt() },
            )
        }
    val d =
        sheet()
            .setTitle(R.string.engine_custom_title)
            .setView(box)
            .setPositiveButton(R.string.ok, null)
            .setNegativeButton(R.string.cancel, null)
            .show()
    d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val code = "url:" + normalizeUrlInput(input.text.toString())
        if (searchTemplate(code) == null) toast(getString(R.string.engine_custom_invalid))
        else {
            d.dismiss()
            onPicked(code)
        }
    }
}

/** Settings of the news page: shown only with Premium News installed, their values kept without it. */
internal val NEWS_SETTINGS = setOf("newsChips", "newsSummary")

internal val NOW_CARD_KEYS = listOf("nowClock", "nowMedia", "nowCalendar", "nowContacts", "nowApps")

fun SettingsActivity.nowPage(list: LinearLayout) {
    val master = choiceOf("nowPage")!!
    val nowOn = looks.str("nowPage") != "off"
    val hasNews = home.newsAvailable()

    val masterRow =
        sheetToggle(
                title = getString(master.title),
                summary = getString(if (nowOn) R.string.now_page_on_info else R.string.set_nowPage_info),
                checked = nowOn,
                enabled = true,
            ) { on ->
                applyChoice(master, if (on) "news" else "off")
                refresh()
            }
            .apply { tag = master.key }
    val content =
        // Without Premium News there is nothing to choose: the page shows the cards.
        if (!nowOn || !hasNews) null
        else
            wrappingChipsRow(
                getString(R.string.now_content),
                listOf(getString(R.string.nowPage_news), getString(R.string.nowPage_cards)),
                if (looks.str("nowPage") == "news") 0 else 1,
                footer = text(getString(R.string.now_content_info), 13f, m3.onSurfaceVariant),
            ) { i ->
                applyChoice(master, if (i == 0) "news" else "on")
                refresh()
            }
    val news = hasNews && looks.str("nowPage") == "news"
    val newsRows =
        if (!news) emptyList()
        else
            NEWS_SETTINGS.map { key ->
                val c = choiceOf(key)!!
                sheetToggle(
                        title = getString(c.title),
                        summary = if (c.info != 0) getString(c.info) else null,
                        checked = looks[c] == "on",
                        enabled = true,
                    ) { on ->
                        applyChoice(c, if (on) "on" else "off")
                    }
                    .apply { tag = c.key }
            }
    panel(list, null, listOfNotNull(masterRow, content) + newsRows)
    wifiPageRows().forEachIndexed { i, rows ->
        panel(list, if (i == 0) getString(R.string.sec_right_page) else null, rows)
    }

    val cardRows = NOW_CARD_KEYS.flatMap { key ->
        val c = choiceOf(key)!!
        val summary = if (c.info != 0) getString(c.info) else null
        listOfNotNull(
            sheetToggle(
                    title = getString(c.title),
                    summary = summary,
                    checked = looks[c] == "on",
                    enabled = nowOn,
                ) { on ->
                    applyChoice(c, if (on) "on" else "off")
                }
                .apply { tag = c.key },
            if (key == "nowMedia") hiddenMediaRow(nowOn) else null,
        )
    }

    // The cards belong to the "cards" page, which the news page falls back to without Premium News.
    val cards = nowOn && !news
    if (!cards) return
    panel(list, getString(R.string.sec_cards), cardRows)

    list.addView(
        text(getString(R.string.now_cards_info), 13f, m3.onSurfaceVariant).apply {
            setPaddingRelative(
                (24 * dp).roundToInt(),
                (6 * dp).roundToInt(),
                (24 * dp).roundToInt(),
                (12 * dp).roundToInt(),
            )
            tag = "@nowCards"
        },
    )
}

/** Apps the media card was told not to show (from its hold menu), as chips: a tap shows that app's media again. */
private fun SettingsActivity.hiddenMediaRow(enabled: Boolean): View? {
    val hidden = csv(store.data.getString(NOW_MEDIA_HIDDEN, null))
    if (hidden.isEmpty()) return null
    val names = hidden.map { pkg ->
        runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }
            .getOrDefault(pkg)
    }
    val footer = text(getString(R.string.now_media_hidden_info), 13f, m3.onSurfaceVariant)
    return wrappingChipsRow(getString(R.string.now_media_hidden), names, -1, enabled, footer) { i ->
        store.edit { data.putString(NOW_MEDIA_HIDDEN, (hidden - hidden[i]).joinToString(",")) }
        refresh()
    }
}
