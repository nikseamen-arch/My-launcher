package dev.vulcanlauncher.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.THEMES
import dev.vulcanlauncher.icons.shapePath
import dev.vulcanlauncher.model.DockBg
import dev.vulcanlauncher.model.LookTheme
import dev.vulcanlauncher.model.READY_THEMES
import dev.vulcanlauncher.model.choiceOf
import dev.vulcanlauncher.model.choiceValueName
import dev.vulcanlauncher.model.freeName
import dev.vulcanlauncher.model.glassStyle
import dev.vulcanlauncher.model.keepIcons
import dev.vulcanlauncher.model.look
import dev.vulcanlauncher.model.sameLook
import dev.vulcanlauncher.model.screenKey
import dev.vulcanlauncher.showPage
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.palette
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.snackbar
import dev.vulcanlauncher.ui.text
import java.io.File

/** The settings named in a theme's sheet when it changes them. */
private val NAMED = listOf("glassTheme", "accent", "shape", "themedIcons", "folderBg", "dockBg", "labels")

/** A theme just put on, until home has offered to take it back. */
internal object ThemeUndo {
    private var pending: Pair<String, Map<String, String>>? = null

    fun offer(name: String, before: Map<String, String>) {
        pending = name to before
    }

    /** On home, once it's drawn in the new look. */
    fun show(a: MainActivity) {
        val (name, before) = pending ?: return
        pending = null
        a.later(400) {
            a.snackbar(a.getString(R.string.theme_is_on, name), 6000) {
                a.looks.putTheme(before)
                a.rebuild()
            }
        }
    }
}

/** Home's own picture, small, for the samples; read once per picture. */
private object SampleWall {
    private var from = ""
    private var bitmap: Bitmap? = null

    private fun mark(f: File) = "${f.path} ${f.lastModified()}"

    /** The picture if it's read; if not, null and [ready] when it is. */
    fun get(a: SettingsActivity, ready: () -> Unit): Bitmap? {
        val file = a.homePicture(a.looks.inner) ?: return null
        if (mark(file) == from) return bitmap
        from = mark(file)
        bitmap = null
        val wanted = from
        Thread {
                val read =
                    runCatching {
                            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(file.path, size)
                            val sample = maxOf(1, size.outHeight / (220 * a.dp).toInt())
                            BitmapFactory.decodeFile(
                                file.path,
                                BitmapFactory.Options().apply { inSampleSize = sample },
                            )
                        }
                        .getOrNull()
                a.runOnUiThread {
                    if (from != wanted) return@runOnUiThread
                    bitmap = read
                    if (read != null && !a.isDestroyed) ready()
                }
            }
            .start()
        return null
    }
}

internal fun SettingsActivity.themeNames() = READY_THEMES.joinToString(" · ") { getString(it.first) }

internal fun SettingsActivity.themesLink(): View =
    listItem(null, getString(R.string.themes_title), themeNames(), pageArrow()) { showPage(THEMES) }

/** Ready looks and the user's own, each a small picture of home in it. */
internal fun SettingsActivity.themesPage(list: LinearLayout) {
    val wall = SampleWall.get(this) { if (page == THEMES) refresh() }
    val now = looks.theme()
    val mine = store.themes()
    val pad = (16 * dp).toInt()
    val columns = if (resources.configuration.screenWidthDp >= 600) 3 else 2

    fun heading(title: Int) =
        list.addView(
            text(getString(title), 14f, m3.onSurfaceVariant, medium = true).apply {
                setPadding(pad * 3 / 2, pad, pad * 3 / 2, pad / 2)
            },
        )

    fun grid(cards: List<View>) =
        cards.chunked(columns).forEach { row ->
            list.addView(
                LinearLayout(this).apply {
                    isBaselineAligned = false
                    setPadding(pad * 3 / 4, 0, pad * 3 / 4, 0)
                    for (i in 0 until columns) addView(
                        row.getOrNull(i) ?: View(context),
                        LinearLayout.LayoutParams(0, -1, 1f).apply {
                            setMargins(pad / 4, pad / 4, pad / 4, pad / 4)
                        },
                    )
                },
            )
        }

    fun card(theme: LookTheme, own: Boolean): View {
        // As it would look put on: a ready theme leaves the icons alone unless asked.
        val shown = if (own) theme.values else keepIcons(theme.values, now)
        val on = sameLook(now, shown)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = (8 * dp).toInt()
            setPadding(p, p, p, 0)
            val face =
                if (on) rounded(m3.raised, 22 * dp, m3.onSurface, 2 * dp)
                else rounded(m3.well, 22 * dp, m3.outlineVariant)
            background = pressable(face, 22 * dp)
            addView(
                ImageView(context).apply {
                    setImageDrawable(themeSample(shown, wall, 148f, 160f))
                    adjustViewBounds = true
                    scaleType = ImageView.ScaleType.FIT_CENTER
                },
                LinearLayout.LayoutParams(-1, -2),
            )
            addView(
                text((if (on) "✓  " else "") + theme.name, 14f, m3.onSurface, medium = true).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    minHeight = (40 * dp).toInt()
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(p / 2, 0, p / 2, 0)
                },
            )
            contentDescription = theme.name
            radioAccessibility(on)
            setOnClickListener { themeSheet(theme, own, wall) }
            if (own) setOnLongClickListener {
                themeMenu(theme)
                true
            }
        }
    }

    val add =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = (120 * dp).toInt()
            setPadding(pad / 2, pad, pad / 2, pad)
            background = pressable(rounded(0, 22 * dp, m3.outline), 22 * dp)
            addView(text("+", 34f, m3.onSurface).apply { gravity = Gravity.CENTER })
            addView(
                text(getString(R.string.themes_save), 14f, m3.onSurface, medium = true).apply {
                    gravity = Gravity.CENTER
                },
            )
            contentDescription = getString(R.string.themes_save)
            setOnClickListener {
                askName(getString(R.string.themes_save)) { name ->
                    store.editThemes { l -> l + LookTheme(freeName(name, l.map { it.name }), looks.theme()) }
                    refresh()
                }
            }
        }
    heading(R.string.themes_ready)
    grid(READY_THEMES.map { (name, values) -> card(LookTheme(getString(name), values), false) })
    heading(R.string.themes_mine)
    grid(mine.map { card(it, true) } + add)
}

