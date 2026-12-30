package dev.vulcanlauncher.home

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.model.Motion
import dev.vulcanlauncher.model.isDock
import dev.vulcanlauncher.model.placed
import dev.vulcanlauncher.ui.onColor
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Keeps a resize handle circle of [radius] fully inside a [width] × [height] view when a widget sits at the edge. */
fun clampResizeHandle(x: Float, y: Float, radius: Float, width: Float, height: Float): Pair<Float, Float> {
    val cx = if (width >= 2f * radius) x.coerceIn(radius, width - radius) else width / 2f
    val cy = if (height >= 2f * radius) y.coerceIn(radius, height - radius) else height / 2f
    return cx to cy
}

/** Which of [handles] (by edge) is nearest to ([x], [y]), of those within [reach]: on a small widget several are. */
fun nearestHandle(handles: List<Pair<Int, Pair<Float, Float>>>, x: Float, y: Float, reach: Float): Int? =
    handles
        .map { (e, p) -> e to hypot(x - p.first, y - p.second) }
        .filter { it.second < reach }
        .minByOrNull { it.second }
        ?.first

/**
 * Insets a resize frame rectangle only where an edge lies within [pad] of the view's boundary so strokes don't clip.
 */
fun insetResizeEdges(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    pad: Float,
    width: Float,
    height: Float,
): FloatArray {
    val l = if (width > 2f * pad) left.coerceAtLeast(pad) else left
    val t = if (height > 2f * pad) top.coerceAtLeast(pad) else top
    val r = if (width > 2f * pad) right.coerceAtMost(width - pad) else right
    val b = if (height > 2f * pad) bottom.coerceAtMost(height - pad) else bottom
    return floatArrayOf(l, t, maxOf(l, r), maxOf(t, b))
}

/**
 * Where a dragged edge stops: at [at], or on the nearest of [lines] within [pull], but never past [others]. [forward]:
 * the edge moves the widget's far side (right or bottom), [from] is where it was, and only [others] ahead of it count.
 */
fun edgeStop(at: Float, from: Float, forward: Boolean, others: List<Float>, lines: List<Float>, pull: Float): Float {
    val on = lines.minByOrNull { abs(it - at) }?.takeIf { abs(it - at) <= pull } ?: at
    return if (forward) minOf(on, others.filter { it >= from - 1f }.minOrNull() ?: on)
    else maxOf(on, others.filter { it <= from + 1f }.maxOrNull() ?: on)
}

/**
 * Drag handles on a widget's edges: the widget follows them, and tapping outside keeps the new size. Home stays as it
 * is behind (#121).
 */
fun MainActivity.showResize(cell: CellLayout, item: Item, v: View, minW: Int, minH: Int) {
    val frame = ResizeFrame(this, cell, item, v, minW, minH)
    showOverlay(
        Overlay(
            OverlayKind.RESIZE,
            frame,
            refresh = {
                val live = views[item]
                if (live == null) false
                else {
                    frame.rebind(live)
                    true
                }
            },
        ) {
            val n = frame.result()
            if (n == item) frame.restore()
            else {
                val before = pageLayout
                var saved = false
                editItems { list ->
                    val i = list.indexOf(item)
                    if (i >= 0) {
                        list[i] = n
                        saved = true
                    }
                }
                if (saved) showChangeUndo(R.string.widget_resized, before)
                else frame.restore() // the live preview, undone
            }
        },
    )
}

