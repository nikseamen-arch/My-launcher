package dev.vulcanlauncher.home

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.vulcanlauncher.HomeState
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.showSettings
import dev.vulcanlauncher.settings.SLIDE_PANEL_PAGE
import dev.vulcanlauncher.icons.IconStyle
import dev.vulcanlauncher.icons.IconView
import dev.vulcanlauncher.model.App
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.model.Motion
import dev.vulcanlauncher.model.badgeMode
import dev.vulcanlauncher.model.slideBounds
import dev.vulcanlauncher.model.slideCapacity
import dev.vulcanlauncher.model.slideKeys
import dev.vulcanlauncher.model.slideHidesIcons

/** Normal home hides regular icons only while a dock is visible; overview and drag still show the saved layout. */
fun MainActivity.slideHomeIconsHidden() =
    slideHidesIcons(
        looks.on("slidePanel"), chrome.dockShown, drag.homeState == HomeState.NORMAL,
        drag.dragging && !drag.waiting, overlay?.kind == OverlayKind.RESIZE,
    )

/** Both the editor and home use the same available automatic selection, including the other Fold profile. */
fun MainActivity.slideSelection(value: String, source: List<Item>, capacity: Int): List<String> =
    slideKeys(value, source, capacity) { key ->
        repo.app(key)?.let { !repo.spaces.isPrivate(it) } == true
    }

/** The exact visible selection, shared by the tray and its closed notification indicator. */
fun MainActivity.slideApps(): List<App> =
    slideSelection(looks.str("slideApps"), items, slideCapacity(looks.int("slideRows"), looks.int("slideCols")))
        .mapNotNull(repo::app)
        .filterNot(repo.spaces::isPrivate).distinctBy { it.key }
        .take(slideCapacity(looks.int("slideRows"), looks.int("slideCols")))

fun MainActivity.toggleSlidePanel() {
    if (overlay?.kind == OverlayKind.SLIDE_PANEL) {
        closeOverlay()
        return
    }
    if (!slideHomeIconsHidden() || overlay != null || overlays.menu != null || !viewsReady ||
        drawerOrNull?.visible == true || !dockBox.isShown || root.width == 0) return
    val rows = looks.int("slideRows")
    val cols = looks.int("slideCols")
    val apps = slideApps()
    if (apps.isEmpty()) {
        // With no apps selected, the first tap offers the editor rather than opening an empty tray.
        showSettings(SLIDE_PANEL_PAGE)
        return
    }
    val dockAt = IntArray(2).also(dockBox::getLocationInWindow)
    val rootAt = IntArray(2).also(root::getLocationInWindow)
    val margin = (8 * dp).toInt()
    val geo = slideBounds(
        content.paddingLeft + margin, content.paddingTop + margin,
        root.width - content.paddingRight - margin, root.height - content.paddingBottom - margin,
        dockAt[0] - rootAt[0], dockAt[1] - rootAt[1], landscape,
        (640 * dp).toInt(), (rows * 90 * dp + 2 * margin).toInt(), (4 * dp).toInt(),
    ) ?: return
    if (geo.height < rows * (40 * dp).toInt()) return
    val wrapper = FrameLayout(this).apply {
        clipChildren = true
        clipToPadding = true
        isClickable = true
        layoutParams = FrameLayout.LayoutParams(geo.width, geo.height, Gravity.TOP or Gravity.LEFT).apply {
            leftMargin = geo.left
            topMargin = geo.top
        }
    }
    val tray = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(margin, margin, margin, margin)
        isClickable = true
        val style = looks.str("slideStyle")
        if (style != "bare") {
            val opacity = (100 - looks.int("slideAlpha")) * 255 / 100
            val glass = style == "glass"
            val fill = (opacity shl 24) or (if (glass) 0x303638 else 0x181A1C)
            background = GradientDrawable().apply {
                cornerRadius = 24 * dp
                setColor(fill)
                setStroke(maxOf(1, dp.toInt()), ((opacity * 0.6f).toInt() shl 24) or 0xA6A9AF)
            }
        }
    }
    wrapper.addView(tray, FrameLayout.LayoutParams(-1, -1))
    val sourceStyle = style("")
    val iconStyle = IconStyle(
        sizePx = sourceStyle.sizePx, labels = looks.on("slideLabels"),
        labelSize = sourceStyle.labelSize, labelColor = Color.WHITE, shadow = true,
        iconShadow = sourceStyle.iconShadow, font = sourceStyle.font, lines = 1,
    )
    val badge = badgeStyle()
    for (r in 0 until rows) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        tray.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
        for (c in 0 until cols) {
            val app = apps.getOrNull(r * cols + c)
            val existing = app?.let { target ->
                items.firstOrNull { it.page >= 0 && it.isApp && repo.app(it)?.key == target.key }
            }
            val face = existing?.let { resolve(it, dock = false) }
            val v = if (app == null) View(this) else IconView(
                this, face?.first ?: repo.label(app), face?.second ?: repo.icon(app),
                iconStyle, badge, repo.badgeKey(app.pkg, app.serial),
            ).apply {
                if (looks.badgeMode().shows) badges.show(image, badgeKey)
                setOnClickListener {
                    if (this@toggleSlidePanel.overlay?.view !== wrapper) return@setOnClickListener
                    launch(app, this)
                    if (this@toggleSlidePanel.overlay?.view === wrapper) closeOverlay()
                }
            }
            row.addView(v, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }
    val distance = if (landscape) geo.width.toFloat() else geo.height.toFloat()
    fun offset(v: Float) {
        if (landscape) tray.translationX = v else tray.translationY = v
    }
    val duration = Motion.ms(looks.int("slideSpeed").toLong())
    val animate = !Motion.off && ValueAnimator.areAnimatorsEnabled()
    if (animate) offset(distance)
    showOverlay(Overlay(
        OverlayKind.SLIDE_PANEL, wrapper,
        exit = { done ->
            tray.animate().cancel()
            if (!animate) done()
            else tray.animate().translationX(if (landscape) distance else 0f)
                .translationY(if (landscape) 0f else distance)
                .setDuration(duration).setInterpolator(DecelerateInterpolator()).withEndAction(done).start()
        },
        // Model changes invalidate this transient view, including application removal and icon changes.
        refresh = { false },
        coversTop = false,
    ))
    if (animate) tray.animate().translationX(0f).translationY(0f)
        .setDuration(duration).setInterpolator(DecelerateInterpolator()).start()
}
