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
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import dev.vulcanlauncher.home.HandOff
import dev.vulcanlauncher.home.HandOffEnd
import dev.vulcanlauncher.home.HandOffs
import dev.vulcanlauncher.home.REQ_WALLPAPER
import dev.vulcanlauncher.home.launch
import dev.vulcanlauncher.model.Crop
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.model.MAX_ZOOM
import dev.vulcanlauncher.model.foldable
import dev.vulcanlauncher.model.moved
import dev.vulcanlauncher.model.place
import dev.vulcanlauncher.settings.MAX_SATURATION
import dev.vulcanlauncher.settings.WallpaperSpot
import dev.vulcanlauncher.settings.cropOf
import dev.vulcanlauncher.settings.dockShot
import dev.vulcanlauncher.settings.homePicture
import dev.vulcanlauncher.settings.homeShot
import dev.vulcanlauncher.settings.keepPicked
import dev.vulcanlauncher.settings.keepShot
import dev.vulcanlauncher.settings.keptShot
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

/** How tall the two screens' small pictures are, in dp. */
private const val THUMB_DP = 84

/**
 * A photo placed as the wallpaper of the screen that is open now: dragged, zoomed, set on home, the lock screen or both.
 * On a foldable each screen keeps its own: folding or unfolding the phone, which this activity stays through, brings up
 * the wallpaper of the screen that opened. Only once a photo is set is the same one offered for the other screen.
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
    /** A photo as it is being placed. */
    private data class Placing(val file: File, val crop: Crop, val saturation: Int)

    /** What was being placed on the other screen, not set yet: there again once it opens. */
    private var elsewhere: Placing? = null
    /** Counts the photos asked for: only the last one read is shown. */
    private var asked = 0
    private var loading = false
    /** The screens set since the photo was picked. */
    private val placed = HashSet<Boolean>()
    /** The photo is set on this screen: the other one is offered. */
    private var ready = false
    private var busy = false
    private lateinit var picture: CropView
    private lateinit var marks: MarksView
    private lateinit var panel: FrameLayout
    /** The two buttons at the top: home (or the clock) over the photo, and the panel, shown or not. */
    private lateinit var switches: FrameLayout
    private var marksOn = true
    private var panelOn = true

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
        load(own() ?: return pick())
    }

    /** The wallpaper set from here on the screen that is open now. */
    private fun own(): Placing? {
        val spot = WallpaperSpot.of(lock = false, inner)
        return setPhoto(spot)?.let { Placing(it, cropOf(spot), saturationOf(spot)) }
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
        val to = pickedPhoto(inner)
        Thread {
                val kept = runCatching { keepPicked(uri, to) }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (kept.isFailure) {
                        toast(R.string.wallpaper_failed)
                        if (photo == null) finish()
                        return@runOnUiThread
                    }
                    placed.clear()
                    ready = false
                    load(Placing(to, Crop(), saturation))
                }
            }
            .start()
    }

    private fun load(next: Placing) {
        val turn = ++asked
        loading = true
        // Nothing to set until it is read: the photo of before must not go to this screen.
        root.removeAllViews()
        Thread {
                val read = runCatching { BitmapFactory.decodeFile(next.file.path) }.getOrNull()
                runOnUiThread {
                    if (isFinishing || isDestroyed || turn != asked) return@runOnUiThread
                    loading = false
                    if (read == null) {
                        toast(R.string.wallpaper_failed)
                        if (photo == null) pick() else build()
                        return@runOnUiThread
                    }
                    photo = read
                    file = next.file
                    crop = next.crop
                    saturation = next.saturation
                    build()
                }
            }
            .start()
    }

    // The phone was folded or unfolded, or turned.
    override fun onConfigurationChanged(config: Configuration) {
        super.onConfigurationChanged(config)
        if (!hasRoot || MainActivity.running?.get()?.takeUnless { it.isDestroyed } == null) return finish()
        recolor()
        val now = onInnerScreen()
        if (now != inner) {
            inner = now
            return otherScreen()
        }
        if (photo != null && !loading) build()
    }

    /** The other screen has opened: its own wallpaper, or the photo just set, which was offered for it. */
    private fun otherScreen() {
        val offered = ready || busy
        val left = file?.takeIf { !offered && !loading }?.let { Placing(it, crop, saturation) }
        val here = elsewhere
        elsewhere = left
        ready = false
        if (photo == null && !loading) return // the picker is still to answer
        val same = file?.let { Placing(it, Crop(), saturation) }
        load((if (offered) same else here ?: own() ?: same) ?: return pick())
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
        switches = FrameLayout(this)
        root.addView(
            switches,
            FrameLayout.LayoutParams(
                    cardWidth(resources.displayMetrics.widthPixels - 2 * pad, dp),
                    -2,
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                )
                .apply { setMargins(pad, s.top + (8 * dp).toInt(), pad, 0) },
        )
        fillPanel()
        readSmall()
    }

    private fun fillPanel() {
        panel.removeAllViews()
        thumbs.clear()
        panel.visibility = if (panelOn || ready) View.VISIBLE else View.GONE
        panel.addView(if (ready) readyCard() else controls())
        marks.lock = onLock && !onHome
        marks.visibility = if (ready || !marksOn) View.GONE else View.VISIBLE
        marks.invalidate()
        switches.removeAllViews()
        if (ready) return
        val what =
            when {
                marks.lock -> if (marksOn) R.string.wallpaper_hide_clock else R.string.wallpaper_show_clock
                else -> if (marksOn) R.string.wallpaper_hide_home else R.string.wallpaper_show_home
            }
        switches.addView(
            row(
                switch(what) { marksOn = !marksOn },
                switch(if (panelOn) R.string.wallpaper_hide_panel else R.string.wallpaper_show_panel) {
                    panelOn = !panelOn
                },
            ),
        )
    }

    /** A button straight on the photo: on a dense pane of its own, for its words to read over any picture. */
    private fun switch(label: Int, flip: () -> Unit): View =
        FrameLayout(this).apply {
            background =
                glass?.let { home.glassPaneOver(dense(it), 20 * dp) } ?: rounded(m3.surfaceContainer, 20 * dp)
            val press = {
                flip()
                fillPanel()
            }
            addView(button(label, false, press), FrameLayout.LayoutParams(-1, -1))
        }

    private val glass
        get() = cardGlass()

    private val ink
        get() = glass?.ink ?: m3.onSurface

    private val quiet
        get() = glass?.inkQuiet ?: m3.onSurfaceVariant

    private val accent
        get() = glass?.inkAccent ?: m3.primary

    /** All but solid: home's own icons and labels are under it and must not mix with its words. */
    private fun dense(style: GlassStyle) = style.copy(opacity = maxOf(style.opacity, 97))

    private fun card(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val radius = (glass?.radius ?: 22) * dp
            // Over the photo itself, with no blur of its own: dense, for the words to read.
            background =
                glass?.let { home.glassPaneOver(dense(it), radius) } ?: rounded(m3.surfaceContainer, radius)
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
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    if (foldable(this@WallpaperActivity)) {
                        addView(thumb(false))
                        addView(
                            thumb(true),
                            LinearLayout.LayoutParams(-2, -2).apply { marginStart = (14 * dp).toInt() },
                        )
                        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
                    } else {
                        val name = text(getString(R.string.wallpaper), 15f, quiet)
                        addView(name, LinearLayout.LayoutParams(0, -2, 1f))
                    }
                    addView(
                        text(getString(R.string.wallpaper_other), 14f, accent, medium = true).apply {
                            gravity = Gravity.CENTER
                            minHeight = (44 * dp).toInt()
                            // On two lines beside the pictures, for a narrow cover screen.
                            if (foldable(this@WallpaperActivity)) maxWidth = (110 * dp).toInt()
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

    /** What each screen's home shows, small; null: not known. Read once per [build]. */
    private val small = HashMap<Boolean, Bitmap?>()

    /** Reads [small] off the main thread and shows it where the panel already stands. */
    private fun readSmall() {
        if (!foldable(this)) return
        Thread {
                val read =
                    listOf(false, true).associateWith { screen ->
                        runCatching {
                                homePicture(screen)?.path?.let { path ->
                                    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(path, size)
                                    val sample = maxOf(1, (size.outHeight / (THUMB_DP * dp)).toInt())
                                    BitmapFactory.decodeFile(
                                        path,
                                        BitmapFactory.Options().apply { inSampleSize = sample },
                                    )
                                }
                            }
                            .getOrNull()
                    }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    small.putAll(read)
                    for ((screen, view) in thumbs) view.setImageBitmap(small[screen])
                }
            }
            .start()
    }

    private val thumbs = HashMap<Boolean, ImageView>()

    /**
     * The wallpaper of the cover or the [screen] = inner one, only to look at: Android sets one on the open screen
     * alone, so a tap on the other's says to open it. The open screen's is outlined.
     */
    private fun thumb(screen: Boolean): View {
        val here = screen == inner
        val round = 10 * dp
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val image =
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(ink and 0xFFFFFF or 0x14000000, round)
                    clipToOutline = true
                    foreground =
                        if (here) rounded(0, round, accent, 2.5f * dp)
                        else rounded(0, round, ink and 0xFFFFFF or 0x40000000, dp)
                    setImageBitmap(small[screen])
                }
            thumbs[screen] = image
            val w = if (screen) THUMB_DP * 0.93f else THUMB_DP * 0.45f
            addView(image, LinearLayout.LayoutParams((w * dp).toInt(), (THUMB_DP * dp).toInt()))
            val name = if (screen) R.string.wallpaper_inner_short else R.string.wallpaper_cover_short
            addView(text(getString(name), 12.5f, if (here) ink else quiet), below(6).apply { width = -2 })
            contentDescription = getString(if (screen) R.string.wallpaper_inner else R.string.wallpaper_cover)
            isSelected = here
            setOnClickListener {
                if (!here) toast(if (screen) R.string.wallpaper_open_inner else R.string.wallpaper_open_cover)
            }
        }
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
                val done = runCatching { setWallpaper(bitmap, from, spots, c, s, w, h) { onInnerScreen() == screen } }
                done.exceptionOrNull()?.let { android.util.Log.w("Vulcan", "wallpaper not set", it) }
                runOnUiThread {
                    busy = false
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (done.isFailure) return@runOnUiThread toast(R.string.wallpaper_failed)
                    if (done.getOrNull() == false) return@runOnUiThread toast(R.string.wallpaper_folded)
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

    /** The buttons step back while the photo is under a finger. */
    private fun dim(alpha: Float) =
        listOf(panel, switches).forEach { it.animate().alpha(alpha).setDuration(120).start() }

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
                MotionEvent.ACTION_DOWN -> dim(0.2f)
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    fingers = 0
                    dim(1f)
                }
            }
            return true
        }
    }

    /** What will stand on the photo: home itself, its icons and widgets, or the lock screen's clock. */
    private inner class MarksView : View(this@WallpaperActivity) {
        var lock = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private var desk: Bitmap? = null
        private var dock: Bitmap? = null

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
            desk = null
            dock = null
            post { if (isAttachedToWindow && width == w && height == h) shoot() }
        }

        private fun shoot() {
            val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed } ?: return
            val screen = inner
            val (w, tall) = width to height
            desk = h.homeShot(w, tall)
            val live = desk
            invalidate()
            Thread {
                    if (live != null) return@Thread h.keepShot(live, screen)
                    // Folded or unfolded meanwhile: home as it was when last seen on this screen, else its dock.
                    val kept = h.keptShot(screen, w, tall)
                    runOnUiThread {
                        if (!isAttachedToWindow || h.isDestroyed) return@runOnUiThread
                        desk = kept
                        if (kept == null) dock = h.dockShot()
                        invalidate()
                    }
                }
                .start()
        }

        private fun clock(canvas: Canvas, y: Float) {
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 72 * dp
            val now = Date()
            canvas.drawText(DateFormat.getTimeInstance(DateFormat.SHORT).format(now), width / 2f, y, paint)
            paint.textSize = 16 * dp
            val day = SimpleDateFormat("EEE, d MMMM", Locale.getDefault()).format(now)
            canvas.drawText(day, width / 2f, y + 32 * dp, paint)
        }

        override fun onDraw(canvas: Canvas) {
            // Under the buttons at the top.
            if (lock) return clock(canvas, maxOf(height * 0.22f, 176 * dp))
            paint.color = Color.WHITE
            desk?.let {
                return canvas.drawBitmap(it, 0f, 0f, paint)
            }
            dock?.let {
                val fit = minOf(1f, (width - 24 * dp) / it.width)
                val at = Matrix().apply { setScale(fit, fit) }
                at.postTranslate((width - it.width * fit) / 2, height - it.height * fit - 24 * dp)
                canvas.drawBitmap(it, at, paint)
            }
        }
    }
}
