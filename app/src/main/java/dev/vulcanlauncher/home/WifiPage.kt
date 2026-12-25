package dev.vulcanlauncher.home

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.glassRim
import dev.vulcanlauncher.ui.iconButton
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.pageTint
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.semBlur
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tick
import dev.vulcanlauncher.ui.tint
import dev.vulcanlauncher.ui.tonalButton
import dev.vulcanlauncher.ui.viewBlur
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** WiFi Traffic and its test builds, whichever is installed first in this order. */
private val TRAFFIC = listOf("app.steklo.traffic", "app.steklo.traffic.test", "app.steklo.traffic.debug")
private const val PAGE_KEY = "wifiPage"
private const val HIDDEN_KEY = "wifiHidden"
private const val PERIOD_KEY = "wifiPeriod"
private val PERIODS = listOf("now", "TODAY", "YESTERDAY", "WEEK", "MONTH")
internal val WIFI_BLOCKS = listOf("limit", "apps", "week")

/** Speed and the limit are asked for often; the applications and days only this often. */
private const val QUICK_MS = 3_000L
/** Over Android's 15 seconds: asked oftener, its counters stop refreshing. */
private const val FULL_MS = 16_500L
private val BARS = intArrayOf(0xFFFF5464.toInt(), 0xFF2EE66A.toInt(), 0xFF3AB4FF.toInt(), 0xFFFFB020.toInt())

private val wifiIo = Executors.newSingleThreadExecutor()

private const val TRAFFIC_ACTIVITY = "app.steklo.traffic.ui.MainActivity"
/** How old the kept answer may be before home asks again. */
private const val PREFETCH_MS = 30_000L
/** About three rows: the list isn't squeezed further, the page scrolls instead. */
private const val LIST_MIN_DP = 170

/** The last answer, so the page slides in already filled while the new one is on its way. */
private object WifiCache {
    var data: WifiData? = null
    val apps = HashMap<String, List<WifiApp>>()
    var days: List<Pair<Long, Long>>? = null
    var askedAt = 0L
    val icons = LruCache<String, Drawable>(60)

    fun keep(answer: WifiData, period: String) {
        data = answer
        // "Right now" is only ever right now.
        if (period != "now") answer.apps?.let { apps[period] = it }
        answer.days?.let { days = it }
    }
}

private fun MainActivity.askTraffic(pkg: String, blocks: String, period: String): WifiData? {
    val extras = Bundle().apply {
        putString("blocks", blocks)
        putString("period", period)
    }
    return runCatching {
            contentResolver.call(Uri.parse("content://$pkg.launcher"), "read", null, extras)?.getString("json")
        }
        .getOrNull()
        .let(::parseWifi)
}

/** Asks ahead while home is up, which also has WiFi Traffic running by the time the page is pulled in. */
fun MainActivity.prefetchWifi() {
    if (!wifiPageOn) return
    val now = android.os.SystemClock.elapsedRealtime()
    if (WifiCache.askedAt != 0L && now - WifiCache.askedAt < PREFETCH_MS) return
    val pkg = trafficPackage() ?: return
    WifiCache.askedAt = now
    val period = store.data.getString(PERIOD_KEY, null)?.takeIf { it in PERIODS } ?: "TODAY"
    val blocks = if (period == "now") "week" else "apps,week"
    wifiIo.execute {
        val answer = askTraffic(pkg, blocks, period) ?: return@execute
        runOnUiThread { WifiCache.keep(answer, period) }
    }
}

/** The applications' list: scrolls inside the page's own scroll, at whatever height the page has left for it. */
private class FillScroll(c: Context) : ScrollView(c) {
    var tall = 0

    init {
        isNestedScrollingEnabled = true
        overScrollMode = OVER_SCROLL_NEVER
    }

    override fun onMeasure(w: Int, h: Int) =
        super.onMeasure(w, if (tall > 0) MeasureSpec.makeMeasureSpec(tall, MeasureSpec.EXACTLY) else h)
}

