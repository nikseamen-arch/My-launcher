package dev.vulcanlauncher.home

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.drawer.EASE
import dev.vulcanlauncher.model.NOW
import dev.vulcanlauncher.showSettings
import dev.vulcanlauncher.ui.Toggle
import dev.vulcanlauncher.ui.glass
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tick
import dev.vulcanlauncher.ui.tint
import kotlin.math.abs

/**
 * The hold-home overview's surface, with a News card before the first page, as One UI has its media page there: swipe
 * right on the first page (or tap the card's edge) to bring it in, and switch the page on or off.
 */
@SuppressLint("ViewConstructor")
class NewsShade(private val a: MainActivity) : FrameLayout(a), ViewTreeObserver.OnPreDrawListener {
    /** Without Premium News there is no such page to offer, and the overview has the pages alone. */
    private val ready = a.newsAvailable()
    private val card = card()
    /** How far the card is in: 0 beside the first page, 1 in its place. */
    private var shown = 0f
    private var anim: android.animation.ValueAnimator? = null
    private var live = true

    private val slop = ViewConfiguration.get(a).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var from = 0f
    private var dragging = false
    private var velocity: VelocityTracker? = null

    init {
        addView(card, LayoutParams(maxOf(1, a.workspace.width), maxOf(1, a.workspace.height)))
        card.pivotX = 0f
        card.pivotY = 0f
        card.visibility = View.INVISIBLE
    }

    /** From one page's card to the next on screen (16 dp between them, as DragController.springLoad's). */
    private fun pitch() = a.workspace.width * a.workspace.scaleX + 16 * a.dp

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(this)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(this)
        velocity?.recycle()
        velocity = null
        super.onDetachedFromWindow()
    }

    /** Keeps the card beside the first page while the pages shrink, scroll and follow the finger. */
    override fun onPreDraw(): Boolean {
        val page = a.pages.firstOrNull()
        if (!live || !ready || page == null || !page.isLaidOut) return true
        val ws = a.workspace
        val shift = shown * pitch()
        if (ws.translationX != shift) ws.translationX = shift
        val p = IntArray(2).also(page::getLocationInWindow)
        val o = IntArray(2).also(::getLocationInWindow)
        card.scaleX = ws.scaleX
        card.scaleY = ws.scaleY
        card.translationX = p[0] - o[0] - pitch()
        card.translationY = (p[1] - o[1]).toFloat()
        card.visibility = View.VISIBLE
        return true
    }

    /** The overview closes: the pages go back to their place. */
    fun end() {
        if (!live) return
        live = false
        anim?.cancel()
        if (shown > 0f) a.workspace.animate().translationX(0f).setDuration(200).start()
    }

    private fun settle(open: Boolean) {
        anim?.cancel()
        anim =
            android.animation.ValueAnimator.ofFloat(shown, if (open) 1f else 0f).apply {
                duration = 260
                interpolator = EASE
                addUpdateListener {
                    shown = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!ready) return super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = ev.x
            downY = ev.y
            dragging = false
            velocity?.recycle()
            velocity = VelocityTracker.obtain()
        }
        velocity?.addMovement(ev)
        val dx = ev.x - downX
        if (!dragging && ev.actionMasked == MotionEvent.ACTION_MOVE && ev.pointerCount == 1) {
            val sideways = abs(dx) > slop && abs(dx) > abs(ev.y - downY)
            // Closed, only a swipe right from the first page is the card's; the pages take the others.
            if (sideways && (shown > 0f || dx > 0 && a.workspace.current == 0)) {
                dragging = true
                anim?.cancel()
                from = shown
                downX = ev.x
                val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
                return true
            }
        }
        if (!dragging) return super.dispatchTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                shown = (from + dx / pitch()).coerceIn(0f, 1f)
                invalidate()
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                val vx = velocity?.run {
                    computeCurrentVelocity(1000)
                    xVelocity
                } ?: 0f
                settle(if (abs(vx) > 400 * a.dp) vx > 0 else shown > 0.5f)
            }
        }
        return true
    }

    private fun isOn() = a.looks.str("nowPage") == "news" && a.looks.str("g_swipeRight") == "now"

    private fun turn(on: Boolean) {
        a.looks["nowPage"] = if (on) "news" else "off"
        if (on && a.looks.str("g_swipeRight") != "now") a.looks["g_swipeRight"] = "now"
        a.workspace.onEdgePull = if (a.looks.str("g_swipeRight") == "now") a::pullNow else null
        a.nowAhead.clear()
        if (on) a.nowAhead.prepare()
        a.root.tick()
    }

    /** Laid out at a page's full size and shrunk with it, so its text is larger than it looks on screen. */
    private fun card(): View {
        val glass = a.glassFor("news")
        val ink = glass?.ink ?: a.m3.onSurface
        val quiet = glass?.inkQuiet ?: a.m3.onSurfaceVariant
        val pad = (28 * a.dp).toInt()
        val radius = 28 * a.dp
        val toggle = Toggle(a, ready && isOn())
        val state = a.text(a.getString(if (ready && isOn()) R.string.on else R.string.off), 22f, ink, medium = true)
        return LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3 / 2, pad, pad)
            background =
                glass?.let { a.glassPane(it, radius, it.tint(false)) } ?: a.rounded(a.m3.surfaceContainer, radius)
            setOnClickListener { if (shown < 1f) settle(true) }
            addView(a.text(a.getString(R.string.news_title), 32f, ink, medium = true))
            addView(
                a.text(a.getString(if (ready) R.string.news_card_info else R.string.now_content_info), 20f, quiet)
                    .apply { setPadding(0, pad / 2, 0, pad) },
            )
            if (ready)
                addView(
                    LinearLayout(a).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(pad, pad * 2 / 3, pad, pad * 2 / 3)
                        background = a.pressable(a.rounded(ink and 0xFFFFFF or 0x1F000000, radius), radius, ink)
                        addView(state, LinearLayout.LayoutParams(0, -2, 1f))
                        addView(toggle)
                        setOnClickListener {
                            if (shown < 1f) return@setOnClickListener settle(true)
                            val on = !toggle.checked
                            toggle.checked = on
                            state.setText(if (on) R.string.on else R.string.off)
                            turn(on)
                        }
                    },
                    LinearLayout.LayoutParams(-1, -2),
                )
            addView(View(a), LinearLayout.LayoutParams(-1, 0, 1f))
            addView(
                a.text(a.getString(R.string.settings), 22f, ink, medium = true).apply {
                    gravity = Gravity.CENTER
                    background = a.pressable(a.rounded(ink and 0xFFFFFF or 0x1F000000, radius), radius, ink)
                    setOnClickListener {
                        if (shown < 1f) return@setOnClickListener settle(true)
                        a.homeMenus.closeMenu()
                        a.showSettings(NOW)
                    }
                },
                LinearLayout.LayoutParams(-1, (64 * a.dp).toInt()),
            )
        }
    }
}
