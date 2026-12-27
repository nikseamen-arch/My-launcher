package dev.vulcanlauncher

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import dev.vulcanlauncher.home.HandOff
import dev.vulcanlauncher.home.HandOffEnd
import dev.vulcanlauncher.home.HandOffs
import dev.vulcanlauncher.home.REQ_WALLPAPER
import dev.vulcanlauncher.home.launch
import dev.vulcanlauncher.model.Crop
import dev.vulcanlauncher.model.MAX_ZOOM
import dev.vulcanlauncher.model.foldable
import dev.vulcanlauncher.model.moved
import dev.vulcanlauncher.model.place
import dev.vulcanlauncher.settings.MAX_SATURATION
import dev.vulcanlauncher.settings.WallpaperSpot
import dev.vulcanlauncher.settings.cropOf
import dev.vulcanlauncher.settings.keepPicked
import dev.vulcanlauncher.settings.onInnerScreen
import dev.vulcanlauncher.settings.pickedPhoto
import dev.vulcanlauncher.settings.saturationFilter
import dev.vulcanlauncher.settings.saturationOf
import dev.vulcanlauncher.settings.setPhoto
import dev.vulcanlauncher.settings.setWallpaper
import dev.vulcanlauncher.ui.CardButton
import dev.vulcanlauncher.ui.cardButton
import dev.vulcanlauncher.ui.cardGlass
import dev.vulcanlauncher.ui.cardWidth
import dev.vulcanlauncher.ui.glassPaneOver
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.systemInsets
import dev.vulcanlauncher.ui.text
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val STEP = 5
private const val ZOOM_STEPS = 100

/**
 * A photo placed as the wallpaper of the screen that is open now: dragged, zoomed, set on home, the lock screen or both.
 * On a foldable the same photo is then offered for the other screen, which the phone need only be folded or unfolded for:
 * this activity stays through that.
 */
class WallpaperActivity : VulcanActivity() {
    override val home
        get() = checkNotNull(MainActivity.running?.get())

    private var handOff: String? = null
    override val handOffs = HandOffs(read = { handOff }, write = { handOff = it }, ended = ::handedBack)