/** The page's scroll: stretches or shrinks [fill] until the blocks shown take exactly the screen. */
private class PageScroll(c: Context, private val min: Int, private val fill: () -> FillScroll?) : ScrollView(c) {
    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, h)
        val list = fill() ?: return
        val page = getChildAt(0) ?: return
        val room = MeasureSpec.getSize(h) - paddingTop - paddingBottom
        val tall = filledHeight(list.measuredHeight, room, page.measuredHeight, min)
        if (tall == list.tall) return
        list.tall = tall
        var view: View? = list
        while (view != null && view !== this) {
            view.forceLayout()
            view = view.parent as? View
        }
        super.onMeasure(w, h)
    }
}

private fun MainActivity.trafficPackage() =
    TRAFFIC.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }

val MainActivity.wifiPageOn
    get() = store.data.getBoolean(PAGE_KEY, false)

/** The Wi-Fi page's blocks the owner switched off. */
val MainActivity.wifiHidden
    get() = csv(store.data.getString(HIDDEN_KEY, null)).toSet()

fun MainActivity.showWifiBlock(block: String, on: Boolean) {
    val off = if (on) wifiHidden - block else wifiHidden + block
    store.data.edit().putString(HIDDEN_KEY, off.joinToString(",")).apply()
}

/** Adds or removes the page to the right of the home screens. */
fun MainActivity.setWifiPage(on: Boolean) {
    store.data.edit().putBoolean(PAGE_KEY, on).apply()
    workspace.onEndPull = if (on) ::pullWifi else null
    prefetchWifi()
    root.tick()
}

fun MainActivity.showWifi(slide: Boolean = true) {
    drawerOrNull?.hide(animate = false)
    val panel = buildWifiPage()
    showOverlay(
        Overlay(OverlayKind.NOW, panel, exit = { done -> panel.exitOut(done) }) {
            chrome.setNowProgress(0f)
            nowAhead.prepare()
        },
    )
    panel.progress = 0f
    if (slide) panel.settle(true)
}

/** Swipe left on the last page: the Wi-Fi page follows the finger in from the right. */
fun MainActivity.pullWifi(px: Float, vx: Float, end: Boolean): Boolean {
    if (!wifiPageOn) return false
    val panel =
        (overlay?.view as? NowPanel)?.takeIf { it.side > 0 }
            ?: if (end) return true
            else {
                showWifi(slide = false)
                overlay!!.view as NowPanel
            }
    val w = maxOf(1, root.width).toFloat()
    val fling = 500 * dp
    if (!end) panel.progress = minOf(1f, px / w) else panel.settle(vx < -fling || vx < fling && px > w / 4)
    return true
}

private class Ring(c: Context, private val percent: Int, private val track: Int, private val fill: Int) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        val stroke = width * 0.1f
        paint.strokeWidth = stroke
        val to = width - stroke / 2
        paint.color = track
        canvas.drawArc(stroke / 2, stroke / 2, to, to, 0f, 360f, false, paint)
        paint.color = fill
        canvas.drawArc(stroke / 2, stroke / 2, to, to, -90f, 3.6f * percent, false, paint)
    }
}

