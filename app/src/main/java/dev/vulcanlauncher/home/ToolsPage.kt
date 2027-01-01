package dev.vulcanlauncher.home

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.graphics.Typeface
import android.os.CancellationSignal
import android.provider.CalendarContract
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.RadioGroup
import android.widget.RadioButton
import android.widget.Switch
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tint
import dev.vulcanlauncher.ui.viewBlur
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Preserve the chosen News page even if the companion app is temporarily absent. */
internal fun toolsPageContent(chosen: String, hasNews: Boolean): String =
    when {
        chosen == "off" -> "off"
        chosen == "news" && hasNews -> "news"
        else -> "tools"
    }

/** A stable six-week grid, starting on the locale's first weekday. */
internal fun toolsMonthDates(month: YearMonth, firstDay: DayOfWeek): List<LocalDate> {
    val first = month.atDay(1)
    val offset = (first.dayOfWeek.value - firstDay.value + 7) % 7
    val start = first.minusDays(offset.toLong())
    return List(42) { start.plusDays(it.toLong()) }
}

internal fun toolsEventOverlaps(begin: Long, end: Long, dayStart: Long, dayEnd: Long): Boolean =
    if (end > begin) begin < dayEnd && end > dayStart else begin >= dayStart && begin < dayEnd

private data class ToolsEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

private val toolsWorker = Executors.newSingleThreadExecutor()

internal const val TOOLS_SIZE = "toolsCalendarSize"
internal const val TOOLS_HIDDEN = "toolsHiddenCards"
internal val TOOLS_SECTIONS = listOf("calendar", "events", "search", "media", "frequent", "apps", "contacts", "widgets")
/** In [TOOLS_HIDDEN] once the frequent apps have a switch of their own; before, "apps" hid them too. */
private const val TOOLS_SPLIT = "split"
internal data class ToolsConfig(val size: String, val hidden: Set<String>) {
    fun shows(key: String) = key !in hidden

    /** Custom cards obey the same visibility choices as the built-in cards, without deleting their saved data. */
    fun showsCard(card: Item) = shows(
        when {
            card.action == NOW_SEARCH -> "search"
            card.isWidget -> "widgets"
            else -> "apps"
        },
    )
}
internal fun toolsConfig(size: String?, hidden: String?): ToolsConfig {
    val stored = hidden?.split(',')
    val off = stored?.filter { it in TOOLS_SECTIONS }?.toSet() ?: setOf("contacts")
    return ToolsConfig(
        size?.takeIf { it in listOf("mini", "medium", "maxi") } ?: "medium",
        if (stored != null && TOOLS_SPLIT !in stored && "apps" in off) off + "frequent" else off,
    )
}

/** What [TOOLS_HIDDEN] keeps for these [hidden] sections. */
internal fun toolsHiddenValue(hidden: List<String>) = (hidden + TOOLS_SPLIT).joinToString(",")

internal fun MainActivity.toolsConfig(): ToolsConfig {
    val hidden = store.data.getString(TOOLS_HIDDEN, null) ?: listOf(
        "media" to "nowMedia", "apps" to "nowApps", "contacts" to "nowContacts",
    ).filterNot { looks.on(it.second) }.joinToString(",") { it.first }
    return toolsConfig(store.data.getString(TOOLS_SIZE, null), hidden)
}

internal fun toolsDates(day: LocalDate, firstDay: DayOfWeek, size: String): List<LocalDate> {
    if (size != "mini") return toolsMonthDates(YearMonth.from(day), firstDay)
    val offset = (day.dayOfWeek.value - firstDay.value + 7) % 7
    val start = day.minusDays(offset.toLong())
    return List(7) { start.plusDays(it.toLong()) }
}

