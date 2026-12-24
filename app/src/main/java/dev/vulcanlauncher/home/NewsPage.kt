package dev.vulcanlauncher.home

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.ui.iconButton
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import java.util.concurrent.Executors

private const val NEWS_PACKAGE = "com.premiumnews.reader"
private const val NEWS_ACTIVITY = "com.premiumnews.dashboard.MainActivity"
private const val NEWS_EXTRA_ID = "news_id"
private val NEWS_URI: Uri = Uri.parse("content://$NEWS_PACKAGE.feed")

/** The last feed and its pictures, so the page opens filled while the new one loads. */
private object NewsCache {
    var stories: List<Story> = emptyList()
    var category: String? = null
    val images = LruCache<String, Bitmap>(30)
    val io = Executors.newFixedThreadPool(2)
}

/** Whether an installed Premium News offers the feed (1.8.0 or later). */
fun MainActivity.newsAvailable(): Boolean = packageManager.resolveContentProvider("$NEWS_PACKAGE.feed", 0) != null

/** The news page: the latest story, the AI summaries and the list, all read from Premium News. */
fun MainActivity.buildNewsPage(): NowPanel {
    val m3 = surfacePalette("now")
    val pad = (16 * dp).toInt()
    val alive = lifetime.token()
    val list =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, insets.bottom + pad)
        }
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val status = text(getString(R.string.news_loading), 13f, m3.onSurfaceVariant)

    fun open(id: String?) {
        val intent =
            Intent()
                .setComponent(ComponentName(NEWS_PACKAGE, NEWS_ACTIVITY))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        id?.let { intent.putExtra(NEWS_EXTRA_ID, it) }
        runCatching { startActivity(intent) }
    }

    fun picture(story: Story, width: Int, height: Int): ImageView =
        ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(m3.surfaceContainer, 14 * dp)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(width, height)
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

    fun lines(s: CharSequence, size: Float, max: Int, color: Int = m3.onSurface, medium: Boolean = false): TextView =
        text(s, size, color, medium).apply {
            maxLines = max
            ellipsize = TextUtils.TruncateAt.END
        }

    fun meta(story: Story) =
        story.category + " · " + DateUtils.getRelativeTimeSpanString(story.published).toString()

    fun card(onClick: (() -> Unit)?): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val surface = rounded(m3.surfaceContainer, 22 * dp)
            background = if (onClick == null) surface else pressable(surface, 22 * dp)
            clipToOutline = true
            if (onClick != null) setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad * 3 / 4 }
        }

    fun hero(story: Story) =
        card { open(story.id) }
            .apply {
                addView(picture(story, -1, (176 * dp).toInt()))
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(pad, pad * 3 / 4, pad, pad)
                        addView(lines(meta(story), 13f, 1, m3.primary, medium = true))
                        addView(lines(story.title, 19f, 4, medium = true))
                    },
                )
            }

    fun summaries(stories: List<Story>) =
        card(null).apply {
            setPadding(pad, pad * 3 / 4, pad, pad * 3 / 4)
            addView(lines(getString(R.string.news_ai_summary), 13f, 1, m3.primary, medium = true))
            stories.forEach { story ->
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, pad / 2, 0, 0)
                        addView(lines(story.title, 15f, 2, medium = true))
                        addView(lines(story.summary, 14f, 4, m3.onSurfaceVariant))
                        background = pressable(null, 8 * dp)
                        setOnClickListener { open(story.id) }
                    },
                )
            }
        }

    fun row(story: Story) =
        card { open(story.id) }
            .apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(pad * 3 / 4, pad * 3 / 4, pad * 3 / 4, pad * 3 / 4)
                addView(picture(story, (84 * dp).toInt(), (72 * dp).toInt()))
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(pad * 3 / 4, 0, 0, 0)
                        addView(lines(story.title, 15f, 3))
                        addView(lines(meta(story), 12f, 1, m3.onSurfaceVariant))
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
        val all = NewsCache.stories
        if (all.isEmpty()) return
        val categories = all.map { it.category }.distinct()
        if (NewsCache.category !in categories) NewsCache.category = null
        val chips = LinearLayout(this)
        (listOf<String?>(null) + categories).forEach { category ->
            val chosen = category == NewsCache.category
            val fill = if (chosen) m3.secondaryContainer else m3.surfaceContainer
            chips.addView(
                text(
                        category ?: getString(R.string.news_all),
                        14f,
                        if (chosen) m3.onSecondaryContainer else m3.onSurface,
                        medium = chosen,
                    )
                    .apply {
                        gravity = Gravity.CENTER
                        setPadding(pad, 0, pad, 0)
                        background = pressable(rounded(fill, 18 * dp), 18 * dp)
                        setOnClickListener {
                            NewsCache.category = category
                            show()
                        }
                    },
                LinearLayout.LayoutParams(-2, (36 * dp).toInt()).apply { marginEnd = pad / 2 },
            )
        }
        body.addView(
            HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                setPadding(0, 0, 0, pad * 3 / 4)
                addView(chips)
            },
        )
        val stories = all.filter { NewsCache.category == null || it.category == NewsCache.category }
        val summarised = summaryStories(stories)
        val top = listOfNotNull(hero(stories.first()), summarised.takeIf { it.isNotEmpty() }?.let(::summaries))
        val rows = stories.drop(1).map(::row)
        // Unfolded: the lead on the left, the list on the right.
        if (resources.configuration.screenWidthDp >= 600) {
            body.addView(
                LinearLayout(this).apply {
                    addView(column(top), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = pad * 3 / 4 })
                    addView(column(rows), LinearLayout.LayoutParams(0, -2, 1f))
                },
            )
        } else (top + rows).forEach(body::addView)
    }

    fun load() {
        NewsCache.io.execute {
            val result = runCatching { contentResolver.call(NEWS_URI, "feed", null, null)?.getString("json") }
            val stories = parseFeed(result.getOrNull())
            runOnUiThread {
                if (result.isSuccess) NewsCache.stories = stories
                if (!alive()) return@runOnUiThread
                status.text =
                    when {
                        result.exceptionOrNull() is SecurityException -> getString(R.string.news_signature)
                        result.isFailure -> getString(R.string.news_failed)
                        stories.isEmpty() -> getString(R.string.news_empty)
                        else ->
                            getString(
                                R.string.news_updated,
                                android.text.format.DateFormat.getTimeFormat(this)
                                    .format(java.util.Date(stories.maxOf { it.published })),
                            )
                    }
                show()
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
                if (!started) status.text = getString(R.string.news_refresh_blocked)
                else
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
            setPadding(pad / 4, pad / 2, 0, pad * 3 / 4)
            addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(text(getString(R.string.news_title), 32f, m3.onSurface, medium = true))
                    addView(status)
                    background = pressable(null, 8 * dp)
                    setOnClickListener { open(null) }
                },
                LinearLayout.LayoutParams(0, -2, 1f),
            )
            addView(iconButton("refresh", getString(R.string.news_refresh), m3.onSurface) { refresh() })
        },
    )
    list.addView(body)
    show()
    load()

    return NowPanel(this, m3).apply {
        setBackgroundColor(m3.surface and 0xFFFFFF or 0xF2000000.toInt())
        isClickable = true
        addView(
            ScrollView(context).apply {
                setPadding(0, insets.top, 0, 0)
                addView(list)
            },
        )
    }
}
