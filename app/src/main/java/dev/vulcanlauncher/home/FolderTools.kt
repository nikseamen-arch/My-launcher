package dev.vulcanlauncher.home

import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.icons.withProfileBadge
import dev.vulcanlauncher.model.App
import dev.vulcanlauncher.model.labelOrder
import dev.vulcanlauncher.model.matchScore
import dev.vulcanlauncher.ui.Toggle
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.iconButton
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.pageTint
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.readAsSwitch
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.styleFullscreenDialog
import dev.vulcanlauncher.ui.text

// What an open folder's two buttons do: pick its apps, and set how folders look.

/** An open folder's buttons: [add] picks its apps, [reopen] shows it again at once after its look changed. */
class FolderTools(val add: () -> Unit, val reopen: () -> Unit)

/** The columns of a folder with none set: as wide as a phone holds, more on a wide screen. */
fun folderAutoCols(wide: Boolean) = if (wide) 6 else 4

/** The icon size, px, with which [cols] of them [gap] apart fit [avail]: [size], or smaller down to [least]. */
fun fitFolderIcon(size: Int, avail: Int, cols: Int, gap: Int, least: Int): Int =
    minOf(size, avail / maxOf(1, cols) - gap).coerceAtLeast(minOf(size, least))

/** The grids offered for a folder, as columns and rows; the unfolded screen has wider ones too. */
fun folderGrids(wide: Boolean): List<Pair<Int, Int>> =
    listOf(3 to 3, 4 to 3, 4 to 4, 5 to 4, 5 to 5) + if (wide) listOf(6 to 4, 6 to 5) else emptyList()