/** The Wi-Fi page: the day's limit and speed, who uses the network, the week. All numbers are WiFi Traffic's. */
fun MainActivity.buildWifiPage(): NowPanel {
    val m3 = surfacePalette("now")
    val glass = glassFor("news")
    val ink = glass?.ink ?: m3.onSurface
    val quiet = glass?.inkQuiet ?: m3.onSurfaceVariant
    val accent = glass?.inkAccent ?: m3.primary
    val faint = ink and 0xFFFFFF or 0x2E000000
    val radius = (glass?.radius ?: 22) * dp
    val pad = (16 * dp).toInt()
    val alive = lifetime.token()
    val units =
        listOf(R.string.wifi_unit_b, R.string.wifi_unit_kb, R.string.wifi_unit_mb, R.string.wifi_unit_gb)
            .map(::getString)
    val locale = resources.configuration.locales[0] ?: Locale.getDefault()

    fun size(bytes: Long): String = byteParts(bytes, locale).let { (number, unit) -> number + " " + units[unit] }

    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val updated = text("", 14f, quiet)
    fun savedPeriod() = store.data.getString(PERIOD_KEY, null)?.takeIf { it in PERIODS } ?: "TODAY"
    var latest = WifiCache.data
    var apps = WifiCache.apps[savedPeriod()]
    var waiting = false
    var days = WifiCache.days
    var problem = 0

    fun hidden() = wifiHidden
    fun period() = savedPeriod()

    fun card(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass?.let { glassPane(it, radius, it.tint(true)) } ?: rounded(m3.surfaceContainer, radius)
            glass?.let { foreground = glassRim(it, radius) }
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad * 3 / 4 }
        }

    fun bar(share: Float, color: Int) =
        LinearLayout(this).apply {
            background = rounded(faint, 3 * dp)
            addView(
                View(context).apply { background = rounded(color, 3 * dp) },
                LinearLayout.LayoutParams(0, -1, share.coerceIn(0.01f, 1f)),
            )
            weightSum = 1f
        }

    fun message(s: Int, action: Pair<Int, () -> Unit>?) =
        card().apply {
            addView(text(getString(s), 16f, ink))
            action?.let { (label, run) ->
                addView(
                    LinearLayout(context).apply { addView(tonalButton(getString(label), m3, run)) },
                    LinearLayout.LayoutParams(-2, -2).apply { topMargin = pad * 3 / 4 },
                )
            }
        }

    fun openTraffic() {
        val intent = trafficPackage()?.let(packageManager::getLaunchIntentForPackage) ?: return
        runCatching { startActivity(intent) }
    }

    var listScroll: FillScroll? = null

    fun openApp(app: WifiApp) {
        val pkg = trafficPackage() ?: return
        val period = savedPeriod().takeUnless { it == "now" } ?: "TODAY"
        val intent =
            Intent("usage")
                .setComponent(ComponentName(pkg, TRAFFIC_ACTIVITY))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("uid", app.uid)
                .putExtra("period", period)
        runCatching { startActivity(intent) }
    }

    fun appInfo(pkg: String) {
        val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
    }

    /** The icon from the kept ones, else loaded off the main thread; a grey square if the app can't be seen. */
    fun appIcon(view: ImageView, pkg: String) {
        val kept = WifiCache.icons[pkg]
        if (kept != null) return view.setImageDrawable(kept)
        view.background = rounded(faint, 8 * dp)
        if (pkg.isEmpty()) return
        wifiIo.execute {
            val icon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull() ?: return@execute
            runOnUiThread {
                WifiCache.icons.put(pkg, icon)
                view.background = null
                view.setImageDrawable(icon)
            }
        }
    }

    fun limitCard(d: WifiData) =
        card().apply {
            val left = if (d.known) size((d.limit - d.used).coerceAtLeast(0)) else "—"
            val percent = if (d.known) percentLeft(d.limit, d.used) else 0
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    val side = (104 * dp).toInt()
                    addView(
                        FrameLayout(context).apply {
                            addView(Ring(context, percent, faint, accent), side, side)
                            addView(
                                text("$percent%", 22f, ink, medium = true).apply { gravity = Gravity.CENTER },
                                FrameLayout.LayoutParams(side, side),
                            )
                        },
                    )
                    addView(
                        LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(pad, 0, 0, 0)
                            addView(text(getString(R.string.wifi_left), 14f, quiet))
                            addView(text(left, 30f, ink, medium = true))
                            addView(text(getString(R.string.wifi_of, size(d.limit), size(d.used)), 13f, quiet))
                        },
                        LinearLayout.LayoutParams(0, -2, 1f),
                    )
                },
            )
            addView(
                text(getString(R.string.wifi_speed, size(d.rx), size(d.tx)), 16f, ink, medium = true)
                    .apply { setPadding(0, pad * 3 / 4, 0, 0) },
            )
        }

    fun appsCard() =
        card().apply {
            val now = period() == "now"
            addView(text(getString(R.string.wifi_apps), 15f, accent, medium = true))
            if (now) addView(text(getString(R.string.wifi_now_info), 13f, quiet))
            val rows = apps
            val items = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            when {
                waiting -> items.addView(text(getString(R.string.wifi_waiting), 15f, ink).apply { setPadding(0, pad / 2, 0, 0) })
                rows == null -> items.addView(text(getString(R.string.news_loading), 15f, quiet))
                rows.isEmpty() ->
                    items.addView(
                        text(getString(if (now) R.string.wifi_quiet else R.string.wifi_empty), 15f, ink)
                            .apply { setPadding(0, pad / 2, 0, 0) },
                    )
                else -> {
                    val top = maxOf(1L, rows.first().bytes)
                    rows.forEachIndexed { i, app ->
                        items.addView(
                            LinearLayout(context).apply {
                                gravity = Gravity.CENTER_VERTICAL
                                setPadding(0, pad * 5 / 8, 0, 0)
                                if (app.uid != NO_UID) {
                                    background = pressable(null, 8 * dp, ink)
                                    setOnClickListener { openApp(app) }
                                }
                                addView(
                                    ImageView(context).apply {
                                        appIcon(this, app.pkg)
                                        // As in WiFi Traffic: the icon opens Android's page of the application.
                                        if (app.pkg.isNotEmpty()) setOnClickListener { appInfo(app.pkg) }
                                    },
                                    LinearLayout.LayoutParams((32 * dp).toInt(), (32 * dp).toInt()),
                                )
                                addView(
                                    LinearLayout(context).apply {
                                        orientation = LinearLayout.VERTICAL
                                        setPadding(pad * 3 / 4, 0, 0, 0)
                                        addView(
                                            LinearLayout(context).apply {
                                                addView(
                                                    text(app.name, 15f, ink).apply {
                                                        maxLines = 1
                                                        ellipsize = TextUtils.TruncateAt.END
                                                    },
                                                    LinearLayout.LayoutParams(0, -2, 1f),
                                                )
                                                addView(text(size(app.bytes), 14f, quiet))
                                            },
                                        )
                                        addView(
                                            bar(app.bytes.toFloat() / top, BARS[i % BARS.size]),
                                            LinearLayout.LayoutParams(-1, (5 * dp).toInt()).apply {
                                                topMargin = (4 * dp).toInt()
                                            },
                                        )
                                    },
                                    LinearLayout.LayoutParams(0, -2, 1f),
                                )
                            },
                        )
                    }
                }
            }
            addView(
                FillScroll(context).apply {
                    addView(items)
                    listScroll = this
                },
            )
        }

    fun weekCard(list: List<Pair<Long, Long>>) =
        card().apply {
            addView(text(getString(R.string.wifi_week), 15f, accent, medium = true))
            val top = maxOf(1L, list.maxOf { it.second })
            addView(
                LinearLayout(context).apply {
                    list.forEachIndexed { i, (at, bytes) ->
                        addView(
                            LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
                                contentDescription = size(bytes)
                                addView(
                                    View(context).apply {
                                        background = rounded(if (i == list.lastIndex) accent else faint, 6 * dp)
                                    },
                                    LinearLayout.LayoutParams(
                                        (20 * dp).toInt(),
                                        maxOf((4 * dp).toInt(), (80 * dp * bytes / top).toInt()),
                                    ),
                                )
                                addView(
                                    text(DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY), 12f, quiet),
                                )
                            },
                            LinearLayout.LayoutParams(0, (112 * dp).toInt(), 1f),
                        )
                    }
                },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 2 },
            )
        }

    var reload: () -> Unit = {}
    val chips = LinearLayout(this)
    val chipBar =
        HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chips)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad * 3 / 4 }
        }

    // Each block is rebuilt only when what it shows has changed, so the list keeps its place and nothing blinks.
    val shown = HashMap<String, Any?>()
    val slots = listOf("message", "limit", "apps", "week", "open").associateWith {
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    }
    slots.values.forEach { body.addView(it) }

    fun slot(name: String, key: Any?, fill: LinearLayout.() -> Unit) {
        if (shown.containsKey(name) && shown[name] == key) return
        shown[name] = key
        slots.getValue(name).run {
            removeAllViews()
            fill()
        }
    }

    fun show() {
        val d = latest
        val off = hidden()
        val note =
            when {
                problem != 0 -> problem
                d != null && !d.access -> R.string.wifi_no_access
                else -> 0
            }
        slot("message", note) {
            if (note != 0)
                addView(
                    message(note, if (note == R.string.wifi_missing) null else R.string.wifi_open to ::openTraffic),
                )
        }
        val usable = d?.takeIf { problem == 0 }
        val limit = usable?.takeIf { "limit" !in off }
        slot("limit", limit?.let { listOf(it.known, it.limit, it.used, it.rx, it.tx) }) {
            limit?.let { addView(limitCard(it)) }
        }
        val list = usable != null && usable.access && "apps" !in off
        slot("apps", if (list) listOf(period(), apps, waiting) else null) {
            if (!list) {
                listScroll = null
                return@slot
            }
            val names =
                listOf(
                        R.string.wifi_period_now,
                        R.string.wifi_period_today,
                        R.string.wifi_period_yesterday,
                        R.string.wifi_period_week,
                        R.string.wifi_period_month,
                    )
                    .map(::getString)
            chips.removeAllViews()
            PERIODS.forEachIndexed { i, key ->
                val chosen = key == period()
                val pill =
                    if (glass != null) glassPill(glass, chosen)
                    else rounded(if (chosen) m3.secondaryContainer else m3.surfaceContainer, 19 * dp)
                chips.addView(
                    text(names[i], 15f, if (chosen && glass == null) m3.onSecondaryContainer else ink, medium = chosen).apply {
                        gravity = Gravity.CENTER
                        setPadding(pad * 9 / 8, 0, pad * 9 / 8, 0)
                        background = pressable(pill, 19 * dp, ink)
                        isSelected = chosen
                        setOnClickListener {
                            if (key == period()) return@setOnClickListener
                            store.data.edit().putString(PERIOD_KEY, key).apply()
                            apps = WifiCache.apps[key]
                            waiting = false
                            listScroll = null
                            show()
                            reload()
                        }
                    },
                    LinearLayout.LayoutParams(-2, (38 * dp).toInt()).apply { marginEnd = pad / 2 },
                )
            }
            (chipBar.parent as? android.view.ViewGroup)?.removeView(chipBar)
            addView(chipBar)
            val at = listScroll?.scrollY ?: 0
            val tall = listScroll?.tall ?: 0
            listScroll = null
            addView(appsCard())
            // The same height at once, so a refresh doesn't make the page jump.
            listScroll?.tall = tall
            listScroll?.let { scroll -> scroll.post { scroll.scrollTo(0, at) } }
        }
        val week = days?.takeIf { usable != null && usable.access && "week" !in off }
        slot("week", week) { week?.let { addView(weekCard(it)) } }
        slot("open", usable != null) {
            if (usable == null) return@slot
            gravity = Gravity.CENTER
            addView(
                LinearLayout(context).apply { addView(tonalButton(getString(R.string.wifi_open), m3) { openTraffic() }) },
                LinearLayout.LayoutParams(-2, -2),
            )
        }
    }

    var asking = false
    var lastFull = 0L
    fun load(full: Boolean) {
        val pkg = trafficPackage()
        if (pkg == null) {
            problem = R.string.wifi_missing
            show()
            return
        }
        if (asking) return
        asking = true
        val blocks = if (full) (WIFI_BLOCKS - hidden().toSet()).joinToString(",") else ""
        val chosen = period()
        if (full) lastFull = android.os.SystemClock.elapsedRealtime()
        wifiIo.execute {
            val data = askTraffic(pkg, blocks, chosen)
            runOnUiThread {
                asking = false
                if (!alive()) return@runOnUiThread
                // An older WiFi Traffic has no such provider and answers nothing.
                problem = if (data == null) R.string.wifi_old else 0
                if (data != null) {
                    WifiCache.keep(data, chosen)
                    latest = data
                    if (full && chosen == period()) {
                        apps = data.apps
                        waiting = data.waiting
                    }
                    data.days?.let { days = it }
                    updated.text =
                        getString(R.string.wifi_updated, android.text.format.DateFormat.getTimeFormat(this).format(Date()))
                }
                show()
                // The period was switched while this answer was on its way.
                if (chosen != period()) reload()
            }
        }
    }
    reload = { load(true) }

    fun configure() {
        val names =
            arrayOf(
                getString(R.string.wifi_block_limit),
                getString(R.string.wifi_block_apps),
                getString(R.string.wifi_block_week),
            )
        val off = hidden().toMutableSet()
        sheet()
            .setTitle(R.string.wifi_configure)
            .setMultiChoiceItems(names, BooleanArray(WIFI_BLOCKS.size) { WIFI_BLOCKS[it] !in off }) { _, i, on ->
                showWifiBlock(WIFI_BLOCKS[i], on)
                if (on) off -= WIFI_BLOCKS[i] else off += WIFI_BLOCKS[i]
                show()
                reload()
            }
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.wifi_remove) { _, _ ->
                setWifiPage(false)
                closeOverlay()
            }
            .show()
    }

    val list =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, insets.bottom + pad)
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad / 4, pad / 2, 0, pad * 3 / 4)
                    addView(
                        LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(text(getString(R.string.wifi_title), 30f, ink, medium = true))
                            addView(updated)
                        },
                        LinearLayout.LayoutParams(0, -2, 1f),
                    )
                    addView(iconButton("settings", getString(R.string.wifi_configure), ink) { configure() })
                },
            )
            addView(body)
        }

    // Asks while the page is on screen, and stops when it's covered or gone.
    val ticker =
        object : View(this) {
            private val tick =
                object : Runnable {
                    override fun run() {
                        if (!alive()) return
                        load(android.os.SystemClock.elapsedRealtime() - lastFull >= FULL_MS)
                        postDelayed(this, QUICK_MS)
                    }
                }

            override fun onWindowVisibilityChanged(visibility: Int) {
                super.onWindowVisibilityChanged(visibility)
                removeCallbacks(tick)
                if (visibility == VISIBLE) {
                    lastFull = 0L
                    post(tick)
                }
            }

            override fun onDetachedFromWindow() {
                removeCallbacks(tick)
                super.onDetachedFromWindow()
            }
        }

    show()

    return NowPanel(this, m3, side = 1).apply {
        if (glass == null) setBackgroundColor(m3.surface and 0xFFFFFF or 0xF2000000.toInt())
        else {
            val tint = glass.pageTint(viewBlur)
            setBackgroundColor(tint)
            if (viewBlur) semBlur((maxOf(glass.blur, 24) * 2 * dp).toInt(), tint, 0f)
        }
        isClickable = true
        addView(
            PageScroll(context, (LIST_MIN_DP * dp).toInt()) { listScroll }.apply {
                setPadding(0, insets.top, 0, 0)
                addView(list)
            },
        )
        addView(ticker, 0, 0)
    }
}