    private var photo: Bitmap? = null
    private var file: File? = null
    private var crop = Crop()
    private var saturation = 100
    private var onHome = true
    private var onLock = false
    private var inner = false
    /** The screens set since the photo was picked. */
    private val placed = HashSet<Boolean>()
    /** The photo is set on this screen: the other one is offered. */
    private var ready = false
    private var busy = false
    private lateinit var picture: CropView
    private lateinit var marks: MarksView
    private lateinit var panel: FrameLayout

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val h = MainActivity.running?.get()
        if (h == null || h.isDestroyed) return finish()
        store = h.store
        looks = h.looks
        applyOrientation()
        recolor()
        style()
        inner = onInnerScreen()
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(root)
        handOff = state?.getString("handOff")
        if (handOff != null) return // the picker's answer is on its way
        val spot = WallpaperSpot.of(lock = false, inner)
        val stored = setPhoto(spot) ?: return pick()
        crop = cropOf(spot)
        saturation = saturationOf(spot)
        load(stored)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("handOff", handOff)
    }

    @Suppress("DEPRECATION")
    private fun style() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (android.os.Build.VERSION.SDK_INT >= 28)
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
    }

    private fun pick() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        handOffs.launch(this, REQ_WALLPAPER, intent)
    }

    @Deprecated("Plain Activity result API is fine without androidx")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (MainActivity.running?.get()?.takeUnless { it.isDestroyed } == null) return finish()
        handOffs.result(requestCode, resultCode == RESULT_OK, data)
    }

    private fun handedBack(h: HandOff, end: HandOffEnd, data: Intent?) {
        if (end == HandOffEnd.FAILED) toast(R.string.no_app_handles)
        val uri = data?.data?.takeIf { end == HandOffEnd.DELIVERED }
        if (uri == null) {
            if (photo == null) finish()
            return
        }
        Thread {
                val kept = runCatching { keepPicked(uri) }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (kept.isFailure) {
                        toast(R.string.wallpaper_failed)
                        if (photo == null) finish()
                        return@runOnUiThread
                    }
                    crop = Crop()
                    placed.clear()
                    ready = false
                    load(pickedPhoto())
                }
            }
            .start()
    }

    private fun load(from: File) {
        Thread {
                val read = runCatching { BitmapFactory.decodeFile(from.path) }.getOrNull()
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (read == null) {
                        toast(R.string.wallpaper_failed)
                        if (photo == null) pick()
                        return@runOnUiThread
                    }
                    photo = read
                    file = from
                    build()
                }
            }
            .start()
    }

    // The phone was folded or unfolded, or turned: the same photo, for the screen that is open now.
    override fun onConfigurationChanged(config: Configuration) {
        super.onConfigurationChanged(config)
        if (!hasRoot || MainActivity.running?.get()?.takeUnless { it.isDestroyed } == null) return finish()
        recolor()
        val now = onInnerScreen()
        if (now != inner) {
            inner = now
            crop = Crop()
            ready = false
        }
        if (photo != null) build()
    }

    private fun build() {
        root.removeAllViews()
        picture = CropView()
        marks = MarksView()
        panel = FrameLayout(this)
        root.addView(picture, FrameLayout.LayoutParams(-1, -1))
        root.addView(marks, FrameLayout.LayoutParams(-1, -1))
        val pad = (12 * dp).toInt()
        val s = root.systemInsets()
        root.addView(
            panel,
            FrameLayout.LayoutParams(
                    cardWidth(resources.displayMetrics.widthPixels - 2 * pad, dp),
                    -2,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                )
                .apply { setMargins(pad, 0, pad, s.bars + pad) },
        )
        fillPanel()
    }

    private fun fillPanel() {
        panel.removeAllViews()
        panel.addView(if (ready) readyCard() else controls())
        marks.lock = onLock && !onHome
        marks.visibility = if (ready) View.GONE else View.VISIBLE
        marks.invalidate()
    }

    private val glass
        get() = cardGlass()

    private val ink
        get() = glass?.ink ?: m3.onSurface

    private val quiet
        get() = glass?.inkQuiet ?: m3.onSurfaceVariant

    private val accent
        get() = glass?.inkAccent ?: m3.primary

    private fun card(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val radius = (glass?.radius ?: 22) * dp
            // Over the photo itself, with no blur of its own: dense, for the words to read.
            background =
                glass?.let { home.glassPaneOver(it, radius) } ?: rounded(m3.surfaceContainer, radius)
            val pad = (16 * dp).toInt()
            setPadding(pad, pad, pad, pad)
            isClickable = true
        }

    private fun row(vararg buttons: View): LinearLayout =
        LinearLayout(this).apply {
            isBaselineAligned = false
            buttons.forEachIndexed { i, b ->
                addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = (8 * dp).toInt() })
            }
        }

    private fun below(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (top * dp).toInt() }

    private fun controls(): View =
        card().apply {
            val screen = if (inner) R.string.wallpaper_inner else R.string.wallpaper_cover
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    val name = getString(if (foldable(this@WallpaperActivity)) screen else R.string.wallpaper)
                    addView(text(name, 15f, quiet), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(
                        text(getString(R.string.wallpaper_other), 14f, accent, medium = true).apply {
                            gravity = Gravity.CENTER
                            minHeight = (44 * dp).toInt()
                            setPadding((12 * dp).toInt(), 0, (12 * dp).toInt(), 0)
                            background = pressable(null, 20 * dp, ink)
                            setOnClickListener { pick() }
                        },
                    )
                },
            )
            addView(row(spotButton(false), spotButton(true)), below(4))
            addView(
                slider(R.string.wallpaper_zoom, ZOOM_STEPS, ((crop.zoom - 1) / (MAX_ZOOM - 1) * ZOOM_STEPS).roundToInt()) {
                        val zoom = 1 + it * (MAX_ZOOM - 1) / ZOOM_STEPS
                        picture.change(0f, 0f, zoom / crop.zoom, picture.width / 2f, picture.height / 2f)
                    }
                    .also { picture.zoomBar = it.getChildAt(1) as SeekBar },
                below(8),
            )
            addView(
                slider(R.string.wallpaper_saturation, MAX_SATURATION / STEP, saturation / STEP) {
                    saturation = it * STEP
                    picture.recolor()
                },
                below(0),
            )
            addView(
                row(
                    button(R.string.cancel, false) { finish() },
                    button(R.string.wallpaper_set, true) { set() },
                ),
                below(8),
            )
        }

    private fun button(label: Int, chosen: Boolean, run: () -> Unit) =
        cardButton(CardButton(getString(label), run), chosen, glass, m3)

    /** Home or the lock screen, on or off; one of them always stays on. */
    private fun spotButton(lock: Boolean): View {
        val on = if (lock) onLock else onHome
        return button(if (lock) R.string.wallpaper_lock else R.string.wallpaper_home, on) {
                if (lock) onLock = !onLock else onHome = !onHome
                if (!onHome && !onLock) if (lock) onHome = true else onLock = true
                fillPanel()
            }
            .apply { isSelected = on }
    }

    private fun slider(label: Int, most: Int, at: Int, moved: (Int) -> Unit): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text(getString(label), 14f, quiet), LinearLayout.LayoutParams((110 * dp).toInt(), -2))
            addView(
                SeekBar(context).apply {
                    max = most
                    progress = at
                    contentDescription = getString(label)
                    progressTintList = ColorStateList.valueOf(accent)
                    thumbTintList = ColorStateList.valueOf(accent)
                    minimumHeight = (44 * dp).toInt()
                    setOnSeekBarChangeListener(
                        object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(b: SeekBar, i: Int, user: Boolean) {
                                if (user) moved(i)
                            }

                            override fun onStartTrackingTouch(b: SeekBar) {}

                            override fun onStopTrackingTouch(b: SeekBar) {}
                        },
                    )
                },
                LinearLayout.LayoutParams(0, -2, 1f),
            )
        }

    private fun set() {
        val bitmap = photo ?: return
        val from = file ?: return
        if (busy || picture.width <= 0) return
        busy = true
        val screen = inner
        val spots = listOf(false to onHome, true to onLock).filter { it.second }.map { WallpaperSpot.of(it.first, screen) }
        val (c, s) = crop to saturation
        val (w, h) = picture.width to picture.height
        Thread {
                val done = runCatching { setWallpaper(bitmap, from, spots, c, s, w, h) }
                done.exceptionOrNull()?.let { android.util.Log.w("Vulcan", "wallpaper not set", it) }
                runOnUiThread {
                    busy = false
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (done.isFailure) return@runOnUiThread toast(R.string.wallpaper_failed)
                    placed += screen
                    // Only one screen, or both are done.
                    if (!foldable(this) || placed.size == 2) {
                        toast(R.string.wallpaper_done)
                        return@runOnUiThread finish()
                    }
                    if (screen != inner) return@runOnUiThread // folded meanwhile: the other screen is already up
                    ready = true
                    fillPanel()
                }
            }
            .start()
    }

    private fun readyCard(): View =
        card().apply {
            val title = if (inner) R.string.wallpaper_inner_ready else R.string.wallpaper_cover_ready
            addView(text(getString(title), 17f, ink, medium = true))
            addView(
                text(getString(if (inner) R.string.wallpaper_fold else R.string.wallpaper_unfold), 14f, quiet),
                below(4),
            )
            addView(
                row(button(R.string.wallpaper_other, false) { pick() }, button(R.string.done, true) { finish() }),
                below(14),
            )
        }

    /** The photo under a finger: one drags it, two zoom it. */
    private inner class CropView : View(this@WallpaperActivity) {
        var zoomBar: SeekBar? = null
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val at = Matrix()
        private var lastX = 0f
        private var lastY = 0f
        private var fingers = 0
        private val pinch =
            ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(d: ScaleGestureDetector): Boolean {
                        change(0f, 0f, d.scaleFactor, d.focusX, d.focusY)
                        return true
                    }
                },
            )

        init {
            contentDescription = getString(R.string.wallpaper)
            recolor()
        }

        fun recolor() {
            paint.colorFilter = saturationFilter(saturation)
            invalidate()
        }

        fun change(dx: Float, dy: Float, by: Float, fx: Float, fy: Float) {
            val p = photo ?: return
            if (width <= 0 || height <= 0) return
            crop = moved(crop, dx, dy, by, fx, fy, p.width, p.height, width, height)
            zoomBar?.progress = ((crop.zoom - 1) / (MAX_ZOOM - 1) * ZOOM_STEPS).roundToInt()
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val p = photo ?: return
            val to = place(crop, p.width, p.height, width, height)
            at.setScale(to.scale, to.scale)
            at.postTranslate(to.x, to.y)
            canvas.drawBitmap(p, at, paint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (ready) return true
            pinch.onTouchEvent(e)
            var x = 0f
            var y = 0f
            val up = if (e.actionMasked == MotionEvent.ACTION_POINTER_UP) e.actionIndex else -1
            var n = 0
            for (i in 0 until e.pointerCount) if (i != up) {
                x += e.getX(i)
                y += e.getY(i)
                n++
            }
            if (n > 0) {
                x /= n
                y /= n
                // A finger more or less moves the middle of them, not the photo.
                if (n == fingers && e.actionMasked == MotionEvent.ACTION_MOVE) change(x - lastX, y - lastY, 1f, x, y)
                lastX = x
                lastY = y
            }
            fingers = n
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> panel.animate().alpha(0.2f).setDuration(120).start()
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    fingers = 0
                    panel.animate().alpha(1f).setDuration(120).start()
                }
            }
            return true
        }
    }

    /** What will stand on the photo: home's own icons and widgets where they are, or the lock screen's clock. */
    private inner class MarksView : View(this@WallpaperActivity) {
        var lock = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val at = IntArray(2)

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        /** The items of home's page and dock, if home is laid out for this very screen. */
        private fun items(): List<RectF> {
            val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed } ?: return emptyList()
            if (h.root.width != width || h.root.height != height) return emptyList()
            val pages: List<ViewGroup> =
                listOfNotNull(h.pages.getOrNull(h.workspace.current)) + h.dockPages.take(1)
            return pages.flatMap { page ->
                (0 until page.childCount).map(page::getChildAt).filter { it.visibility == VISIBLE && it.width > 0 }.map { v ->
                    v.getLocationInWindow(at)
                    RectF(at[0].toFloat(), at[1].toFloat(), (at[0] + v.width).toFloat(), (at[1] + v.height).toFloat())
                }
            }
        }

        private fun clock(canvas: Canvas, y: Float) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 72 * dp
            val now = Date()
            canvas.drawText(DateFormat.getTimeInstance(DateFormat.SHORT).format(now), width / 2f, y, paint)
            paint.textSize = 16 * dp
            val day = SimpleDateFormat("EEE, d MMMM", Locale.getDefault()).format(now)
            canvas.drawText(day, width / 2f, y + 32 * dp, paint)
        }

        private fun mark(canvas: Canvas, r: RectF) {
            val round = minOf(16 * dp, minOf(r.width(), r.height()) / 3)
            paint.style = Paint.Style.FILL
            paint.color = 0x33FFFFFF
            canvas.drawRoundRect(r, round, round, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp
            paint.color = 0x80FFFFFF.toInt()
            canvas.drawRoundRect(r, round, round, paint)
        }

        override fun onDraw(canvas: Canvas) {
            if (lock) return clock(canvas, height * 0.22f)
            val real = items()
            if (real.isNotEmpty())
                return real.forEach {
                    it.inset(4 * dp, 4 * dp)
                    mark(canvas, it)
                }
            // Home isn't laid out for this screen yet: just where icons usually are.
            clock(canvas, height * 0.18f)
            val columns = if (inner) 8 else 4
            val cell = width / columns.toFloat()
            for (row in 0..1) for (c in 0 until columns) {
                val x = cell * (c + 0.5f)
                val y = height * 0.52f + row * 88 * dp
                mark(canvas, RectF(x - 26 * dp, y - 26 * dp, x + 26 * dp, y + 26 * dp))
            }
        }
    }
}
