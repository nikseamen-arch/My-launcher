package dev.vulcanlauncher.ui

import android.os.Build
import android.view.View
import android.view.WindowInsets

// The one owner of system-bar, keyboard and cutout insets. Every surface reads [systemInsets]; InsetsTest fails the
// build if a platform inset API is read anywhere else. Home, the drawer and the sheets once each read their own (three
// APIs, visible and stable mixed), so the drawer lost the navigation bar whenever home kept it.

/**
 * A window's insets as plain numbers, before any rule is applied: [readInsets] fills it from the platform, tests by
 * hand. From API 30 [left]…[bottom] are the system bars ignoring visibility and [ime] the keyboard; before, they are
 * the deprecated system-window insets (visible bars, the keyboard included), with the stable bottom of this view
 * ([stableBottom]) and of the window ([windowStableBottom], null when unknown) alongside.
 */
data class RawInsets(
    val sdk: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val cutoutLeft: Int = 0,
    val cutoutTop: Int = 0,
    val cutoutRight: Int = 0,
    val cutoutBottom: Int = 0,
    val ime: Int = 0,
    val stableBottom: Int = 0,
    val windowStableBottom: Int? = null,
    val multiWindow: Boolean = false,
    val gestureLeft: Int = 0,
    val gestureTop: Int = 0,
    val gestureRight: Int = 0,
    val gestureBottom: Int = 0,
)

/**
 * Where content may draw. [left], [top] and [right] clear the bars and the cutout; [bars] is the navigation bar's
 * height whether or not it shows right now; [keyboard] is how much of the bottom the keyboard takes beyond it, and
 * [bottom] the two together. The gesture fields are the strips where the system's gestures always win (API 30+).
 */
data class SystemInsets(
    val left: Int,
    val top: Int,
    val right: Int,
    val bars: Int,
    val keyboard: Int,
    val gestureLeft: Int = 0,
    val gestureTop: Int = 0,
    val gestureRight: Int = 0,
    val gestureBottom: Int = 0,
) {
    val bottom
        get() = bars + keyboard
}

/**
 * The rules, in one place. [statusHidden]: the status bar is hidden, and only a notch keeps content down (the stable
 * insets go on reporting the bar). The bars are taken ignoring visibility, so another app's popup that hides them
 * doesn't drop the dock (#124); before Android 11 the insets reaching a view have lost their stable part (0 on Android
 * 10, #142) and the window's own still have it, except in split screen, where the window already stops above the bar.
 */
fun resolveInsets(raw: RawInsets, statusHidden: Boolean = false): SystemInsets {
    val bars =
        maxOf(
            raw.cutoutBottom,
            when {
                raw.sdk >= 30 -> raw.bottom
                raw.multiWindow -> raw.stableBottom
                else -> raw.windowStableBottom ?: raw.stableBottom
            },
        )
    val keyboard = maxOf(0, (if (raw.sdk >= 30) raw.ime else raw.bottom) - bars)
    return SystemInsets(
        left = maxOf(raw.left, raw.cutoutLeft),
        top = if (statusHidden) raw.cutoutTop else maxOf(raw.top, raw.cutoutTop),
        right = maxOf(raw.right, raw.cutoutRight),
        bars = bars,
        keyboard = keyboard,
        gestureLeft = raw.gestureLeft,
        gestureTop = raw.gestureTop,
        gestureRight = raw.gestureRight,
        gestureBottom = raw.gestureBottom,
    )
}

/** [ins] (a listener's, or this view's window's) as [RawInsets]: the only place that reads the platform's. */
@Suppress("DEPRECATION")
fun View.readInsets(ins: WindowInsets): RawInsets {
    var cutoutLeft = 0
    var cutoutTop = 0
    var cutoutRight = 0
    var cutoutBottom = 0
    if (Build.VERSION.SDK_INT >= 28) {
        ins.displayCutout?.let { c ->
            cutoutLeft = c.safeInsetLeft
            cutoutTop = c.safeInsetTop
            cutoutRight = c.safeInsetRight
            cutoutBottom = c.safeInsetBottom
        }
    }
    val multiWindow = (context as? android.app.Activity)?.isInMultiWindowMode == true
    if (Build.VERSION.SDK_INT >= 30) {
        val bars = ins.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
        val gestures = ins.getInsets(WindowInsets.Type.mandatorySystemGestures())
        return RawInsets(
            sdk = Build.VERSION.SDK_INT,
            left = bars.left,
            top = bars.top,
            right = bars.right,
            bottom = bars.bottom,
            cutoutLeft = cutoutLeft,
            cutoutTop = cutoutTop,
            cutoutRight = cutoutRight,
            cutoutBottom = cutoutBottom,
            ime = ins.getInsets(WindowInsets.Type.ime()).bottom,
            multiWindow = multiWindow,
            gestureLeft = gestures.left,
            gestureTop = gestures.top,
            gestureRight = gestures.right,
            gestureBottom = gestures.bottom,
        )
    }
    return RawInsets(
        sdk = Build.VERSION.SDK_INT,
        left = ins.systemWindowInsetLeft,
        top = ins.systemWindowInsetTop,
        right = ins.systemWindowInsetRight,
        bottom = ins.systemWindowInsetBottom,
        cutoutLeft = cutoutLeft,
        cutoutTop = cutoutTop,
        cutoutRight = cutoutRight,
        cutoutBottom = cutoutBottom,
        stableBottom = ins.stableInsetBottom,
        windowStableBottom = rootWindowInsets?.stableInsetBottom,
        multiWindow = multiWindow,
    )
}

