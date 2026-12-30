package dev.vulcanlauncher.home

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.net.Uri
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
import android.widget.TextView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.ui.chosenFill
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
import dev.vulcanlauncher.ui.tint
import dev.vulcanlauncher.ui.viewBlur
import java.util.concurrent.Executors

private const val NEWS_PACKAGE = "com.premiumnews.reader"
private const val NEWS_ACTIVITY = "com.premiumnews.dashboard.MainActivity"
private const val NEWS_EXTRA_ID = "news_id"
private const val NEWS_EXTRA_FROM_LAUNCHER = "from_launcher"

/** Premium News 1.9.0: a story in a see-through window at the place it's given, over this page. */
private const val NEWS_WINDOW = "com.premiumnews.dashboard.LauncherReaderActivity"

/** The mark of a story not read yet, the blue Premium News uses for it. */
private const val NEW_BLUE = 0xFF348CFA.toInt()
private val NEWS_URI: Uri = Uri.parse("content://$NEWS_PACKAGE.feed")

/** The last feed and its pictures, so the page opens filled while the new one loads. */
private object NewsCache {
    var stories: List<Story> = emptyList()
    var state: NewsState? = null
    var category: String? = null
    val images = LruCache<String, Bitmap>(30)
    val io = Executors.newFixedThreadPool(2)
}

/** Whether an installed Premium News offers the feed (1.8.0 or later). */
fun MainActivity.newsAvailable(): Boolean = packageManager.resolveContentProvider("$NEWS_PACKAGE.feed", 0) != null

