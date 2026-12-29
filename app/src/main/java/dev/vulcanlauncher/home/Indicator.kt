package dev.vulcanlauncher.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.ui.blend

internal data class IndicatorSpacing(val lineSeg: Float, val dotStep: Float, val pillGap: Float)

/** Clamps indicator geometry to [width] (with 16 dp side inset) so many-page drawers never clip or jump. */
internal fun indicatorSpacing(width: Float, count: Int, d: Float): IndicatorSpacing {
    val avail = (width - 32 * d).coerceAtLeast(0f)
    val n = maxOf(2, count)
    val lineSeg = minOf(24 * d, if (avail > 0f) avail / n else 24 * d)
    val dotStep = minOf(14 * d, if (avail > 0f) avail / (n - 1) else 14 * d)
    val baseTotal = 6 * d * n + 12 * d
    val pillGap = if (avail > 0f) ((avail - baseTotal) / (n - 1)).coerceIn(0f, 6 * d) else 6 * d
    return IndicatorSpacing(lineSeg, dotStep, pillGap)
}

/**
 * How far the row of marks, [span] px wide and drawn in the middle of [width], moves to stand at its [align]: "left",
 * "right" or anything else for the middle. 16 dp stay free at the edge.
 */
internal fun indicatorShift(width: Float, span: Float, align: String, d: Float): Float {
    val room = ((width - span) / 2f - 16 * d).coerceAtLeast(0f)
    return when (align) {
        "left" -> -room
        "right" -> room
        else -> 0f
    }
}

/** How far from a page's mark a tap still counts, in dp: half of a 44 dp touch target. */
internal const val MARK_REACH_DP = 22

/** The index of the centre nearest to [x], or -1 when [x] is more than [reach] past either end of the row. */
internal fun nearestMark(x: Float, centers: FloatArray, reach: Float): Int {
    if (centers.isEmpty() || x < centers.first() - reach || x > centers.last() + reach) return -1
    return centers.indices.minByOrNull { kotlin.math.abs(x - centers[it]) } ?: -1
}

/** Page indicator under the home pages or horizontal drawer pages: signal dots, dots or a sliding line. */
class Indicator(
    context: Context,
    count: Int,
    private val style: String,
    private val color: Int,
    private val signal: Int = color,
    private val shadow: Boolean = true,
    private val collapseWhenSingle: Boolean = true,
    private val align: String = "center",
) : View(context) {
    /** Temporarily hides and collapses the indicator (e.g. while drawer search replaces the pager). */
    var suppressed = false
        set(v) {
            if (field != v) {
                field = v
                updateVisibility()
            }
        }

    /** Pages shown; with one there's nothing to show, collapsing when [collapseWhenSingle] else keeping its slot. */
    var count = count
        set(v) {
            field = v
            updateVisibility()
            invalidate()
        }

    private fun updateVisibility() {
        visibility =
            when {
                suppressed -> GONE
                count > 1 -> VISIBLE
                collapseWhenSingle -> GONE
                else -> INVISIBLE
            }
    }

    init {
        updateVisibility()
    }

    var position = 0f
        set(v) {
            field = v
            invalidate()
        }

    /** How much of it shows, 0 to 1 ([IndicatorHide]); the strip keeps its place and its taps. */
    var shown = 1f
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    /** How far the marks stand from the middle ([align]). */
    private fun shift(spacing: IndicatorSpacing): Float {
        if (align == "center") return 0f
        val span =
            when (style) {
                "line" -> spacing.lineSeg * count
                "plain",
                "signal" -> spacing.dotStep * (count - 1) + 6 * d
                else -> 6 * d * count + 12 * d + spacing.pillGap * (count - 1)
            }
        return indicatorShift(width.toFloat(), span, align, d)
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = context.resources.displayMetrics.density
    private val rect = RectF()

    /** Where each page's mark is centred, as [onDraw] lays them out. */
    private fun centers(): FloatArray {
        val spacing = indicatorSpacing(width.toFloat(), count, d)
        val shift = shift(spacing)
        return middleCenters(spacing).also { for (i in it.indices) it[i] += shift }
    }

    private fun middleCenters(spacing: IndicatorSpacing): FloatArray =
        when (style) {
            "line" -> {
                val left = (width - spacing.lineSeg * count) / 2f
                FloatArray(count) { left + spacing.lineSeg * (it + 0.5f) }
            }
            "plain",
            "signal" -> {
                val left = width / 2f - spacing.dotStep * (count - 1) / 2f
                FloatArray(count) { left + spacing.dotStep * it }
            }
            else -> {
                val dot = 6 * d
                val widths =
                    FloatArray(count) { dot + 12 * d * (1 - kotlin.math.abs(position - it)).coerceIn(0f, 1f) }
                var x = (width - widths.sum() - spacing.pillGap * (count - 1)) / 2f
                FloatArray(count) {
                    val center = x + widths[it] / 2f
                    x += widths[it] + spacing.pillGap
                    center
                }
            }
        }

    /** The page whose mark is nearest to [x] in this view, or -1 off the row of marks or with fewer than 2 pages. */
    fun pageAt(x: Float): Int = if (count < 2 || width <= 0) -1 else nearestMark(x, centers(), MARK_REACH_DP * d)

    override fun onDraw(canvas: Canvas) {
        if (count < 2 || shown <= 0f) return
        val spacing = indicatorSpacing(width.toFloat(), count, d)
        val save =
            if (shown >= 1f) canvas.save()
            else canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (shown * 255).toInt())
        canvas.translate(shift(spacing), 0f)
        drawMarks(canvas, spacing)
        canvas.restoreToCount(save)
    }

    private fun drawMarks(canvas: Canvas, spacing: IndicatorSpacing) {
        val cy = height / 2f
        if (style == "line") {
            val seg = spacing.lineSeg
            val left = (width - seg * count) / 2
            paint.color = color and 0x55FFFFFF
            canvas.drawRoundRect(rect.apply { set(left, cy - d, left + seg * count, cy + d) }, d, d, paint)
            paint.color = color
            canvas.drawRoundRect(
                rect.apply { set(left + seg * position, cy - 1.5f * d, left + seg * (position + 1), cy + 1.5f * d) },
                d,
                d,
                paint,
            )
            return
        }
        if (style == "plain" || style == "signal") {
            // A row of equal dots like a speaker grille; the current page's dot lights up: in full label colour, or in
            // the signal colour. A soft shadow under each keeps them crisp on any wallpaper, as it does for the labels.
            val r = 3 * d
            val step = spacing.dotStep
            val left = width / 2f - step * (count - 1) / 2
            if (shadow) paint.setShadowLayer(2 * d, 0f, 0.75f * d, 0x4D000000)
            for (i in 0 until count) {
                val near = (1 - kotlin.math.abs(position - i)).coerceIn(0f, 1f)
                paint.color =
                    blend(color and 0xFFFFFF or 0x80000000.toInt(), if (style == "plain") color else signal, near)
                canvas.drawCircle(left + step * i, cy, r, paint)
            }
            if (shadow) paint.clearShadowLayer()
            return
        }
        // M3-style dots: the current page stretches into a pill.
        val dot = 6 * d
        val activeExtra = 12 * d
        val gap = spacing.pillGap
        val widths = List(count) { i -> dot + activeExtra * (1 - kotlin.math.abs(position - i)).coerceIn(0f, 1f) }
        var x = (width - widths.sum() - gap * (count - 1)) / 2
        for (i in 0 until count) {
            val near = (widths[i] - dot) / activeExtra
            paint.color = color
            paint.alpha = (110 + 145 * near).toInt()
            canvas.drawRoundRect(
                rect.apply { set(x, cy - dot / 2, x + widths[i], cy + dot / 2) },
                dot / 2,
                dot / 2,
                paint,
            )
            x += widths[i] + gap
        }
    }
}