/** How folders look, over the open one: each change shows on it at once. For all folders. */
fun MainActivity.folderView(reopen: () -> Unit) {
    val preview = looks.str("folderPreview")
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun pill(label: String) =
        text(label + "  ▾", 15f, m3.onSurface).apply {
            gravity = Gravity.CENTER
            minHeight = (40 * dp).toInt()
            minWidth = (92 * dp).toInt()
            setPadding((16 * dp).toInt(), 0, (14 * dp).toInt(), 0)
            background = rounded(0, 20 * dp, m3.outline, dp)
        }
    fun choose(title: Int, names: List<String>, at: Int, picked: (Int) -> Unit) {
        sheet()
            .setTitle(title)
            .setSingleChoiceItems(names.toTypedArray(), at) { d, i ->
                d.dismiss()
                picked(i)
            }
            .show()
    }
    fun fill() {
        body.removeAllViews()
        val wide = store.inner
        val grids = folderGrids(wide)
        val auto = getString(R.string.folderGrid_auto)
        val names = listOf(auto) + grids.map { (c, r) -> getString(R.string.review_grid, c, r) }
        val cols = looks.str("folderCols").toIntOrNull()
        val rows = looks.str("folderRows").toIntOrNull()
        val at = if (cols == null && rows == null) 0 else grids.indexOf(cols to rows) + 1
        // One set number by number in Settings has no entry here: it shows as it is.
        val now =
            if (cols == null && rows == null) auto
            else "${cols ?: auto} × ${rows ?: auto}"
        val screen =
            if (!looks.on("foldLayout") || !dev.vulcanlauncher.model.foldable(this)) R.string.folder_view_grid_info
            else if (wide) R.string.folder_view_inner
            else R.string.folder_view_cover
        body.addView(
            listItem(null, getString(R.string.folder_view_grid), getString(screen), trailing = pill(now)) {
                choose(R.string.folder_view_grid, names, if (at == 0 && cols != null) -1 else at) { i ->
                    val grid = grids.getOrNull(i - 1)
                    looks["folderCols"] = grid?.first?.toString() ?: "auto"
                    looks["folderRows"] = grid?.second?.toString() ?: "auto"
                    fill()
                    reopen()
                }
            },
        )
        val over = looks.str("folderWindow") != "fullscreen"
        val toggle = Toggle(this, over)
        body.addView(
            listItem(
                    null,
                    getString(R.string.folder_view_over),
                    getString(R.string.folder_view_over_info),
                    trailing = toggle,
                ) {
                    toggle.checked = !toggle.checked
                    looks["folderWindow"] = if (toggle.checked) "popup" else "fullscreen"
                    reopen()
                }
                .apply { readAsSwitch(toggle) },
        )
        val sizes =
            listOf(
                "grid" to getString(R.string.review_grid, 2, 2),
                "grid3" to getString(R.string.review_grid, 3, 3),
            )
        val style = looks.str("folderPreview")
        val shown =
            sizes.firstOrNull { it.first == style }?.second
                ?: getString(PREVIEW_NAMES[PREVIEWS.indexOf(style).coerceAtLeast(0)])
        body.addView(
            listItem(
                null,
                getString(R.string.folder_view_icon),
                getString(R.string.folder_view_icon_info),
                trailing = pill(shown),
            ) {
                val at3 = sizes.indexOfFirst { it.first == style }
                choose(R.string.folder_view_icon, sizes.map { it.second }, at3) { i ->
                    looks["folderPreview"] = sizes[i].first
                    fill()
                }
            },
        )
        body.addView(
            text(getString(R.string.folder_view_note), 13f, m3.onSurfaceVariant).apply {
                setPaddingRelative((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
            },
        )
    }
    fill()
    sheet()
        .setTitle(R.string.folder_view)
        .setView(body)
        .setPositiveButton(R.string.done, null)
        // Folder icons are drawn anew only once: it closes the folder, and the icons are what is to be seen.
        .setOnDismissListener { if (!isDestroyed && looks.str("folderPreview") != preview) rebuild() }
        .show()
}

/**
 * Ticks folder [title]'s apps on the whole screen: those in it ([current], app keys) first, then all the others, with
 * the folder an app is in now ([where]). [done] gets the keys of the ticked ones, the kept ones in their order and new
 * ones after them; apps that can't be shown now (a locked Private Space, one being updated) stay as they were.
 */
fun MainActivity.pickFolderApps(
    title: String,
    current: List<String>,
    where: Map<String, String>,
    done: (List<String>) -> Unit,
) {
    val glass = glassFor("folder")
    val ink = glass?.ink ?: m3.onSurface
    val quiet = glass?.inkQuiet ?: m3.onSurfaceVariant
    val accent = glass?.inkAccent ?: m3.primary
    val card = if (glass == null) m3.surfaceContainer else (if (glass.dark) 0x17FFFFFF else 0x8CFFFFFF.toInt())
    val line = ink and 0xFFFFFF or 0x1F000000
    val pad = (16 * dp).toInt()
    val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
    val chosen = LinkedHashSet(current)
    val inside = current.mapNotNull { repo.app(it) }.filter { !repo.spaces.isPrivate(it) }
    val others =
        repo.apps.values
            .filter { !repo.spaces.isPrivate(it) && it.key !in chosen }
            .sortedWith(compareBy(labelOrder()) { repo.label(it) })

    lateinit var ready: View
    fun showReady() {
        val changed = chosen != current.toSet()
        ready.isEnabled = changed
        ready.alpha = if (changed) 1f else 0.4f
    }

    // A heading, or an app with whether it is the first and the last of its card.
    class Row(val heading: String?, val app: App?, val first: Boolean = false, val last: Boolean = false)

    fun rows(q: String): List<Row> {
        fun section(heading: String, apps: List<App>): List<Row> {
            val shown = if (q.isEmpty()) apps else apps.filter { matchScore(repo.label(it), q) > 0 }
            if (shown.isEmpty()) return emptyList()
            return listOf(Row(heading, null)) +
                shown.mapIndexed { i, app -> Row(null, app, i == 0, i == shown.lastIndex) }
        }
        val name = title.ifEmpty { getString(R.string.folder) }
        return section(getString(R.string.folder_picker_in, name), inside) +
            section(getString(R.string.tab_all), others)
    }
    var list = rows("")

    fun rowView(row: Row): View {
        if (row.app == null)
            return text(row.heading.orEmpty(), 14f, quiet).apply {
                setPaddingRelative((26 * dp).toInt(), (14 * dp).toInt(), pad, (8 * dp).toInt())
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            }
        val app = row.app
        val check = CheckRing(this, accent, quiet).apply { checked = app.key in chosen }
        val words =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = (58 * dp).toInt()
                setPaddingRelative(0, (6 * dp).toInt(), pad, (6 * dp).toInt())
                val name = repo.label(app)
                addView(text(if (repo.spaces.isWork(app)) getString(R.string.work_app, name) else name, 17f, ink))
                where[app.key]?.let { addView(text(getString(R.string.folder_picker_now, it), 13f, quiet)) }
            }
        val r = 24 * dp
        val top = if (row.first) r else 0f
        val low = if (row.last) r else 0f
        val face =
            GradientDrawable().apply {
                setColor(card)
                cornerRadii = floatArrayOf(top, top, top, top, low, low, low, low)
            }
        val line1 =
            LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = face
                addView(
                    check,
                    LinearLayout.LayoutParams((24 * dp).toInt(), (24 * dp).toInt()).apply { marginStart = pad },
                )
                addView(
                    ImageView(context).apply {
                        setImageDrawable(withProfileBadge(context, repo.icon(app), repo.badgeKey(app.pkg, app.serial)))
                    },
                    LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt()).apply {
                        marginStart = pad
                        marginEnd = pad
                    },
                )
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(words, LinearLayout.LayoutParams(-1, -2))
                        if (!row.last)
                            addView(
                                View(context).apply { setBackgroundColor(line) },
                                LinearLayout.LayoutParams(-1, dp.toInt()),
                            )
                    },
                    LinearLayout.LayoutParams(0, -2, 1f),
                )
                setOnClickListener {
                    check.checked = !check.checked
                    if (check.checked) chosen += app.key else chosen -= app.key
                    showReady()
                }
                accessibilityDelegate =
                    object : View.AccessibilityDelegate() {
                        override fun onInitializeAccessibilityNodeInfo(v: View, info: AccessibilityNodeInfo) {
                            super.onInitializeAccessibilityNodeInfo(v, info)
                            info.className = CheckBox::class.java.name
                            info.isCheckable = true
                            info.isChecked = check.checked
                        }
                    }
            }
        return LinearLayout(this).apply {
            setPadding((10 * dp).toInt(), 0, (10 * dp).toInt(), 0)
            addView(line1, LinearLayout.LayoutParams(-1, -2))
        }
    }
    val adapter =
        object : BaseAdapter() {
            override fun getCount() = list.size

            override fun getItem(p: Int) = list[p]

            override fun getItemId(p: Int) = p.toLong()

            override fun getView(p: Int, convert: View?, parent: ViewGroup) = rowView(list[p])
        }
    val ime = getSystemService(InputMethodManager::class.java)
    val heading =
        text(getString(R.string.folder_picker), 21f, ink, medium = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
    val field =
        EditText(this).apply {
            visibility = View.GONE
            hint = getString(R.string.search_apps)
            setSingleLine()
            textSize = 18f
            setTextColor(ink)
            setHintTextColor(quiet)
            background = null
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            addTextChangedListener(
                object : TextWatcher {
                    override fun afterTextChanged(e: Editable?) {
                        list = rows(e.toString().trim())
                        adapter.notifyDataSetChanged()
                    }

                    override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, af: Int) {}

                    override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                },
            )
        }
    fun search(on: Boolean) {
        heading.visibility = if (on) View.GONE else View.VISIBLE
        field.visibility = if (on) View.VISIBLE else View.GONE
        if (on) {
            field.requestFocus()
            ime.showSoftInput(field, 0)
        } else {
            ime.hideSoftInputFromWindow(field.windowToken, 0)
            field.setText("")
        }
    }
    ready =
        text(getString(R.string.done), 17f, accent, medium = true).apply {
            gravity = Gravity.CENTER
            minHeight = (48 * dp).toInt()
            setPadding((12 * dp).toInt(), 0, (12 * dp).toInt(), 0)
            background = pressable(null, 24 * dp, ink)
            setOnClickListener {
                dialog.dismiss()
                done(chosen.toList())
            }
        }
    showReady()
    val bar =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding((4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt(), (4 * dp).toInt())
            addView(
                iconButton("back", getString(R.string.back), ink) {
                    if (field.visibility == View.VISIBLE) search(false) else dialog.dismiss()
                },
            )
            addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = (4 * dp).toInt() })
            addView(field, LinearLayout.LayoutParams(0, -2, 1f))
            addView(ready)
            addView(
                iconButton("search", getString(R.string.search_apps), ink) { search(field.visibility != View.VISIBLE) },
            )
        }
    val apps =
        ListView(this).apply {
            this.adapter = adapter
            divider = null
            selector = ColorDrawable(0)
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, insets.bottom + pad)
        }
    dialog.setContentView(
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(insets.left, insets.top, insets.right, 0)
            addView(bar, LinearLayout.LayoutParams(-1, -2))
            addView(apps, LinearLayout.LayoutParams(-1, 0, 1f))
        },
    )
    styleFullscreenDialog(dialog)
    dialog.window?.apply {
        if (glass == null) return@apply
        var blurred = false
        if (Build.VERSION.SDK_INT >= 31 && windowManager.isCrossWindowBlurEnabled) {
            addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            attributes = attributes.apply { blurBehindRadius = (64 * dp).toInt() }
            blurred = true
        }
        val tint = glass.pageTint(blurred)
        val alpha = maxOf(tint ushr 24, if (blurred) 0xD0 else 0xF8)
        setBackgroundDrawable(ColorDrawable((alpha shl 24) or (tint and 0xFFFFFF)))
        if (Build.VERSION.SDK_INT >= 30) {
            val light =
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            insetsController?.setSystemBarsAppearance(if (glass.dark) 0 else light, light)
        }
    }
    dialog.setOnDismissListener { dialogs -= dialog }
    dialogs += dialog
    dialog.show()
}

/** A round tick box: a ring, filled with a tick when [checked]. The row it is in says so to accessibility services. */
private class CheckRing(a: MainActivity, private val on: Int, private val off: Int) : View(a) {
    private val dp = a.dp
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = Path()
    private val mark = dev.vulcanlauncher.ui.onColor(on)

    var checked = false
        set(v) {
            field = v
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val r = c - 1.5f * dp
        if (!checked) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.8f * dp
            paint.color = off
            canvas.drawCircle(c, c, r, paint)
            return
        }
        paint.style = Paint.Style.FILL
        paint.color = on or 0xFF000000.toInt()
        canvas.drawCircle(c, c, r + dp, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f * dp
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = mark
        val s = width / 24f
        tick.rewind()
        tick.moveTo(7f * s, 12.4f * s)
        tick.lineTo(10.6f * s, 16f * s)
        tick.lineTo(17f * s, 8.8f * s)
        canvas.drawPath(tick, paint)
    }
}