/** The news page: the latest story, the AI summaries and the list, all read from Premium News. */
fun MainActivity.buildNewsPage(): NowPanel {
    val m3 = surfacePalette("now")
    val glass = glassFor("news")
    val ink = glass?.ink ?: m3.onSurface
    val quiet = glass?.inkQuiet ?: m3.onSurfaceVariant
    val accent = glass?.inkAccent ?: m3.primary
    val radius = (glass?.radius ?: 22) * dp
    val pad = (16 * dp).toInt()
    val alive = lifetime.token()
    val list =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, pad / 2, 0, insets.bottom + pad)
        }
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    // Kept while the stories under it change, so it stays scrolled where it was.
    val bar =
        HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(pad, 0, pad, pad)
        }
    val status = text(getString(R.string.news_loading), 14f, quiet)
    val lamp = LampView(this)
    // When refresh was tapped, and what the feed's last update was then: yellow until a newer one comes.
    var askedAt = 0L
    var askedAfter = 0L
    var working = false
    var next: Runnable? = null
    var expanded = false
    var panel: NowPanel? = null
    // Unfolded (or a tablet): the lead and the summary stay put and only the list scrolls. A phone held sideways is
    // wide too, but too low for that.
    val wide = resources.configuration.run { screenWidthDp >= 600 && screenHeightDp >= 600 }

    // The list that alone scrolls on a wide screen: kept while its stories change, so it stays where it was, and its
    // place on screen is where a story's window opens.
    val scrolling =
        ScrollView(this).apply {
            clipToPadding = false
            setPadding(0, 0, 0, insets.bottom + pad)
        }

    /** The story over the list; false if this Premium News has no window for it. */
    fun openWindow(id: String): Boolean {
        val at = IntArray(2).also(scrolling::getLocationOnScreen)
        if (!scrolling.isAttachedToWindow || scrolling.width == 0) return false
        val intent =
            Intent()
                .setComponent(ComponentName(NEWS_PACKAGE, NEWS_WINDOW))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(NEWS_EXTRA_ID, id)
                .putExtra("window_left", at[0])
                .putExtra("window_top", at[1])
                .putExtra("window_right", at[0] + scrolling.width)
                .putExtra("window_bottom", at[1] + scrolling.height - insets.bottom - pad / 4)
        val still = android.app.ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        return runCatching { startActivity(intent, still) }.isSuccess
    }

    fun openApp(id: String?) {
        val intent =
            Intent()
                .setComponent(ComponentName(NEWS_PACKAGE, NEWS_ACTIVITY))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Back from the story then comes back to this page (Premium News 1.8.1).
        id?.let { intent.putExtra(NEWS_EXTRA_ID, it).putExtra(NEWS_EXTRA_FROM_LAUNCHER, true) }
        runCatching { startActivity(intent) }
    }

    fun open(id: String?) {
        if (wide && id != null && openWindow(id)) return
        val story = if (wide) null else NewsCache.stories.firstOrNull { it.id == id }
        val digest = NewsCache.state?.digest == true
        if (story != null && openArticle(NEWS_PACKAGE, NEWS_URI, story, digest) { openApp(id) }) return
        openApp(id)
    }

    /** The story's picture; [height] 0 is half its width, a little less when the summary has to fit under it. */
    fun picture(story: Story, width: Int, height: Int, corner: Float): ImageView =
        object : ImageView(this) {
            override fun onMeasure(w: Int, h: Int) =
                super.onMeasure(
                    w,
                    if (height > 0) h
                    else
                        View.MeasureSpec.makeMeasureSpec(
                            View.MeasureSpec.getSize(w) * (if (wide) 5 else 6) / 12,
                            View.MeasureSpec.EXACTLY,
                        ),
                )
        }.apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(if (glass != null) 0x1F808080 else m3.surfaceContainer, corner)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(width, if (height > 0) height else -2)
            val cached = NewsCache.images[story.id]
            if (cached != null) setImageBitmap(cached)
            else
                NewsCache.io.execute {
                    val bitmap = runCatching {
                            val uri =
                                NEWS_URI.buildUpon().path("image").appendQueryParameter("id", story.id).build()
                            contentResolver.openFileDescriptor(uri, "r")?.use {
                                BitmapFactory.decodeFileDescriptor(it.fileDescriptor)
                            }
                        }
                        .getOrNull()
                    if (bitmap != null)
                        runOnUiThread {
                            NewsCache.images.put(story.id, bitmap)
                            if (alive()) setImageBitmap(bitmap)
                        }
                }
        }

    fun lines(s: CharSequence, size: Float, max: Int, color: Int = ink, medium: Boolean = false): TextView =
        text(s, size, color, medium).apply {
            maxLines = max
            ellipsize = TextUtils.TruncateAt.END
        }

    fun meta(story: Story) =
        story.category + " · " + DateUtils.getRelativeTimeSpanString(story.published).toString()

    fun card(corner: Float, onClick: (() -> Unit)?): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // One blur for the whole page, behind it: the cards are panes over it, not a blur each.
            val surface = glass?.let { glassPane(it, corner, it.tint(true)) } ?: rounded(m3.surfaceContainer, corner)
            background = if (onClick == null) surface else pressable(surface, corner, ink)
            glass?.let { foreground = glassRim(it, corner) }
            outlineProvider =
                object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) =
                        o.setRoundRect(0, 0, v.width, v.height, corner)
                }
            clipToOutline = true
            if (onClick != null) setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad * 3 / 4 }
        }

    // A read story's title steps back; an unread one says so.
    fun titleColor(story: Story) = if (story.read == true) ink and 0xFFFFFF or 0xA6000000.toInt() else ink

    fun newMark() = text("● " + getString(R.string.news_new), 12.5f, NEW_BLUE, medium = true)

    fun metaLine(story: Story, size: Float, color: Int) =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(lines(meta(story), size, 1, color), LinearLayout.LayoutParams(0, -2, 1f))
            if (story.read == false) addView(newMark())
        }

    fun hero(story: Story) =
        card(radius) { open(story.id) }
            .apply {
                addView(picture(story, -1, 0, radius))
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(pad, pad * 5 / 8, pad, pad)
                        addView(metaLine(story, 14f, accent))
                        addView(
                            lines(story.title, 20f, 3, titleColor(story), medium = true).apply {
                                setPadding(0, (3 * dp).toInt(), 0, 0)
                            },
                        )
                    },
                )
            }

    fun summaries(stories: List<Story>) =
        card(radius, null).apply {
            setPadding(pad, pad * 5 / 8, pad, pad)
            val bodies = ArrayList<TextView>()
            val toggle = iconButton("down", getString(R.string.news_expand), quiet) {}
            fun fit() {
                bodies.forEach { it.maxLines = if (expanded) Int.MAX_VALUE else 3 }
                toggle.rotation = if (expanded) 180f else 0f
                toggle.contentDescription = getString(if (expanded) R.string.news_collapse else R.string.news_expand)
            }
            toggle.setOnClickListener {
                expanded = !expanded
                fit()
            }
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    // "AI SUMMARY" stands out; what follows it is plain.
                    val label = android.text.SpannableString(getString(R.string.news_ai_summary))
                    val end = label.indexOf('·').takeIf { it > 0 } ?: label.length
                    label.setSpan(android.text.style.ForegroundColorSpan(accent), 0, end, 0)
                    addView(lines(label, 15f, 1), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(toggle, LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt()))
                },
            )
            val items = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            addView(if (wide) ScrollView(context).apply { addView(items) } else items)
            stories.forEachIndexed { i, story ->
                if (i > 0)
                    items.addView(
                        View(context).apply { setBackgroundColor(ink and 0xFFFFFF or 0x2E000000) },
                        LinearLayout.LayoutParams(-1, maxOf(1, (dp / 2).toInt())).apply {
                            topMargin = pad * 3 / 4
                            bottomMargin = pad * 5 / 8
                        },
                    )
                items.addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(lines(story.title, 16f, 2, titleColor(story), medium = true))
                        addView(
                            lines(story.brief, 14.5f, 3, quiet).apply {
                                setPadding(0, (3 * dp).toInt(), 0, 0)
                                setLineSpacing(2 * dp, 1f)
                                bodies += this
                            },
                        )
                        background = pressable(null, 8 * dp, ink)
                        setOnClickListener { open(story.id) }
                    },
                )
            }
            fit()
        }

    fun row(story: Story) =
        card(minOf(radius, 22 * dp)) { open(story.id) }
            .apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val p = (10 * dp).toInt()
                setPadding(p, p, pad, p)
                // The bar keeps its room on read stories too, so the pictures stay in one line.
                if (story.read != null)
                    addView(
                        View(context).apply {
                            background = rounded(NEW_BLUE, 2 * dp)
                            visibility = if (story.read) View.INVISIBLE else View.VISIBLE
                        },
                        LinearLayout.LayoutParams((4 * dp).toInt(), (48 * dp).toInt()).apply { marginEnd = p * 3 / 5 },
                    )
                addView(picture(story, (100 * dp).toInt(), (76 * dp).toInt(), 14 * dp))
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(pad * 3 / 4, 0, 0, 0)
                        addView(lines(story.title, 15f, 3, titleColor(story), medium = true))
                        addView(metaLine(story, 12.5f, quiet).apply { setPadding(0, (4 * dp).toInt(), 0, 0) })
                    },
                    LinearLayout.LayoutParams(0, -2, 1f),
                )
            }

    fun column(views: List<View>) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            views.forEach(::addView)
        }

    fun show() {
        body.removeAllViews()
        bar.removeAllViews()
        val all = NewsCache.stories
        bar.visibility = if (all.isNotEmpty() && looks.on("newsChips")) View.VISIBLE else View.GONE
        if (all.isEmpty()) return
        val categories = all.map { it.category }.distinct()
        if (NewsCache.category !in categories || !looks.on("newsChips")) NewsCache.category = null
        val chips = LinearLayout(this)
        (listOf<String?>(null) + categories).forEach { category ->
            val chosen = category == NewsCache.category
            val label = text(category ?: getString(R.string.news_all), 15f, ink, medium = chosen)
            val pill =
                if (glass != null) glassPill(glass, chosen)
                else {
                    if (chosen) label.setTextColor(m3.onSecondaryContainer)
                    rounded(if (chosen) m3.secondaryContainer else m3.surfaceContainer, 19 * dp)
                }
            chips.addView(
                label.apply {
                    gravity = Gravity.CENTER
                    setPadding(pad * 9 / 8, 0, pad * 9 / 8, 0)
                    background = pressable(pill, 19 * dp, ink)
                    isSelected = chosen
                    setOnClickListener {
                        if (chosen) return@setOnClickListener
                        NewsCache.category = category
                        scrolling.scrollTo(0, 0)
                        show()
                        body.alpha = 0f
                        body.animate().alpha(1f).setDuration(200).start()
                    }
                },
                LinearLayout.LayoutParams(-2, (38 * dp).toInt()).apply { marginEnd = pad / 2 },
            )
        }
        bar.addView(chips)
        val stories = all.filter { NewsCache.category == null || it.category == NewsCache.category }
        val summarised = if (looks.on("newsSummary")) summaryStories(stories) else emptyList()
        val lead = hero(stories.first())
        val summary = summarised.takeIf { it.isNotEmpty() }?.let(::summaries)
        val rows = stories.drop(1).map(::row)
        if (wide) {
            scrolling.removeAllViews()
            scrolling.addView(column(rows))
            (scrolling.parent as? android.view.ViewGroup)?.removeView(scrolling)
            body.addView(
                LinearLayout(this).apply {
                    addView(
                        column(listOfNotNull(lead, summary)).apply { setPadding(0, 0, 0, insets.bottom + pad / 4) },
                        LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = pad * 3 / 4 },
                    )
                    addView(scrolling, LinearLayout.LayoutParams(0, -1, 1f))
                },
                LinearLayout.LayoutParams(-1, -1),
            )
        } else (listOfNotNull(lead, summary) + rows).forEach(body::addView)
    }

    fun load() {
        NewsCache.io.execute {
            val result = runCatching { contentResolver.call(NEWS_URI, "feed", null, null)?.getString("json") }
            val stories = parseFeed(result.getOrNull())
            val state = parseNewsState(result.getOrNull())
            runOnUiThread {
                // A story that only got its digest looks the same in the list: no rebuild under the finger for it.
                fun looks(all: List<Story>) = all.map { it.copy(digest = "", digestType = "") }
                val fresh = result.isSuccess && looks(stories) != looks(NewsCache.stories)
                if (result.isSuccess) {
                    NewsCache.stories = stories
                    NewsCache.state = state
                }
                if (!alive()) return@runOnUiThread
                val now = System.currentTimeMillis()
                val asked =
                    state != null &&
                        now - askedAt < 30_000 &&
                        state.updated <= askedAfter &&
                        state.problem.isEmpty() &&
                        askedAt - askedAfter > 30_000
                val shown = state?.let { if (asked) it.copy(busy = true) else it }
                val color = shown?.takeIf { stories.isNotEmpty() }?.let { newsLamp(it, now) }
                lamp.show(color)
                val finished = working && color != NewsLamp.YELLOW
                working = color == NewsLamp.YELLOW
                cancelLater(next)
                next = if (working) later(4000) { if (list.isAttachedToWindow) load() } else null
                // Pictures that came meanwhile.
                if (finished) NewsCache.images.evictAll()
                status.text =
                    when {
                        result.exceptionOrNull() is SecurityException -> getString(R.string.news_signature)
                        result.isFailure -> getString(R.string.news_failed)
                        stories.isEmpty() -> getString(R.string.news_empty)
                        shown != null && color != null -> newsStatus(shown, color, now)
                        else ->
                            getString(
                                R.string.news_updated,
                                android.text.format.DateFormat.getTimeFormat(this)
                                    .format(java.util.Date(stories.maxOf { it.published })),
                            )
                    }
                // The same stories again: leave the page and its pictures as they are.
                if (fresh || finished) panel?.updateWhenOpen(::show) ?: show()
            }
        }
    }

    // The only thing that makes Premium News go online; it keeps to its own traffic and Wi-Fi limits.
    fun refresh() {
        status.text = getString(R.string.news_loading)
        NewsCache.io.execute {
            val started = runCatching {
                    contentResolver.call(NEWS_URI, "refresh", null, null)?.getBoolean("started")
                }
                .getOrNull() == true
            runOnUiThread {
                if (!alive()) return@runOnUiThread
                val state = NewsCache.state
                if (!started) status.text = getString(R.string.news_refresh_blocked)
                else if (state != null) {
                    askedAt = System.currentTimeMillis()
                    askedAfter = state.updated
                    lamp.show(NewsLamp.YELLOW)
                    later(1500) { load() }
                } else
                    later(8000) {
                        NewsCache.images.evictAll()
                        load()
                    }
            }
        }
    }

    list.addView(
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad * 5 / 4, pad / 2, pad / 2, pad * 3 / 4)
            addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(text(getString(R.string.news_title), 32f, ink, medium = true))
                    addView(
                        LinearLayout(context).apply {
                            gravity = Gravity.CENTER_VERTICAL
                            addView(
                                lamp,
                                LinearLayout.LayoutParams((10 * dp).toInt(), (10 * dp).toInt()).apply {
                                    marginEnd = (8 * dp).toInt()
                                },
                            )
                            addView(status)
                        },
                    )
                    background = pressable(null, 8 * dp)
                    setOnClickListener { open(null) }
                },
                LinearLayout.LayoutParams(0, -2, 1f),
            )
            addView(iconButton("refresh", getString(R.string.news_refresh), ink) { refresh() })
        },
    )
    list.addView(bar)
    body.setPadding(pad, 0, pad, 0)
    if (wide) {
        list.setPadding(0, pad / 2, 0, 0)
        list.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
    } else list.addView(body)
    show()
    load()
    // Built ahead, the page comes on screen later than it was filled.
    lamp.onShown = { load() }

    return NowPanel(this, m3).also { panel = it }.apply {
        if (glass == null) setBackgroundColor(m3.surface and 0xFFFFFF or 0xF2000000.toInt())
        else {
            val tint = glass.pageTint(viewBlur)
            setBackgroundColor(tint)
            // The wallpaper, blurred once for the whole page.
            if (viewBlur) semBlur((maxOf(glass.blur, 24) * 2 * dp).toInt(), tint, 0f)
        }
        isClickable = true
        // Back from a story, or from Premium News: what was read there is marked here.
        onFocus = { load() }
        if (wide) addView(
            FrameLayout(context).apply {
                setPadding(0, insets.top, 0, 0)
                addView(list, -1, -1)
            },
        )
        else
            addView(
                ScrollView(context).apply {
                    setPadding(0, insets.top, 0, 0)
                    addView(list)
                },
            )
    }
}