/** How long (ms) the page dots stay once the pages stand still. */
private const val MARKS_STAY = 900L

/** "Hide after swiping": home's page dots show while the pages move and fade away soon after. */
internal class IndicatorHide(private val a: MainActivity, private val marks: Indicator) {
    private var at = Float.NaN
    private var timer: Runnable? = null
    private var anim: ValueAnimator? = null

    init {
        marks.shown = 0f
    }

    /** The pages are at [position]. */
    fun moved(position: Float) {
        // Home's first layout only puts them there.
        val first = at.isNaN()
        if (at == position) return
        at = position
        if (first) return
        fade(1f, 120)
        linger()
    }

    private fun linger() {
        a.cancelLater(timer)
        // Held between two pages by a finger: they stay.
        timer = a.later(MARKS_STAY) { if (at % 1f == 0f) fade(0f, 300) else linger() }
    }

    private var target = 0f

    private fun fade(to: Float, millis: Long) {
        if (target == to) return
        target = to
        anim?.cancel()
        anim =
            ValueAnimator.ofFloat(marks.shown, to).apply {
                duration = millis
                addUpdateListener { marks.shown = it.animatedValue as Float }
                start()
            }
    }
}

/**
 * Touches on this indicator go on to [pager], so a swipe can start there, and a tap on a page's mark opens that page.
 */
internal fun Indicator.leads(pager: Workspace) {
    val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    var downX = 0f
    var downY = 0f
    var moved = false
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                moved = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> moved = true
            MotionEvent.ACTION_MOVE -> if (kotlin.math.hypot(e.x - downX, e.y - downY) > slop) moved = true
        }
        val at = IntArray(2).also(v::getLocationInWindow)
        val pages = IntArray(2).also(pager::getLocationInWindow)
        val ev =
            MotionEvent.obtain(e).apply {
                offsetLocation((at[0] - pages[0]).toFloat(), (at[1] - pages[1]).toFloat())
            }
        // The pager first: at an UP it settles where it was, and the tap then sends it on.
        val taken = pager.dispatchTouchEvent(ev).also { ev.recycle() }
        if (e.actionMasked == MotionEvent.ACTION_UP && !moved) {
            val page = pageAt(downX)
            if (page in 0 until pager.childCount && page != pager.current) pager.snapTo(page)
        }
        taken
    }
}
