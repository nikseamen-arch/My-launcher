package dev.vulcanlauncher.home

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.pageTint
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.semBlur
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
    if (chosen == "news" && !hasNews) "tools" else chosen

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

/** Calendar and system shortcuts. No network, no background polling, no new Android permissions. */
fun MainActivity.buildToolsPage(): NowPanel {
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
    val panel = NowPanel(this, palette)
    val life = lifetime.token()
    val app = applicationContext
    var selected = LocalDate.now()
    var month = YearMonth.from(selected)
    var generation = 0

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

    val root = column().apply {
        setPadding(pad, pad, pad, insets.bottom + pad)
    }
    root.addView(
        row().apply {
            addView(label(getString(R.string.now_tools), 26f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(
                key("⚙", getString(R.string.launcher_settings)) { homeMenus.perform("settings") },
                LinearLayout.LayoutParams(px(48), px(48)),
            )
        },
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad },
    )
    val calendar = card()
    val monthLabel = label("", 17f, ink, true).apply { gravity = Gravity.CENTER }
    val months = column()
    val agenda = card()
    val dayLabel = label("", 16f, ink, true)
    val events = column()

    fun addEvent() {
        val zone = ZoneId.systemDefault()
        val begin = selected.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val end = selected.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        open(
            R.string.tools_add_event,
            Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end),
        )
    }

    agenda.addView(
        row().apply {
            addView(dayLabel, LinearLayout.LayoutParams(0, -2, 1f))
            addView(
                key("+", getString(R.string.tools_add_event), ::addEvent),
                LinearLayout.LayoutParams(px(48), px(48)),
            )
        },
    )
    agenda.addView(events)

    fun refreshAgenda() {
        val request = ++generation
        val day = selected
        dayLabel.text = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
        events.removeAllViews()
        if (!granted(Manifest.permission.READ_CALENDAR)) {
            events.addView(
                key(getString(R.string.now_allow_calendar)) {
                    requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQ_PERMISSION)
                },
                LinearLayout.LayoutParams(-1, -2),
            )
            return
        }
        events.addView(label(getString(R.string.tools_loading), 14f, quiet))
        // Do not touch the Calendar Provider until this page is actually opened.
        if (!panel.isAttachedToWindow) return
        val zone = ZoneId.systemDefault()
        val localStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val localEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        // Android stores all-day events at UTC midnight, not local midnight.
        val utcStart = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val utcEnd = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        toolsWorker.execute {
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
                if (!life() || isDestroyed || !panel.isAttachedToWindow || request != generation) return@runOnUiThread
                events.removeAllViews()
                val found = result.getOrNull()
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

    fun renderMonth() {
        monthLabel.text = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        months.removeAllViews()
        months.addView(row().apply {
            for (day in 0 until 7) {
                val weekday = firstDay.plus(day.toLong()).getDisplayName(TextStyle.SHORT, locale)
                addView(label(weekday, 12f, quiet).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, px(26), 1f))
            }
        })
        for (week in toolsMonthDates(month, firstDay).chunked(7)) {
            months.addView(row().apply {
                for (day in week) {
                    val chosen = day == selected
                    val today = day == LocalDate.now()
                    val cell = label(day.dayOfMonth.toString(), 15f, if (chosen) palette.onPrimaryContainer else if (day.month != month.month) quiet else if (today) accent else ink, today || chosen)
                    cell.apply {
                        gravity = Gravity.CENTER
                        contentDescription = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale))
                        isSelected = chosen
                        if (chosen) background = rounded(palette.primaryContainer, 12 * dp)
                        setOnClickListener {
                            selected = day
                            month = YearMonth.from(day)
                            renderMonth()
                            refreshAgenda()
                        }
                    }
                    addView(cell, LinearLayout.LayoutParams(0, px(44), 1f))
                }
            })
        }
    }

    fun shiftMonth(by: Long) {
        month = month.plusMonths(by)
        selected = month.atDay(minOf(selected.dayOfMonth, month.lengthOfMonth()))
        renderMonth()
        refreshAgenda()
    }
    calendar.addView(row().apply {
        addView(key("‹", getString(R.string.tools_prev_month)) { shiftMonth(-1) }, LinearLayout.LayoutParams(px(48), px(48)))
        addView(monthLabel, LinearLayout.LayoutParams(0, -2, 1f))
        addView(key("›", getString(R.string.tools_next_month)) { shiftMonth(1) }, LinearLayout.LayoutParams(px(48), px(48)))
    })
    calendar.addView(months)
    calendar.addView(key(getString(R.string.wifi_period_today)) {
        selected = LocalDate.now()
        month = YearMonth.from(selected)
        renderMonth()
        refreshAgenda()
    })
    renderMonth()

    val quick = card()
    quick.addView(label(getString(R.string.tools_quick), 17f, ink, true))
    fun setting(labelId: Int, action: String, fallback: String? = null): Pair<Int, () -> Unit> =
        labelId to {
            open(labelId, *listOfNotNull(Intent(action), fallback?.let { Intent(it) }).toTypedArray())
        }
    val shortcuts = listOf(
        setting(R.string.page_wifi, if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIFI_SETTINGS),
        setting(R.string.page_bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
        R.string.action_torch to { homeMenus.perform("torch") },
        setting(R.string.hsv_brightness, Settings.ACTION_DISPLAY_SETTINGS),
        setting(R.string.tools_vpn, Settings.ACTION_VPN_SETTINGS),
        setting(R.string.tools_nfc, if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_NFC else Settings.ACTION_NFC_SETTINGS, Settings.ACTION_NFC_SETTINGS),
        setting(R.string.tools_volume, if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_SOUND_SETTINGS),
        setting(R.string.tools_dnd, "android.settings.ZEN_MODE_SETTINGS", Settings.ACTION_SOUND_SETTINGS),
    )
    for (pair in shortcuts.chunked(2)) {
        quick.addView(row().apply {
            for ((id, action) in pair) {
                val label = getString(id)
                val display = if (id == R.string.action_torch) label else "$label ↗"
                addView(key(display, label, action).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, px(60), 1f).apply {
                    setMargins(px(3), px(5), px(3), px(2))
                })
            }
        })
    }

    fun addCard(to: LinearLayout, view: View) =
        to.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad })
    val wide = resources.configuration.screenWidthDp >= 600
    if (wide) {
        root.addView(row().apply {
            gravity = Gravity.TOP
            addView(column().apply { addCard(this, calendar); addCard(this, agenda) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = pad })
            addView(quick, LinearLayout.LayoutParams(0, -2, 1f))
        })
    } else {
        addCard(root, calendar)
        addCard(root, agenda)
        addCard(root, quick)
    }
    val scroll = ScrollView(this).apply {
        clipToPadding = false
        setPadding(0, insets.top, 0, 0)
        addView(root)
    }
    panel.apply {
        if (glass == null) setBackgroundColor(palette.surface and 0xFFFFFF or 0xF2000000.toInt())
        else {
            val tint = glass.pageTint(viewBlur)
            setBackgroundColor(tint)
            if (viewBlur) semBlur((maxOf(glass.blur, 24) * 2 * dp).toInt(), tint, 0f)
        }
        isClickable = true
        scrollView = scroll
        addView(scroll)
        onFocus = { if (isAttachedToWindow) refreshAgenda() }
        onToolsCalendarPermission = { refreshAgenda() }
        addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { refreshAgenda() }
            override fun onViewDetachedFromWindow(v: View) { generation++ }
        })
    }
    return panel
}
