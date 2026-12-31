package dev.vulcanlauncher.home

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.os.Build
import android.os.PowerManager
import android.view.View
import android.widget.FrameLayout
import dev.vulcanlauncher.HomeState
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.drawer.EASE
import dev.vulcanlauncher.ui.syncSemBlurAlpha

/** Inputs that decide the visibility, alpha and transforms of home's chrome and surfaces. */
data class HomeChromeInput(
    val dockEnabled: Boolean,
    val dockToggled: Boolean,
    val homeState: HomeState,
    val overlayKind: OverlayKind?,
    val nowProgress: Float,
    val drawerVisible: Boolean,
    val drawerProgress: Float,
    val drawerHandover: Boolean,
    val dragActive: Boolean,
    val menuOpen: Boolean,
    val lockChromeHidden: Boolean = false,
)

/** Reconciled visual state for home's surfaces, derived purely from [HomeChromeInput]. */
data class HomeChromeState(
    val reconciledHomeState: HomeState,
    val dockVisible: Boolean,
    val dockKeepSpace: Boolean,
    val dockAndIndicatorAlpha: Float,
    val contentAlpha: Float,
    val contentTranslationXRatio: Float,
    val contentTranslationYDp: Float,
    val depth: Float,
    val depthBlur: Boolean,
)

/**
 * Whether the dock is showing now: the Dock setting, flipped by the Toggle dock gesture. The one rule for it: code that
 * means "showing now" reads [HomeChrome.dockShown], and raw `looks.dockOn` means the setting (DockShownTest).
 */
fun dockShown(enabled: Boolean, toggled: Boolean) = enabled != toggled

/** Fraction of home's recede/fade reached at drawer [progress] (finishes by 30%, as in Launcher3). */
fun drawerHomeProgress(progress: Float): Float = (progress.coerceIn(0f, 1f) / 0.3f).coerceIn(0f, 1f)

/**
 * Pure reconciliation of home's surface visibility and depth from live state. Ensures stranded drag/overview states
 * recover to [HomeState.NORMAL] and keeps overlapping surfaces (Overview, Now page, Drawer) from clobbering each other.
 */
fun reconcileHomeChrome(input: HomeChromeInput): HomeChromeState {
    val reconciledState =
        when {
            input.homeState == HomeState.OVERVIEW && !input.menuOpen -> HomeState.NORMAL
            input.homeState == HomeState.DRAG && !input.dragActive -> HomeState.NORMAL
            else -> input.homeState
        }
    val dockVisible = dockShown(input.dockEnabled, input.dockToggled)
    val dockAndIndicatorAlpha = if (input.lockChromeHidden || reconciledState == HomeState.OVERVIEW) 0f else 1f
    // Negative: the page comes from the right.
    val nowP = kotlin.math.abs(input.nowProgress).coerceAtMost(1f)
    val drawerHome = if (input.drawerVisible) drawerHomeProgress(input.drawerProgress) else 0f

    val contentAlpha: Float
    val txRatio: Float
    val tyDp: Float
    val depth: Float
    val depthBlur: Boolean
    when {
        input.overlayKind == OverlayKind.OVERVIEW -> {
            contentAlpha = 0f
            txRatio = 0f
            tyDp = 0f
            depth = 1f
            depthBlur = true
        }
        input.overlayKind == OverlayKind.NOW -> {
            contentAlpha = 1f - nowP
            txRatio = input.nowProgress.coerceIn(-1f, 1f) * 0.2f
            tyDp = 0f
            depth = nowP
            depthBlur = false
        }
        input.drawerVisible -> {
            contentAlpha = if (input.drawerHandover) 1f - drawerHome else 1f
            txRatio = 0f
            tyDp = if (input.drawerHandover) -drawerHome * 48f else 0f
            depth = drawerHome
            depthBlur = !input.drawerHandover
        }
        else -> {
            contentAlpha = 1f
            txRatio = 0f
            tyDp = 0f
            depth = 0f
            depthBlur = true
        }
    }

    return HomeChromeState(
        reconciledHomeState = reconciledState,
        dockVisible = dockVisible,
        dockKeepSpace = input.dockEnabled,
        dockAndIndicatorAlpha = dockAndIndicatorAlpha,
        contentAlpha = contentAlpha,
        contentTranslationXRatio = txRatio,
        contentTranslationYDp = tyDp,
        depth = depth,
        depthBlur = depthBlur,
    )
}

/**
 * Top Y coordinate (in pagesBox space) below which home icons hide under an overlay dock, [Int.MAX_VALUE] when no icons
 * should be covered, or null when the dock is visible in overlay mode but hasn't finished layout yet.
 */
