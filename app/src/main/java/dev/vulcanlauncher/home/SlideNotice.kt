package dev.vulcanlauncher.home

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.icons.BadgeStyle
import dev.vulcanlauncher.icons.IconStyle
import dev.vulcanlauncher.icons.IconView
import dev.vulcanlauncher.model.App
import dev.vulcanlauncher.model.BadgeMode
import dev.vulcanlauncher.model.slideBounds
import dev.vulcanlauncher.model.slideNoticeNumber
import dev.vulcanlauncher.model.slideNoticeTotal
import dev.vulcanlauncher.model.slideNotifications
import dev.vulcanlauncher.ui.symbol

/**
 * Non-modal home chrome for the closed slide-out panel. Only its pill is touchable. It is not part of the grid,
 * and never reserves space from the dock or widgets. Counts come from the existing badge event stream.
 */
class SlideNotice(private val a: MainActivity) : FrameLayout(a) {
    private val mode = a.looks.str("slideNotice")
    private val red = 0xFFE44848.toInt()
    private val origin = IntArray(2)
    private val at = IntArray(2)
    private var notices = emptyList<Pair<App, Int>>()

    private fun px(n: Int) = (n * a.dp).toInt()

    private val pill = LinearLayout(a).apply {
        gravity = Gravity.CENTER
        orientation = LinearLayout.HORIZONTAL
        minimumWidth = px(48)
        minimumHeight = px(48)
        clipChildren = false
        if (mode != "dot") {
            setPadding(px(6), 0, px(6), 0)
            background = GradientDrawable().apply {
                cornerRadius = 24 * a.dp
                setColor(0xE624282D.toInt())
                setStroke(maxOf(1, a.dp.toInt()), 0x669AA0AA)
            }
        }
        setOnClickListener { if (eligible()) a.toggleSlidePanel() }
    }

    init {
        visibility = GONE
        clipChildren = false
        addView(pill, LayoutParams(-2, -2, Gravity.TOP or Gravity.LEFT))
    }

    private fun eligible() =
        a.viewsReady && a.slideHomeIconsHidden() && !a.welcoming && !a.drag.dragging &&
            a.overlay == null && a.overlays.menu == null && a.drawerOrNull?.visible != true &&
            a.dockBox.isShown && notices.isNotEmpty()

    fun syncVisibility() {
        val want = if (eligible()) VISIBLE else GONE
        if (visibility != want) visibility = want
    }

    fun refresh(force: Boolean) {
        if (!a.viewsReady) return
        val next = slideNotifications(a.slideApps(), { a.repo.badgeKey(it.pkg, it.serial) }, a.badges::appCount)
        if (force || next != notices) {
            notices = next
            rebuildPill()
        }
        syncVisibility()
    }

    private fun rebuildPill() {
        pill.removeAllViews()
        if (notices.isEmpty()) return
        val total = slideNoticeTotal(notices.map { it.second })
        pill.contentDescription = resources.getQuantityString(R.plurals.a11y_notifications, total, total)
        when (mode) {
            "dot" -> pill.addView(View(a).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(red)
                }
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(px(10), px(10)))
            "count" -> {
                pill.addView(ImageView(a).apply {
                    setImageDrawable(a.symbol("notifications", Color.WHITE, 20f))
                    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(px(24), px(24)))
                pill.addView(number(slideNoticeNumber(total)).apply {
                    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                    setPadding(px(4), 0, px(4), 0)
                }, LinearLayout.LayoutParams(-2, -1))
            }
            "mini" -> {
                val style = IconStyle(px(28), false, 12f, Color.WHITE, false, false)
                val badge = BadgeStyle(BadgeMode.NUMERIC, "topRight", 1f, red, ink = "white")
                for ((app, count) in notices.take(3)) {
                    pill.addView(IconView(a, a.repo.label(app), a.repo.icon(app), style, badge,
                        a.repo.badgeKey(app.pkg, app.serial)).apply {
                        image.badgeCount = count
                        setOnClickListener { if (eligible()) a.launch(app, this) }
                    }, LinearLayout.LayoutParams(px(48), px(48)))
                }
                val more = notices.size - 3
                if (more > 0) pill.addView(number("+$more").apply {
                    minimumWidth = px(48)
                    setOnClickListener { if (eligible()) a.toggleSlidePanel() }
                }, LinearLayout.LayoutParams(-2, px(48)))
            }
        }
    }

    private fun number(value: String) = TextView(a).apply {
        text = value
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        textSize = 14f
        isSingleLine = true
    }

    fun hits(root: HomeRoot, x: Float, y: Float) = isShown && root.hits(pill, x, y)

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        anchorChanged()
    }

    /** Re-anchor to the real dock (including Fold landscape and floating dock); no re-layout of home. */
    fun anchorChanged() {
        if (visibility != VISIBLE || !a.dockBox.isLaidOut || width == 0 || pill.width == 0) return
        getLocationInWindow(origin)
        a.dockBox.getLocationInWindow(at)
        val dockLeft = at[0] - origin[0]
        var dockTop = at[1] - origin[1]
        // Keep the page-dot strip and the optional drawer arrow usable.
        if (!a.landscape) for (strip in a.homeTaps) {
            if (strip === a.workspace || strip === a.dock || !strip.isShown || strip.height <= 0) continue
            strip.getLocationInWindow(at)
            val top = at[1] - origin[1]
            if (top < dockTop && top + strip.height >= dockTop - px(32)) dockTop = top
        }
        val margin = px(8)
        val geo = slideBounds(
            a.content.paddingLeft + margin, a.content.paddingTop + margin,
            width - a.content.paddingRight - margin, height - a.content.paddingBottom - margin,
            dockLeft, dockTop, a.landscape, pill.width, pill.height, px(4),
        )
        if (geo == null || geo.width < pill.width || geo.height < pill.height) {
            pill.visibility = INVISIBLE
            return
        }
        pill.visibility = VISIBLE
        pill.translationX = (geo.left - pill.left).toFloat()
        pill.translationY = (geo.top - pill.top).toFloat()
    }
}