/** The line by the lamp. */
private fun MainActivity.newsStatus(state: NewsState, lamp: NewsLamp, now: Long): String {
    val ready = getString(R.string.news_ready, state.ready, state.total)
    val at = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(state.updated))
    val reason =
        when (state.problem) {
            "offline" -> R.string.news_why_offline
            "limit" -> R.string.news_why_limit
            "wifi" -> R.string.news_why_wifi
            "connection" -> R.string.news_why_connection
            "worker" -> R.string.news_why_worker
            "sources" -> R.string.news_why_sources
            else -> null
        }?.let(::getString)
    return when (lamp) {
        NewsLamp.YELLOW -> if (state.digest && state.ready < state.total) ready else getString(R.string.news_updating)
        NewsLamp.GREEN ->
            listOfNotNull(getString(R.string.news_updated_at, at), ready.takeIf { state.digest }).joinToString(" · ")
        NewsLamp.RED -> {
            val what =
                when {
                    state.updated == 0L -> getString(R.string.news_never)
                    state.stale(now) ->
                        getString(
                            R.string.news_updated_ago,
                            DateUtils.getRelativeTimeSpanString(state.updated, now, DateUtils.MINUTE_IN_MILLIS),
                        )
                    else -> ready
                }
            listOfNotNull(what, reason).joinToString(" · ")
        }
    }
}