private fun MainActivity.showToolsSettings(config: ToolsConfig) {
    val body = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val p = (16 * dp).toInt()
        setPadding(p, p, p, p)
    }
    body.addView(text(getString(R.string.tools_calendar_size), 16f, m3.onSurface, medium = true))
    val sizes = listOf("mini", "medium", "maxi")
    val group = RadioGroup(this).apply {
        orientation = if (resources.configuration.fontScale >= 1.4f || resources.configuration.screenWidthDp < 340)
            LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    }
    val sizeLabels = listOf(R.string.tools_size_mini, R.string.tools_size_medium, R.string.tools_size_maxi)
    val ids = sizes.mapIndexed { index, size ->
        RadioButton(this).apply {
            id = View.generateViewId()
            text = getString(sizeLabels[index])
            group.addView(this)
            if (size == config.size) group.check(id)
        }.id
    }
    body.addView(group)
    val labels = listOf(R.string.badge_sample_calendar, R.string.set_nowCalendar, R.string.sec_search_bar,
        R.string.now_media, R.string.now_frequent, R.string.now_card_apps, R.string.now_favourites, R.string.widgets)
    val toggles = TOOLS_SECTIONS.zip(labels).map { (key, title) ->
        key to Switch(this).apply {
            text = getString(title)
            isChecked = config.shows(key)
            minHeight = (48 * dp).toInt()
            body.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    }
    sheet()
        .setTitle(R.string.tools_page_settings)
        .setView(ScrollView(this).apply { addView(body) })
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(R.string.done) { _, _ ->
            val size = sizes.getOrElse(ids.indexOf(group.checkedRadioButtonId)) { "medium" }
            val hidden = toggles.filterNot { it.second.isChecked }.map { it.first }
            store.edit {
                data.putString(TOOLS_SIZE, size)
                data.putString(TOOLS_HIDDEN, toolsHiddenValue(hidden))
            }
            reopenNow()
        }
        .show()
}