@SuppressLint("ViewConstructor")
class ResizeFrame(
    private val a: MainActivity,
    private val cell: CellLayout,
    private val item: Item,
    private var widget: View,
    private val minW: Int,
    private val minH: Int,
) : View(a) {
    /** Whether (x, y), in this view, is on a resize handle. */
    fun onHandle(x: Float, y: Float): Boolean {
        val r = 10.5f * a.dp
        return nearestHandle(places(r), x, y, 32 * a.dp) != null
    }

    /** The handles as drawn, by edge. */
    private fun places(r: Float) =
        handles(rect()).map { (e, p) ->
            e to clampResizeHandle(p.first, p.second, r, width.toFloat(), height.toFloat())
        }

    fun rebind(v: View) {
        if (v !== widget) settleWidget()
        widget = v
        widget.layoutParams = params(now)
    }

    fun restore() {
        settleWidget()
        widget.layoutParams = params(item)
    }

    private fun params(i: Item) = CellLayout.CellParams(i.x, i.y, i.w, i.h, i.free)

    /** The widget as resized so far. */
    private var now = item
    /** [now] when the finger came down: what a gesture the system takes away goes back to. */
    private var start = item
    /** On home a widget takes the very size of the frame; in the dock, whole columns. */
    private val loose = !isDock(item.page)
    private var edge = -1
    private var moved = false
    /** The frame as drawn while it follows the finger or settles; null: it sits on the widget. */
    private var free: RectF? = null
    /** From the finger to the edge it took hold of, so the edge doesn't jump to the finger. */
    private var grab = 0f
    private var settling: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3 * a.dp }
    private val origin = IntArray(2)

    fun result() = now

    /** The grid's top-left corner in this view. */
    private fun cellOrigin(): Pair<Float, Float> {
        val c = IntArray(2).also { cell.getLocationInWindow(it) }
        getLocationInWindow(origin)
        return (c[0] - origin[0]).toFloat() to (c[1] - origin[1]).toFloat()
    }

    private fun rect(): RectF = free?.let(::RectF) ?: gridRect()

    private fun gridRect(): RectF {
        val (ox, oy) = cellOrigin()
        return cell.drawn(params(now)).apply { offset(ox, oy) }
    }

    /**
     * Edges 0 and 2 start and end the grid's x span, 1 and 3 its y span; the landscape dock is drawn on its side, x top
     * to bottom. In a 1-row dock, only the x handles apply (#146).
     */
    private fun handles(rc: RectF): List<Pair<Int, Pair<Float, Float>>> {
        val side = cell.transposed
        val all =
            listOf(
                0 to if (side) rc.centerX() to rc.top else rc.left to rc.centerY(),
                1 to if (side) rc.left to rc.centerY() else rc.centerX() to rc.top,
                2 to if (side) rc.centerX() to rc.bottom else rc.right to rc.centerY(),
                3 to if (side) rc.right to rc.centerY() else rc.centerX() to rc.bottom,
            )
        return if (cell.rows <= 1) all.filter { it.first % 2 == 0 } else all
    }

    override fun onDraw(canvas: Canvas) {
        val rc = rect()
        val halo = onColor(a.accent) and 0xFFFFFF or 0xD9000000.toInt()
        val strokePad = 3f * a.dp
        val e = insetResizeEdges(rc.left, rc.top, rc.right, rc.bottom, strokePad, width.toFloat(), height.toFloat())
        val drawRc = RectF(e[0], e[1], e[2], e[3])
        // Contrasting outer halo behind the accent frame and handles so both read clearly on dark and light wallpapers.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5.5f * a.dp
        paint.color = halo
        canvas.drawRoundRect(drawRc, 8 * a.dp, 8 * a.dp, paint)
        paint.strokeWidth = 3 * a.dp
        paint.color = a.accent
        canvas.drawRoundRect(drawRc, 8 * a.dp, 8 * a.dp, paint)
        paint.style = Paint.Style.FILL
        val haloR = 10.5f * a.dp
        val fillR = 8.5f * a.dp
        val drawnHandles =
            handles(rc).map { (_, p) -> clampResizeHandle(p.first, p.second, haloR, width.toFloat(), height.toFloat()) }
        drawnHandles.forEach { (hx, hy) ->
            paint.color = halo
            canvas.drawCircle(hx, hy, haloR, paint)
            paint.color = a.accent
            canvas.drawCircle(hx, hy, fillR, paint)
        }
        // A handle by the screen's edge is the frame's, not the back gesture's (#127). Here, not onLayout: resizing
        // moves
        // the handles without a layout. Set only on change, so no work on most frames.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val reach = (32 * a.dp).toInt()
            val rects = drawnHandles.map { (x, y) ->
                android.graphics.Rect(
                    x.toInt() - reach,
                    y.toInt() - reach,
                    x.toInt() + reach,
                    y.toInt() + reach,
                )
            }
            if (rects != systemGestureExclusionRects) systemGestureExclusionRects = rects
        }
    }

    /** Which side of the drawn frame handle [e] is on. */
    private fun side(e: Int) =
        if (cell.transposed) intArrayOf(TOP, LEFT, BOTTOM, RIGHT)[e] else intArrayOf(LEFT, TOP, RIGHT, BOTTOM)[e]

    /** Moves [side] of the frame to [at], between the smallest size and the grid's edge. */
    private fun drag(side: Int, at: Float) {
        val (ox, oy) = cellOrigin()
        val grid = RectF(cell.cellRect(0, 0, cell.cols, cell.rows)).apply { offset(ox, oy) }
        if (loose) return dragLoose(side, at, grid, ox, oy)
        val minX = (if (cell.transposed) minH * cell.cellH else minW * cell.cellW).toFloat()
        val minY = (if (cell.transposed) minW * cell.cellW else minH * cell.cellH).toFloat()
        val rc = rect()
        when (side) {
            LEFT -> rc.left = at.coerceIn(grid.left, maxOf(grid.left, rc.right - minX))
            TOP -> rc.top = at.coerceIn(grid.top, maxOf(grid.top, rc.bottom - minY))
            RIGHT -> rc.right = at.coerceIn(minOf(grid.right, rc.left + minX), grid.right)
            else -> rc.bottom = at.coerceIn(minOf(grid.bottom, rc.top + minY), grid.bottom)
        }
        free = rc
        invalidate()
        // The grid span the dragged edge is now nearest.
        val (gx, gy) = cell.toGrid(rc.centerX().let { if (side == LEFT) rc.left else if (side == RIGHT) rc.right else it } - ox,
            rc.centerY().let { if (side == TOP) rc.top else if (side == BOTTOM) rc.bottom else it } - oy)
        snap(gx.roundToInt(), gy.roundToInt())
    }

    /**
     * [drag] on home: the widget is as large as the frame, whatever the cells. An edge catches lightly on the
     * edge of the page and on other widgets' edges, so two are easily made even, and stops at what is in its way.
     */
    private fun dragLoose(side: Int, at: Float, grid: RectF, ox: Float, oy: Float) {
        val rc = rect()
        val across = side == LEFT || side == RIGHT
        val least = MIN_DP * a.dp
        val (minX, minY) =
            if (item.isClock) minW * cell.cellW.toFloat() to minH * cell.cellH.toFloat()
            else minOf(least, cell.cellW.toFloat()) to minOf(least, cell.cellH.toFloat())
        val rects = cell.obstacles(ignore = widget).onEach { it.offset(ox, oy) }
        val blocking =
            if (a.looks.on("widgetOverlap")) emptyList()
            else
                rects.filter {
                    if (across) it.top < rc.bottom - 1f && it.bottom > rc.top + 1f
                    else it.left < rc.right - 1f && it.right > rc.left + 1f
                }
        val page = if (across) listOf(grid.left, grid.right) else listOf(grid.top, grid.bottom)
        val edges = rects.flatMap { if (across) listOf(it.left, it.right) else listOf(it.top, it.bottom) }
        fun stop(from: Float, forward: Boolean) =
            edgeStop(
                at,
                from,
                forward,
                blocking.map {
                    when (side) {
                        LEFT -> it.right
                        TOP -> it.bottom
                        RIGHT -> it.left
                        else -> it.top
                    }
                },
                page + edges,
                PULL_DP * a.dp,
            )
        when (side) {
            LEFT -> rc.left = stop(rc.left, false).coerceIn(grid.left, maxOf(grid.left, rc.right - minX))
            TOP -> rc.top = stop(rc.top, false).coerceIn(grid.top, maxOf(grid.top, rc.bottom - minY))
            RIGHT -> rc.right = stop(rc.right, true).coerceIn(minOf(grid.right, rc.left + minX), grid.right)
            else -> rc.bottom = stop(rc.bottom, true).coerceIn(minOf(grid.bottom, rc.top + minY), grid.bottom)
        }
        free = rc
        invalidate()
        val next = item.placed(cell.toFine(RectF(rc).apply { offset(-ox, -oy) }), cell.cols, cell.rows)
        if (next == now) return
        now = next
        // Free resizing has no intermediate scale animation; request the final layout for this frame directly.
        widget.layoutParams = params(now)
    }

    private fun snap(cx: Int, cy: Int) {
        val l = now.x
        val t = now.y
        val r = now.x + now.w
        val b = now.y + now.h
        var nl = l
        var nt = t
        var nr = r
        var nb = b
        // Right to left, the handle drawn on the left moves the grid's end column, the right one its start.
        when (if (cell.mirrored && edge % 2 == 0) 2 - edge else edge) {
            0 -> nl = cx.coerceIn(0, r - minW)
            1 -> nt = cy.coerceIn(0, b - minH)
            2 -> nr = cx.coerceIn(l + minW, cell.cols)
            3 -> nb = cy.coerceIn(t + minH, cell.rows)
        }
        val moved = nl != l || nt != t || nr != r || nb != b
        if (!moved || !(cell.isFree(nl, nt, nr - nl, nb - nt, widget) || a.looks.on("widgetOverlap"))) return
        now = now.copy(x = nl, y = nt, w = nr - nl, h = nb - nt)
        glide()
    }

    /** Lays the widget out at its new span and lets it grow into it from where it was, instead of jumping. */
    private fun glide() {
        val w = widget
        val fromX = w.left + w.translationX
        val fromY = w.top + w.translationY
        val fromW = w.width * w.scaleX
        val fromH = w.height * w.scaleY
        w.animate().cancel()
        // The content rearranges for the new size at once: the old one fades out over it.
        val old = snapshot(w)
        // Laid out at each new size, the widget tells its app, which redraws it for that size (#121).
        w.layoutParams = params(now)
        w.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    w.viewTreeObserver.removeOnPreDrawListener(this)
                    if (w.width == 0 || w.height == 0) return true
                    old?.let { crossfadeFrom(w, it) }
                    w.pivotX = 0f
                    w.pivotY = 0f
                    w.scaleX = fromW / w.width
                    w.scaleY = fromH / w.height
                    w.translationX = fromX - w.left
                    w.translationY = fromY - w.top
                    w.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationX(0f)
                        .translationY(0f)
                        .setInterpolator(DecelerateInterpolator())
                        .setDuration(Motion.ms(180))
                        .start()
                    return true
                }
            },
        )
    }

    private fun settleWidget() {
        widget.animate().cancel()
        widget.scaleX = 1f
        widget.scaleY = 1f
        widget.translationX = 0f
        widget.translationY = 0f
    }

    /** The finger left: the frame eases onto the widget. */
    private fun release() {
        val from = free ?: return
        val to = gridRect()
        settling =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = Motion.ms(160)
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    val f = it.animatedValue as Float
                    fun mix(x: Float, y: Float) = x + (y - x) * f
                    free =
                        if (f >= 1f) null
                        else
                            RectF(
                                mix(from.left, to.left),
                                mix(from.top, to.top),
                                mix(from.right, to.right),
                                mix(from.bottom, to.bottom),
                            )
                    invalidate()
                }
                start()
            }
    }

    override fun onDetachedFromWindow() {
        settling?.cancel()
        settleWidget()
        super.onDetachedFromWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val rc = rect()
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                settling?.cancel()
                start = now
                moved = false
                edge = nearestHandle(places(10.5f * a.dp), ev.x, ev.y, 32 * a.dp) ?: -1
                if (edge >= 0)
                    grab =
                        when (side(edge)) {
                            LEFT -> rc.left - ev.x
                            TOP -> rc.top - ev.y
                            RIGHT -> rc.right - ev.x
                            else -> rc.bottom - ev.y
                        }
                if (edge < 0 && !rc.contains(ev.x, ev.y)) a.closeOverlay()
            }
            MotionEvent.ACTION_MOVE ->
                if (edge >= 0 && cell.cellW > 0 && cell.cellH > 0) {
                    moved = true
                    val side = side(edge)
                    drag(side, (if (side == LEFT || side == RIGHT) ev.x else ev.y) + grab)
                }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                // UP may carry the last few pixels after the last MOVE.
                if (ev.actionMasked == MotionEvent.ACTION_UP && moved && edge >= 0 && cell.cellW > 0 && cell.cellH > 0) {
                    val side = side(edge)
                    drag(side, (if (side == LEFT || side == RIGHT) ev.x else ev.y) + grab)
                }
                if (ev.actionMasked == MotionEvent.ACTION_CANCEL && now != start) {
                    now = start
                    settleWidget()
                    widget.layoutParams = params(now)
                }
                edge = -1
                moved = false
                release()
            }
        }
        return true
    }
}

/** The smallest widget, in dp, where a cell is larger. */
private const val MIN_DP = 40

/** How near an edge catches on a line, in dp. */
internal const val PULL_DP = 6

private const val LEFT = 0
private const val TOP = 1
private const val RIGHT = 2
private const val BOTTOM = 3