fun dockCoverTop(
    dockOverlay: Boolean,
    landscape: Boolean,
    dockVisible: Boolean,
    laidOut: Boolean,
    dockBoxTop: Int,
    dockTopInBox: Int,
): Int? =
    when {
        !dockOverlay || landscape || !dockVisible -> Int.MAX_VALUE
        !laidOut -> null
        else -> dockBoxTop + dockTopInBox
    }

fun isIconCoveredByDock(iconCenterY: Int, dockTop: Int): Boolean = iconCenterY > dockTop

/**
 * Transient visual lock handoff, not a dock setting. A frame callback and its timeout may race; only the current
 * PREPARING request may send the system action. Keep the chrome hidden after leaving until home is unlocked again.
 */
internal class LockChromeTransition {
    private enum class Phase { IDLE, PREPARING, SENT, AWAY }

    private var phase = Phase.IDLE
    var request = 0
        private set
    val hidden get() = phase != Phase.IDLE
    val sentOrAway get() = phase == Phase.SENT || phase == Phase.AWAY

    fun begin(): Int? {
        if (hidden) return null
        phase = Phase.PREPARING
        return ++request
    }

    fun send(id: Int): Boolean {
        if (id != request || phase != Phase.PREPARING) return false
        phase = Phase.SENT
        return true
    }

    fun leftHome() {
        if (hidden) phase = Phase.AWAY
    }

    fun resetUnsent() {
        if (phase == Phase.PREPARING) phase = Phase.IDLE
    }

    fun failed(id: Int): Boolean {
        if (id != request || !hidden) return false
        phase = Phase.IDLE
        return true
    }

    fun restore(homeUnlocked: Boolean, timeout: Boolean = false): Boolean {
        if (!homeUnlocked || (phase != Phase.AWAY && !(timeout && phase == Phase.SENT))) return false
        phase = Phase.IDLE
        return true
    }
}

/**
 * Single owner of home chrome visibility and surface state (`dockBox`, `indicator`, `content`, `coverDock`,
 * `barHidden`) so transitions, toggles, overlays, drawer motion and activity lifecycle returns always reconcile to one
 * canonical visual state.
 */
class HomeChrome(private val a: MainActivity) {
    var dockToggled = false
        private set

    /** The dock is showing now (see [dockShown]), not just turned on. */
    val dockShown
        get() = dockShown(a.looks.dockOn, dockToggled)

    var barHidden = false
        private set

    private var slideNotice: SlideNotice? = null

