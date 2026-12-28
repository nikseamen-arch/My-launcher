package dev.vulcanlauncher.home

import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.pageTint
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.styleFullscreenDialog
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tint

private val TEXT_SIZES = floatArrayOf(16f, 18f, 21f)

/** Premium News 1.11.0 hands over a whole story. */
private const val ARTICLE_VERSION = 24L

@Suppress("DEPRECATION")
private fun MainActivity.newsGivesArticles(pkg: String) =
    runCatching {
            val info = packageManager.getPackageInfo(pkg, 0)
            (if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()) >= ARTICLE_VERSION
        }
        .getOrDefault(false)

/**
 * The story on the whole screen in home's theme, from what Premium News has; [openApp] shows it there instead. False:
 * this Premium News can't hand it over. [digest]: stories come retold, so the feed's own line isn't shown beside it and
 * the whole text waits for a tap.
 */
fun MainActivity.openArticle(
    pkg: String,
    feed: Uri,
    story: Story,
    digest: Boolean,
    openApp: () -> Unit,
): Boolean {
    if (!newsGivesArticles(pkg)) return false
    val m3 = surfacePalette("now")
    val glass = glassFor("news")
    val ink = glass?.ink ?: m3.onSurface
    val quiet = glass?.inkQuiet ?: m3.onSurfaceVariant
    val accent = glass?.inkAccent ?: m3.primary
    val radius = (glass?.radius ?: 22) * dp
    val pad = (16 * dp).toInt()
    val prefs = getSharedPreferences("article", Context.MODE_PRIVATE)
    var size = prefs.getInt("size", 0).coerceIn(0, TEXT_SIZES.lastIndex)

    val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)

    fun surface(corner: Float) =
        glass?.let { glassPane(it, corner, it.tint(true)) } ?: rounded(m3.surfaceContainer, corner)

    val picture =
        ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(0x1F808080, radius)
            clipToOutline = true
        }
    val summary = text("", TEXT_SIZES[size], ink).apply { setLineSpacing(3 * dp, 1f) }
    val summaryCard =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = surface(radius)
            setPadding(pad, pad * 3 / 4, pad, pad)
            addView(text("AI", 14f, accent, medium = true))
            addView(summary)
        }
    fun showSummary(s: String) {
        summary.text = s
        summaryCard.visibility = if (s.isBlank()) View.GONE else View.VISIBLE
    }
    if (!digest) showSummary(story.summary)
    val status = text(getString(if (digest) R.string.news_retelling else R.string.news_loading), 13f, quiet)
    val body: TextView =
        text(if (digest) "" else story.description, TEXT_SIZES[size], ink).apply {
            setLineSpacing(5 * dp, 1f)
            setTextIsSelectable(true)
        }
    val whole =
        text(getString(R.string.news_whole), 15f, ink, medium = true).apply {
            gravity = Gravity.CENTER
            background = pressable(surface(24 * dp), 24 * dp, ink)
            visibility = View.GONE
        }

    // Retold by AI: in its card. The start of a story, or all of a short one: as its text.
    fun showDigest(text: String, type: String, label: String?) {
        val ai = type == "ai"
        showSummary(if (ai) text else "")
        body.text = if (ai) "" else text
        body.visibility = if (ai) View.GONE else View.VISIBLE
        status.text = label.orEmpty()
        status.visibility = if (ai || label.isNullOrEmpty()) View.GONE else View.VISIBLE
        whole.visibility = if (type == "short") View.GONE else View.VISIBLE
    }
    if (story.digest.isNotBlank()) showDigest(story.digest, story.digestType, null)

    fun wide(top: Int, height: Int = -2) =
        LinearLayout.LayoutParams(-1, height).apply { topMargin = top }

    val column =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad * 3 / 4, insets.top + pad / 2, pad * 3 / 4, insets.bottom + (112 * dp).toInt())
            addView(picture, wide(0, (190 * dp).toInt()))
            addView(
                text(
                    listOf(story.source, story.category, DateUtils.getRelativeTimeSpanString(story.published).toString())
                        .filter(String::isNotBlank)
                        .joinToString(" · "),
                    14f,
                    accent,
                ),
                wide(pad * 3 / 4),
            )
            addView(text(story.title, 24f, ink, medium = true), wide(pad / 4))
            addView(summaryCard, wide(pad))
            addView(status, wide(pad))
            addView(body, wide(pad / 2))
            addView(whole, wide(pad, (48 * dp).toInt()))
        }

    fun button(label: String, action: () -> Unit) =
        text(label, 15f, ink, medium = true).apply {
            gravity = Gravity.CENTER
            background = pressable(null, 28 * dp, ink)
            setOnClickListener { action() }
        }

    val bar =
        LinearLayout(this).apply {
            // Solid under the glass: the text runs beneath it.
            val dark = glass?.dark ?: true
            background =
                android.graphics.drawable.LayerDrawable(
                    arrayOf(rounded((if (dark) 0xF01C1E23 else 0xF0F2F3F7).toInt(), 32 * dp), surface(32 * dp))
                )
            addView(button("← " + getString(R.string.news_back)) { dialog.dismiss() }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(
                button("Aa") {
                    size = (size + 1) % TEXT_SIZES.size
                    prefs.edit().putInt("size", size).apply()
                    body.textSize = TEXT_SIZES[size]
                    summary.textSize = TEXT_SIZES[size]
                },
                LinearLayout.LayoutParams(0, -1, 0.6f),
            )
            addView(button(getString(R.string.news_open_app) + " ↗") { openApp() }, LinearLayout.LayoutParams(0, -1, 1.4f))
        }

    val root =
        FrameLayout(this).apply {
            addView(ScrollView(context).apply { addView(column) }, -1, -1)
            addView(
                bar,
                FrameLayout.LayoutParams(-1, (64 * dp).toInt(), Gravity.BOTTOM).apply {
                    setMargins(pad, 0, pad, insets.bottom + pad)
                },
            )
        }
    dialog.setContentView(root)
    styleFullscreenDialog(dialog)
    dialog.window?.apply {
        var blurred = false
        if (Build.VERSION.SDK_INT >= 31 && windowManager.isCrossWindowBlurEnabled) {
            addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            attributes = attributes.apply { blurBehindRadius = (64 * dp).toInt() }
            blurred = true
        }
        val dark = glass?.dark ?: true
        // Text is read here: the theme's colour, but never so thin that the page behind shows through the words.
        val tint = glass?.pageTint(blurred) ?: m3.surface
        val alpha = maxOf(tint ushr 24, if (blurred) 0xD0 else 0xF8)
        setBackgroundDrawable(ColorDrawable((alpha shl 24) or (tint and 0xFFFFFF)))
        if (Build.VERSION.SDK_INT >= 30) {
            val light =
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
        }
    }
    dialog.setOnDismissListener { dialogs -= dialog }
    dialogs += dialog
    dialog.show()

    // Its own threads: Premium News may go to the site for the text, and pictures must not wait for that.
    Thread {
            val bitmap = runCatching {
                    val uri = feed.buildUpon().path("image").appendQueryParameter("id", story.id).build()
                    contentResolver.openFileDescriptor(uri, "r")?.use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) }
                }
                .getOrNull()
            runOnUiThread { if (bitmap != null) picture.setImageBitmap(bitmap) else picture.visibility = View.GONE }
        }
        .start()
    Thread {
            val answer = runCatching { contentResolver.call(feed, "article", story.id, null) }.getOrNull()
            runOnUiThread {
                val text = answer?.getString("text").orEmpty()
                val type = answer?.getString("digestType")
                if (digest && type != null) {
                    // The whole text may have been asked for already.
                    if (whole.isEnabled) showDigest(text, type, answer.getString("status"))
                    return@runOnUiThread
                }
                if (text.isNotBlank()) body.text = text
                answer?.getString("summary")?.let(::showSummary)
                status.text = answer?.getString("status") ?: getString(R.string.news_failed)
            }
        }
        .start()
    whole.setOnClickListener {
        whole.isEnabled = false
        whole.text = getString(R.string.news_loading)
        Thread {
                val answer = runCatching { contentResolver.call(feed, "text", story.id, null) }.getOrNull()
                runOnUiThread {
                    val full = answer?.getBoolean("full") == true
                    whole.isEnabled = !full
                    whole.text = getString(R.string.news_whole)
                    if (full) {
                        body.text = answer?.getString("text")
                        body.visibility = View.VISIBLE
                        whole.visibility = View.GONE
                    }
                    status.text = answer?.getString("status") ?: getString(R.string.news_failed)
                    status.visibility = View.VISIBLE
                }
            }
            .start()
    }
    return true
}