/** The small lamp by the feed's status; yellow breathes while something is on its way. */
private class LampView(context: android.content.Context) : View(context) {
    var onShown: (() -> Unit)? = null
    private var lamp: NewsLamp? = null
    private var breath: android.animation.ObjectAnimator? = null

    init {
        visibility = GONE
    }

    fun show(next: NewsLamp?) {
        visibility = if (next == null) GONE else VISIBLE
        if (next == lamp) return
        lamp = next
        if (next != null)
            background =
                android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(
                        when (next) {
                            NewsLamp.GREEN -> 0xFF4CC38A
                            NewsLamp.YELLOW -> 0xFFF2C230
                            NewsLamp.RED -> 0xFFE5534B
                        }.toInt(),
                    )
                }
        breathe()
    }

    private fun breathe() {
        breath?.cancel()
        breath = null
        alpha = 1f
        val time = dev.vulcanlauncher.model.Motion.ms(700)
        if (lamp != NewsLamp.YELLOW || time < 50 || !isAttachedToWindow) return
        breath =
            android.animation.ObjectAnimator.ofFloat(this, ALPHA, 1f, 0.3f).apply {
                duration = time
                repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE
                start()
            }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        breathe()
        onShown?.invoke()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        breath?.cancel()
    }
}

/** A category or period button on a glass page; the chosen one is filled. */
internal fun MainActivity.glassPill(glass: GlassStyle, chosen: Boolean): Drawable {
    val fill = if (chosen) chosenFill(glass.dark) else glass.tint(true, if (glass.dark) 75 else 60)
    return glassPane(glass, 19 * dp, fill, 60)
}