    fun attachSlideNotice(root: FrameLayout) {
        slideNotice = if (a.looks.on("slidePanel") && a.looks.str("slideNotice") != "off")
            SlideNotice(a).also { root.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        else null
    }

    fun refreshSlideNotice(force: Boolean) {
        slideNotice?.refresh(force)
    }

    fun slideNoticeAt(root: HomeRoot, x: Float, y: Float) = slideNotice?.hits(root, x, y) == true

    private var nowProgress = 0f
    private var overviewChrome = 1f
    private var overviewChromeTarget = 1f
    private var overviewChromeAnim: ValueAnimator? = null

    private val lockChrome = LockChromeTransition()
    private var lockWatchGeneration = -1
    private var lockWatchRequest = -1

    /** Hide only the lock handoff chrome, then give the compositor a frame before asking Android to lock. */
    fun lockScreen(action: () -> Boolean) {
        if (lockChrome.hidden) return
        if (!a.viewsReady || !a.resumed || !a.hasWindowFocus()) {
            action()
            return
        }
        val id = lockChrome.begin() ?: return
        if (a.overlay?.kind == OverlayKind.SLIDE_PANEL) a.closeOverlay(animate = false)
        reconcile(snapAnimations = true)
        val alive = a.lifetime.token()
        val send = Runnable {
            if (!alive() || a.isDestroyed || !lockChrome.send(id)) return@Runnable
            val accepted = runCatching(action).getOrDefault(false)
            if (!accepted) {
                if (lockChrome.failed(id)) reconcile(snapAnimations = true)
            } else armLockWatch()
        }
        // API 29+ can confirm that a hidden frame was submitted. If rendering stops (or on API 28), the bounded
        // fallback still locks. Both paths use the same request ID and the old view's lifetime.
        val observer = a.root.viewTreeObserver
        if (Build.VERSION.SDK_INT >= 29 && a.root.isHardwareAccelerated && observer.isAlive) {
            observer.registerFrameCommitCallback { a.later { send.run() } }
        }
        a.root.invalidate()
        a.later(64) { send.run() }
    }

    fun lockLeftHome() = lockChrome.leftHome()

    fun restoreAfterLock(timeout: Boolean = false) {
        if (!lockChrome.sentOrAway || !a.viewsReady || !a.resumed || !a.hasWindowFocus()) return
        val interactive = a.getSystemService(PowerManager::class.java).isInteractive
        val locked = a.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (lockChrome.restore(interactive && !locked, timeout)) reconcile(snapAnimations = true)
    }

    // A service may report success without a visible lock on some devices. Recover on still-unlocked home rather
    // than strand its dock. Rearm only once if a Fold rebuild replaced the old lifetime while the lock was in flight.
    private fun armLockWatch() {
        if (!lockChrome.sentOrAway) return
        val id = lockChrome.request
        val generation = a.lifetime.generation
        if (lockWatchRequest == id && lockWatchGeneration == generation) return
        lockWatchRequest = id
        lockWatchGeneration = generation
        a.later(1000) {
            if (lockChrome.request == id) restoreAfterLock(timeout = true)
        }
    }

    fun initBar(hidden: Boolean) {
        barHidden = hidden
        a.applyBar()
    }

    fun toggleBar() {
        barHidden = !barHidden
        a.applyBar()
    }

    fun toggleDock() {
        dockToggled = !dockToggled
        if (!dockShown && a.overlay?.kind == OverlayKind.SLIDE_PANEL) a.closeOverlay(animate = false)
        reconcile()
    }

    /** An app opened from home: [leftHome] then applies dockAfterLaunch, once the dock no longer shows. */
    private var launched = false

    fun launched() {
        launched = true
    }

    /** Home is showing again: a launch that never took home away (split screen) is forgotten. */
    fun backHome() {
        launched = false
    }

    /**
     * Home was left after a launch: the dock goes back to its default page ("first"), or is closed until the Toggle
     * dock gesture shows it again ("close", Nova's Automatically close; skipped with no such gesture, or the dock would
     * be gone for good).
     */
    fun leftHome() {
        if (!launched || !a.viewsReady) return
        launched = false
        val shown = dockShown
        when (a.looks.str("dockAfterLaunch")) {
            "first" -> if (shown && a.looks.dockPages > 1) a.dock.snapTo(a.defaultDockPage(), animate = false)
            "close" ->
                if (shown && dev.vulcanlauncher.model.togglesDock { a.looks.str(it) }) {
                    dockToggled = a.looks.dockOn
                    if (a.looks.dockPages > 1) a.dock.snapTo(a.defaultDockPage(), animate = false)
                }
        }
    }

    fun setNowProgress(p: Float) {
        nowProgress = p.coerceIn(-1f, 1f)
        // The overlay host reconciles visibility at open/close. Between those boundaries only the transforms
        // change; don't scan dock coverage, recover drag state or resync warning windows on every frame.
        val magnitude = kotlin.math.abs(nowProgress)
        val moving = magnitude > 0f && magnitude < 1f
        if (moving && a.viewsReady && a.overlay?.kind == OverlayKind.NOW &&
            a.drag.homeState == HomeState.NORMAL && !a.drag.dragging &&
            a.drawerOrNull?.visible != true && a.overlays.menu == null
        ) {
            val depth = kotlin.math.abs(nowProgress)
            applyContent(1f - depth, nowProgress * 0.2f, 0f, depth, false)
        } else reconcile()
    }

    fun cancel() {
        overviewChromeAnim?.cancel()
        overviewChromeAnim = null
    }

    fun reset() {
        lockChrome.resetUnsent()
        slideNotice = null
        cancel()
        dockToggled = false
        nowProgress = 0f
        overviewChrome = 1f
        overviewChromeTarget = 1f
    }

    fun updateDockCover() {
        if (!a.viewsReady) return
        val laidOut = a.dockBox.isLaidOut && a.dock.isLaidOut && a.workspace.isLaidOut
        val dockTop =
            dockCoverTop(
                a.looks.on("dockOverlay"),
                a.landscape,
                a.dockBox.visibility == View.VISIBLE || (lockChrome.hidden && dockShown),
                laidOut,
                a.dockBox.top,
                a.dock.top,
            )
        slideNotice?.anchorChanged()
        val hideHomeIcons = a.slideHomeIconsHidden()
        for (cell in a.pages) for (i in 0 until cell.childCount) {
            val child = cell.getChildAt(i)
            val item = a.viewItems[child]
            if (child is WidgetFrame || item?.isWidget == true || item?.isWidgetSlot == true) continue
            if (item?.isClock == true && hideHomeIcons) {
                child.visibility = View.VISIBLE
                continue
            }
            if (hideHomeIcons) {
                child.visibility = View.INVISIBLE
                continue
            }
            if (dockTop == null) continue
            if (dockTop == Int.MAX_VALUE || (cell.isLaidOut && child.isLaidOut)) {
                child.visibility =
                    if (isIconCoveredByDock(a.workspace.top + cell.top + child.top + child.height / 2, dockTop))
                        View.INVISIBLE
                    else View.VISIBLE
            }
        }
    }

    /**
     * Reconciles all home surfaces to their canonical state. [animateOverviewChrome] animates `dockBox` / `indicator`
     * alpha between normal and hold-home overview; [snapAnimations] cancels any in-flight chrome fade and snaps.
     */
    fun reconcile(animateOverviewChrome: Boolean = false, snapAnimations: Boolean = false) {
        if (!a.viewsReady) return
        val state =
            reconcileHomeChrome(
                HomeChromeInput(
                    dockEnabled = a.looks.dockOn,
                    dockToggled = dockToggled,
                    homeState = a.drag.homeState,
                    overlayKind = a.overlay?.kind,
                    nowProgress = if (a.overlay?.kind == OverlayKind.NOW) nowProgress else 0f,
                    drawerVisible = a.drawerOrNull?.visible == true,
                    drawerProgress = a.drawerOrNull?.progress ?: 0f,
                    drawerHandover = a.drawerOrNull?.handover == true,
                    dragActive = a.drag.dragging,
                    menuOpen = a.overlays.menu != null,
                    lockChromeHidden = lockChrome.hidden,
                ),
            )

        a.wifiWarnings.homeChanged()
        if (state.reconciledHomeState != a.drag.homeState) a.drag.recoverToNormal()
        if (snapAnimations && state.reconciledHomeState == HomeState.NORMAL) a.drag.settleSpringIfNormal()

        val wantDockVisibility =
            when {
                state.dockVisible && !lockChrome.hidden -> View.VISIBLE
                state.dockVisible || state.dockKeepSpace -> View.INVISIBLE
                else -> View.GONE
            }
        val becameVisible = a.dockBox.visibility != View.VISIBLE && wantDockVisibility == View.VISIBLE
        if (a.dockBox.visibility != wantDockVisibility) a.dockBox.visibility = wantDockVisibility

        val wantAlpha = state.dockAndIndicatorAlpha
        if (snapAnimations || lockChrome.hidden) {
            cancel()
            overviewChrome = wantAlpha
            overviewChromeTarget = wantAlpha
            applyChromeAlpha(wantAlpha)
        } else if (wantAlpha != overviewChromeTarget) {
            cancel()
            overviewChromeTarget = wantAlpha
            if (animateOverviewChrome && ValueAnimator.areAnimatorsEnabled()) {
                val alive = a.lifetime.token()
                overviewChromeAnim =
                    ValueAnimator.ofFloat(overviewChrome, wantAlpha).apply {
                        duration = 200
                        interpolator = EASE
                        addUpdateListener {
                            if (!alive()) return@addUpdateListener
                            val v = it.animatedValue as Float
                            overviewChrome = v
                            applyChromeAlpha(v)
                        }
                        addListener(
                            object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    if (overviewChromeAnim === animation) overviewChromeAnim = null
                                }

                                override fun onAnimationCancel(animation: Animator) {
                                    if (overviewChromeAnim === animation) overviewChromeAnim = null
                                }
                            },
                        )
                        start()
                    }
            } else {
                overviewChrome = wantAlpha
                applyChromeAlpha(wantAlpha)
            }
        } else if (overviewChromeAnim == null) {
            overviewChrome = wantAlpha
            applyChromeAlpha(wantAlpha)
        }