/** What a saved look's hold offers. */
private fun SettingsActivity.themeMenu(theme: LookTheme) {
    fun change(to: (LookTheme, List<LookTheme>) -> LookTheme) {
        store.editThemes { l -> l.map { if (it.name == theme.name) to(it, l - it) else it } }
        refresh()
    }
    val actions =
        listOf<Pair<Int, () -> Unit>>(
            R.string.theme_update to { change { t, _ -> t.copy(values = looks.theme()) } },
            R.string.theme_rename to
                {
                    askName(getString(R.string.theme_rename)) { name ->
                        change { t, others -> t.copy(name = freeName(name, others.map { it.name })) }
                    }
                },
            R.string.share_style_link to { sendStyleLink(styleLink { c -> theme.values.look(c.key, c.default) }) },
            R.string.delete to
                {
                    val before = store.themes()
                    store.editThemes { l -> l.filter { it.name != theme.name } }
                    refresh()
                    snackbar(getString(R.string.theme_deleted, theme.name), 5000) {
                        val at = before.indexOfFirst { it.name == theme.name }
                        store.editThemes { l ->
                            val back = theme.copy(name = freeName(theme.name, l.map { it.name }))
                            l.toMutableList().apply { add(at.coerceIn(0, size), back) }
                        }
                        refresh()
                    }
                },
        )
    sheet()
        .setTitle(theme.name)
        .setItems(actions.map { getString(it.first) }.toTypedArray()) { _, i -> actions[i].second() }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

/**
 * The look large, what it changes and what it leaves, before it's put on. A ready theme ([own] false) changes the icons
 * only with the switch on; a saved one is a whole look and always does.
 */
private fun SettingsActivity.themeSheet(theme: LookTheme, own: Boolean, wall: Bitmap?) {
    val pad = (20 * dp).toInt()
    val now = looks.theme()
    var icons = own
    fun values() = if (icons) theme.values else keepIcons(theme.values, now)
    val mine = getString(R.string.theme_my_look)
    // The first theme put on would be the end of a look made by hand: it is saved first.
    fun first() =
        store.themes().isEmpty() && (READY_THEMES.map { it.second } + values()).none { sameLook(now, it) }
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    fun fill() {
        val values = values()
        body.removeAllViews()
        body.addView(
            ImageView(this).apply { setImageDrawable(themeSample(values, wall, 180f, 195f)) },
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad / 2 },
        )
        for (key in NAMED) {
            val stored = screenKey(looks.inner, key)
            val value = values.look(stored)
            if (value.equals(now.look(stored), ignoreCase = true)) continue
            val c = choiceOf(key)!!
            // "Background" alone doesn't say of what.
            val group = if (key == "dockBg") getString(R.string.group_dock) + " · " else ""
            body.addView(
                LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = (36 * dp).toInt()
                    addView(
                        text(group + getString(c.title), 14.5f, m3.onSurfaceVariant),
                        LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = pad / 2 },
                    )
                    addView(text(choiceValueName(c, value), 14.5f, m3.onSurface, medium = true))
                },
            )
        }
        body.addView(
            text(getString(R.string.themes_keeps), 13f, m3.onSurfaceVariant).apply { setPadding(0, pad / 2, 0, 0) },
        )
        if (first()) body.addView(
            text(getString(R.string.themes_first, mine), 13f, m3.onSurfaceVariant).apply {
                setPadding(0, pad / 4, 0, 0)
            },
        )
    }
    fill()
    val box =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(body.apply { setPadding(pad, pad / 4, pad, 0) })
            // The row brings its own padding at the sides.
            if (!own) addView(
                sheetToggle(getString(R.string.theme_icons), getString(R.string.theme_icons_info), false) {
                    icons = it
                    fill()
                },
            )
        }
    sheet()
        .setTitle(theme.name)
        .setView(ScrollView(this).apply { addView(box) })
        .setPositiveButton(R.string.apply_style_apply) { _, _ ->
            if (first()) store.editThemes { listOf(LookTheme(mine, now)) + it }
            looks.putTheme(values())
            ThemeUndo.offer(theme.name, now)
            MainActivity.running?.get()?.stale = true
            // Home shows the new look, with the way back.
            finish()
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

/** A setting outside the theme stays at its [default] in a shared link. */
private fun Map<String, String>.look(key: String, default: String) = this[key] ?: default

private fun parsed(color: String, other: Int) = runCatching { Color.parseColor(color) }.getOrDefault(other)

/** Home in the look [values], over [wall] or a dusk sky: a clock, two rows of icons with a folder, and the dock. */
private fun SettingsActivity.themeSample(
    values: Map<String, String>,
    wall: Bitmap?,
    wDp: Float,
    hDp: Float,
): Drawable {
    fun value(key: String) = values.look(screenKey(looks.inner, key))
    val glass = glassStyle(value("glassTheme")) { value(it) }
    val dark =
        glass?.dark
            ?: when (value("drawerTheme")) {
                "dark" -> true
                "light" -> false
                else -> night
            }
    val p = palette(this, dark, value("accent"))
    val shape = shapePath(value("shape"), Rect(0, 0, 100, 100))
    val themed = value("themedIcons") == "on"
    val folder = value("folderIconColor").let { if (it == "window") p.surfaceHigh else parsed(it, p.surfaceHigh) }
    val dock = DockBg.entries.firstOrNull { it.key == value("dockBg") } ?: DockBg.NONE
    val dockAlpha = if (dock.usesAlpha) value("dockAlpha").toIntOrNull() ?: 100 else glass?.opacity ?: 100
    val dockColor = glass?.rgb ?: parsed(value("dockColor"), p.surfaceContainer)
    return canvasDrawable(wDp, hDp) { canvas, w, h ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val corner = w * 0.12f
        if (wall == null) drawDuskBg(canvas, w, h, corner, paint)
        else {
            val scale = maxOf(w / wall.width, h / wall.height)
            paint.shader =
                BitmapShader(wall, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(
                        Matrix().apply {
                            setScale(scale, scale)
                            postTranslate((w - wall.width * scale) / 2, (h - wall.height * scale) / 2)
                        },
                    )
                }
            canvas.drawRoundRect(0f, 0f, w, h, corner, corner, paint)
            paint.shader = null
        }
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        paint.textSize = h * 0.12f
        canvas.drawText("12:30", w / 2, h * 0.18f, paint)
        val size = w * 0.15f
        val left = w * 0.17f
        val step = (w - 2 * left) / 3
        fun icon(i: Int, cx: Float, cy: Float) {
            val face = if (themed) p.primaryContainer else SAMPLE_ICON_COLORS[i % SAMPLE_ICON_COLORS.size]
            drawScaledShape(canvas, shape, cx, cy, size, face, paint)
            paint.color = if (themed) p.onPrimaryContainer else 0xE0FFFFFF.toInt()
            val r = size * 0.2f
            canvas.drawRoundRect(cx - r, cy - r, cx + r, cy + r, r * 0.6f, r * 0.6f, paint)
        }
        for (row in 0..1) {
            val cy = h * (0.34f + 0.21f * row)
            for (col in 0..3) {
                val cx = left + step * col
                if (row == 1 && col == 3) {
                    drawScaledShape(canvas, shape, cx, cy, size, folder, paint)
                    for (k in 0..3) {
                        val face = if (themed) p.primary else SAMPLE_ICON_COLORS[k % SAMPLE_ICON_COLORS.size]
                        val dx = (k % 2 - 0.5f) * size * 0.4f
                        val dy = (k / 2 - 0.5f) * size * 0.4f
                        drawScaledShape(canvas, shape, cx + dx, cy + dy, size * 0.28f, face, paint)
                    }
                } else icon(row * 4 + col, cx, cy)
                if (value("labels") == "on") {
                    paint.color = 0xB0FFFFFF.toInt()
                    val y = cy + size * 0.68f
                    canvas.drawRoundRect(cx - size * 0.35f, y, cx + size * 0.35f, y + h * 0.015f, 9f, 9f, paint)
                }
            }
        }
        val bar = RectF(w * 0.05f, h * 0.77f, w * 0.95f, h * 0.95f)
        if (dock != DockBg.NONE) {
            paint.color = withAlpha(dockColor, dockAlpha * 255 / 100)
            canvas.drawRoundRect(bar, corner * 0.8f, corner * 0.8f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = maxOf(1f, w * 0.006f)
            paint.color = if (glass != null) withAlpha(Color.WHITE, glass.edge * 255 / 100) else p.outlineVariant
            canvas.drawRoundRect(bar, corner * 0.8f, corner * 0.8f, paint)
            paint.style = Paint.Style.FILL
        }
        for (col in 0..3) icon(col + 2, left + step * col, bar.centerY())
    }
}