/** This view's insets by the rules above: from [ins] when a listener has them, else from its window (zero if none). */
fun View.systemInsets(ins: WindowInsets? = rootWindowInsets, statusHidden: Boolean = false): SystemInsets =
    ins?.let { resolveInsets(readInsets(it), statusHidden) } ?: SystemInsets(0, 0, 0, 0, 0)

/** Pads this view by its insets as they arrive (bottom: bars plus keyboard), [extraBottom] more below. */
fun View.padForInsets(extraBottom: Int = 0) = setOnApplyWindowInsetsListener { v, ins ->
    val s = v.systemInsets(ins)
    v.setPadding(s.left, s.top, s.right, s.bottom + extraBottom)
    ins
}

/**
 * The bottom padding of a view that rides with the keyboard. The insets give where it ends before it has moved: taken at
 * once, that showed the search bar at the top of its way for one frame, and then at the bottom again. So while the
 * keyboard glides ([prepare] to [end]) only its [progress] moves the padding.
 */
class BottomGlide {
    /** The padding now. */
    var bottom = 0
        private set

    /** Changes with every call, to tell a glide that never came. */
    var moves = 0
        private set

    private var target = 0
    private var running = 0
    /** A keyboard that starts its way anew (Samsung's does) meets the bar where it already is. */
    private var hold = 0

    val gliding
        get() = running > 0

    /** The insets say [end]. */
    fun insets(end: Int) {
        target = end
        if (!gliding) bottom = end
    }

    fun prepare() {
        moves++
        running++
        hold = bottom
    }

    fun progress(now: Int) {
        moves++
        if (now < hold && target > hold) bottom = hold
        else {
            hold = 0
            bottom = now
        }
    }

    fun end() {
        moves++
        running = maxOf(0, running - 1)
        if (!gliding) bottom = target
    }

    /** No glide after all: the padding is what the insets say. */
    fun stop() {
        running = 0
        bottom = target
    }
}

/**
 * Tells [glide] of the keyboard's animations on API 30+, keeping at least [restBottom] (the navigation bar inset), and
 * calls [moved] after each step, [prepared] before the first. Centralized here so Insets.kt stays the sole reader of
 * platform WindowInsets APIs.
 */
fun View.attachImeBottomAnimation(glide: BottomGlide, restBottom: () -> Int, prepared: () -> Unit, moved: () -> Unit) {
    if (Build.VERSION.SDK_INT < 30) return
    setWindowInsetsAnimationCallback(
        object : android.view.WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            private fun ofKeyboard(a: android.view.WindowInsetsAnimation) =
                a.typeMask and WindowInsets.Type.ime() != 0

            override fun onPrepare(animation: android.view.WindowInsetsAnimation) {
                if (!ofKeyboard(animation)) return
                glide.prepare()
                prepared()
            }

            override fun onProgress(
                insets: WindowInsets,
                running: MutableList<android.view.WindowInsetsAnimation>,
            ): WindowInsets {
                if (running.none(::ofKeyboard)) return insets
                val ime = insets.getInsets(WindowInsets.Type.ime()).bottom
                val nav = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                glide.progress(maxOf(restBottom(), nav, ime))
                moved()
                return insets
            }

            override fun onEnd(animation: android.view.WindowInsetsAnimation) {
                if (!ofKeyboard(animation)) return
                glide.end()
                moved()
            }
        },
    )
}

/** Hardware display top rounded-corner radius in px on API 31+, or null when unavailable. */
fun View.topCornerRadiusPx(): Int? {
    if (Build.VERSION.SDK_INT < 31) return null
    val ins = rootWindowInsets ?: return null
    return ins.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT)?.radius
        ?: ins.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_RIGHT)?.radius
}