        resetStrayTransforms(a.dockBox)
        resetStrayTransforms(a.indicator)

        applyContent(
            state.contentAlpha, state.contentTranslationXRatio, state.contentTranslationYDp, state.depth, state.depthBlur,
        )
        slideNotice?.syncVisibility()
        updateDockCover()
        if (becameVisible && a.looks.on("dockOverlay") && !a.landscape && !a.dockBox.isLaidOut) {
            a.afterLayout(a.dockBox) { updateDockCover() }
        }
        a.syncBar()
        armLockWatch()
    }

    private fun applyContent(alpha: Float, txRatio: Float, tyDp: Float, depth: Float, blur: Boolean) {
        if (a.content.alpha != alpha) a.content.alpha = alpha
        val wantA11y =
            if (alpha <= 0f) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        if (a.content.importantForAccessibility != wantA11y) a.content.importantForAccessibility = wantA11y
        val tx = txRatio * a.root.width
        if (a.content.translationX != tx) a.content.translationX = tx
        val ty = tyDp * a.dp
        if (a.content.translationY != ty) a.content.translationY = ty
        a.depth.set(depth, blur = blur)
    }

    private fun applyChromeAlpha(alpha: Float) {
        if (a.dockBox.alpha != alpha) {
            a.dockBox.alpha = alpha
            a.dockBox.syncSemBlurAlpha(alpha)
        }
        if (a.indicator.alpha != alpha) a.indicator.alpha = alpha
    }

    private fun resetStrayTransforms(v: View) {
        if (v.translationX != 0f) v.translationX = 0f
        if (v.translationY != 0f) v.translationY = 0f
        if (v.scaleX != 1f) v.scaleX = 1f
        if (v.scaleY != 1f) v.scaleY = 1f
    }
}