/** Stable calendar header and agenda in the original scrollable cards page. */
internal fun MainActivity.addToolsHeader(panel: NowPanel, root: LinearLayout, config: ToolsConfig) {
    val palette = surfacePalette("now")
    val glass = glassFor("news")
    val ink = glass?.ink ?: palette.onSurface
    val quiet = glass?.inkQuiet ?: palette.onSurfaceVariant
    val accent = glass?.inkAccent ?: palette.primary
    val radius = (glass?.radius ?: 22) * dp
    fun px(n: Int) = (n * dp).toInt()
    val pad = px(12)
    val locale = Locale.getDefault()
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val life = lifetime.token()
    val app = applicationContext
    var selected = panel.toolsDay ?: LocalDate.now()
    var month = YearMonth.from(selected)
    var generation = 0
    var query: CancellationSignal? = null
    var agendaDay = selected
    var rendered: Pair<LocalDate, List<ToolsEvent>?>? = null
    var permissionShown = false

    fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun row() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    fun card() = column().apply {
        background = glass?.let { glassPane(it, radius, it.tint(viewBlur)) }
            ?: rounded(palette.surfaceContainer, radius)
        setPadding(pad, pad, pad, pad)
    }
    fun label(value: CharSequence, size: Float, color: Int = ink, bold: Boolean = false) =
        text(value, size, color, medium = bold)
    fun key(value: CharSequence, description: CharSequence = value, action: () -> Unit) =
        label(value, 16f, accent, true).apply {
            gravity = Gravity.CENTER
            contentDescription = description
            minHeight = px(48)
            setPadding(px(4), 0, px(4), 0)
            background = rounded(palette.surfaceHigh, 12 * dp)
            setOnClickListener { action() }
        }
    fun open(labelId: Int, vararg intents: Intent) {
        if (intents.none { intent -> runCatching { startActivity(intent) }.isSuccess })
            toast(R.string.cant_open, getString(labelId))
    }

    val calendar = card()
    val monthLabel = label("", 17f, ink, true).apply { gravity = Gravity.CENTER }
    val months = column()
    val agenda = card()
    val dayLabel = label("", 16f, ink, true).apply {
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    val events = column()
    val eventScroll = ScrollView(this).apply {
        isNestedScrollingEnabled = true
        isVerticalScrollBarEnabled = true
        addView(events)
    }
    dayLabel.text = agendaDay.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
    events.addView(label(getString(R.string.tools_loading), 14f, quiet))

    fun addEvent() {
        val zone = ZoneId.systemDefault()
        val begin = agendaDay.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val end = agendaDay.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        open(
            R.string.tools_add_event,
            Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end),
        )
    }

    val headerHeight = px((48 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
    agenda.addView(
        row().apply {
            addView(dayLabel, LinearLayout.LayoutParams(0, -2, 1f))
            addView(
                key("+", getString(R.string.tools_add_event), ::addEvent),
                LinearLayout.LayoutParams(px(48), px(48)),
            )
        },
        LinearLayout.LayoutParams(-1, headerHeight),
    )
    // A fixed viewport keeps the lower card stationary for empty, loading and multiple-event days.
    val agendaHeight = px(((if (config.size == "maxi") 64 else 48) * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
    agenda.addView(eventScroll, LinearLayout.LayoutParams(-1, agendaHeight))

    fun refreshAgenda() {
        if (!config.shows("events")) return
        val request = ++generation
        val day = selected
        query?.cancel()
        query = null
        if (!granted(Manifest.permission.READ_CALENDAR)) {
            agendaDay = day
            dayLabel.text = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
            if (!permissionShown) {
                permissionShown = true
                rendered = null
                events.removeAllViews()
                events.addView(
                    key(getString(R.string.now_allow_calendar)) {
                        requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQ_PERMISSION)
                    },
                    LinearLayout.LayoutParams(-1, -2),
                )
            }
            return
        }
        // Keep the previous date and its events together until the next result is ready.
        // Never insert a transient loading row or resize the viewport between requests.
        if (!panel.isAttachedToWindow) return
        val signal = CancellationSignal()
        query = signal
        val zone = ZoneId.systemDefault()
        val localStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val localEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        // Android stores all-day events at UTC midnight, not local midnight.
        val utcStart = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val utcEnd = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        toolsWorker.execute {
            if (signal.isCanceled) return@execute
            val result = runCatching {
                val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
                    ContentUris.appendId(this, minOf(localStart, utcStart))
                    ContentUris.appendId(this, maxOf(localEnd, utcEnd))
                }.build()
                val found = ArrayList<ToolsEvent>()
                app.contentResolver.query(
                    uri,
                    arrayOf(
                        CalendarContract.Instances.EVENT_ID,
                        CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.END,
                        CalendarContract.Instances.ALL_DAY,
                    ),
                    "${CalendarContract.Instances.VISIBLE}=1 AND ${CalendarContract.Instances.SELF_ATTENDEE_STATUS}!=${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED}",
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC",
                    signal,
                )?.use { cursor ->
                    while (cursor.moveToNext() && found.size < 30) {
                        val begin = cursor.getLong(2)
                        val end = cursor.getLong(3)
                        val allDay = cursor.getInt(4) == 1
                        if (toolsEventOverlaps(begin, end, if (allDay) utcStart else localStart, if (allDay) utcEnd else localEnd))
                            found += ToolsEvent(cursor.getLong(0), cursor.getString(1).orEmpty(), begin, end, allDay)
                    }
                } ?: error("No calendar provider")
                found
            }
            runOnUiThread {
                if (!life() || isDestroyed || !panel.isAttachedToWindow || request != generation || signal.isCanceled) return@runOnUiThread
                query = null
                val found = result.getOrNull()
                val snapshot = day to found
                if (!permissionShown && rendered == snapshot) return@runOnUiThread
                permissionShown = false
                rendered = snapshot
                agendaDay = day
                dayLabel.text = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
                events.removeAllViews()
                eventScroll.scrollTo(0, 0)
                if (found == null) {
                    events.addView(label(getString(R.string.tools_calendar_unavailable), 14f, quiet))
                } else if (found.isEmpty()) {
                    events.addView(label(getString(R.string.tools_no_events), 14f, quiet))
                } else {
                    val time = android.text.format.DateFormat.getTimeFormat(this)
                    for (event in found) {
                        val whenText = if (event.allDay) getString(R.string.tools_all_day)
                            else time.format(Date(event.begin)) + " – " + time.format(Date(event.end))
                        events.addView(
                            column().apply {
                                minimumHeight = px(48)
                                setPadding(px(6), px(6), px(6), px(6))
                                addView(label(event.title.ifBlank { getString(R.string.tools_event) }, 15f, ink, true))
                                addView(label(whenText, 13f, quiet))
                                setOnClickListener {
                                    open(
                                        R.string.tools_event,
                                        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
                                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
                                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    val cells = ArrayList<TextView>(42)
    var visibleDates = toolsDates(selected, firstDay, config.size)
    fun renderMonth() {
        val monthText = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        if (monthLabel.text.toString() != monthText) monthLabel.text = monthText
        visibleDates = toolsDates(selected, firstDay, config.size)
        panel.toolsDay = selected
        val today = LocalDate.now()
        cells.forEachIndexed { index, cell ->
            val day = visibleDates[index]
            val chosen = day == selected
            val isToday = day == today
            val color = if (chosen) palette.onPrimaryContainer else if (day.month != month.month) quiet else if (isToday) accent else ink
            val number = day.dayOfMonth.toString()
            if (cell.text.toString() != number) cell.text = number
            if (cell.currentTextColor != color) cell.setTextColor(color)
            val bold = isToday || chosen
            if (cell.tag != bold) {
                cell.typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
                cell.tag = bold
            }
            if (cell.isSelected != chosen) {
                cell.isSelected = chosen
                cell.background = if (chosen) rounded(palette.primaryContainer, 12 * dp) else null
            }
            cell.contentDescription = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale))
        }
    }

    months.addView(row().apply {
        for (day in 0 until 7) {
            val weekday = firstDay.plus(day.toLong()).getDisplayName(TextStyle.SHORT, locale)
            addView(label(weekday, 12f, quiet).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, px(26), 1f))
        }
    })
    repeat(if (config.size == "mini") 1 else 6) { week ->
        months.addView(row().apply {
            repeat(7) { weekday ->
                val index = week * 7 + weekday
                val cell = label("", 15f).apply {
                    gravity = Gravity.CENTER
                    setOnClickListener {
                        val day = visibleDates[index]
                        if (day != selected) {
                            selected = day
                            month = YearMonth.from(day)
                            renderMonth()
                            refreshAgenda()
                        }
                    }
                }
                cells += cell
                val cellHeight = if (config.size == "maxi") 44 else 32
                addView(cell, LinearLayout.LayoutParams(0, px((cellHeight * resources.configuration.fontScale.coerceAtLeast(1f)).toInt()), 1f))
            }
        })
    }

    fun shiftMonth(by: Long) {
        selected = if (config.size == "mini") selected.plusWeeks(by) else selected.plusMonths(by)
        month = YearMonth.from(selected)
        renderMonth()
        refreshAgenda()
    }
    calendar.addView(row().apply {
        addView(key("‹", getString(if (config.size == "mini") R.string.tools_prev_week else R.string.tools_prev_month)) { shiftMonth(-1) }, LinearLayout.LayoutParams(px(48), px(48)))
        addView(monthLabel, LinearLayout.LayoutParams(0, -2, 1f))
        addView(key("›", getString(if (config.size == "mini") R.string.tools_next_week else R.string.tools_next_month)) { shiftMonth(1) }, LinearLayout.LayoutParams(px(48), px(48)))
    })
    calendar.addView(months)
    if (config.size == "maxi") calendar.addView(key(getString(R.string.wifi_period_today)) {
        selected = LocalDate.now()
        month = YearMonth.from(selected)
        renderMonth()
        refreshAgenda()
    })
    renderMonth()

    fun addCard(view: View) =
        root.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad })
    val gear = key("⚙", getString(R.string.tools_page_settings)) { showToolsSettings(config) }
    // Keep Settings reachable even if both calendar and events are disabled.
    if (config.shows("calendar")) {
        if (resources.configuration.screenWidthDp < 360 || resources.configuration.fontScale > 1.2f) {
            calendar.addView(row().apply {
                gravity = Gravity.END
                addView(gear, LinearLayout.LayoutParams(px(48), px(48)))
            }, 0)
        } else {
            (calendar.getChildAt(0) as LinearLayout).addView(gear, LinearLayout.LayoutParams(px(48), px(48)))
        }
        addCard(calendar)
    } else {
        addCard(row().apply {
            gravity = Gravity.END
            addView(gear, LinearLayout.LayoutParams(px(48), px(48)))
        })
    }
    if (config.shows("events")) addCard(agenda)
    panel.apply {
        onFocus = { if (isAttachedToWindow) { renderMonth(); refreshAgenda() } }
        onToolsCalendarPermission = { refreshAgenda() }
        addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { refreshAgenda() }
            override fun onViewDetachedFromWindow(v: View) {
                generation++
                query?.cancel()
                query = null
            }
        })
    }
}
