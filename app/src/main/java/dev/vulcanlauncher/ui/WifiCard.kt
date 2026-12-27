package dev.vulcanlauncher.ui

import android.app.Dialog
import android.content.res.ColorStateList
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.VulcanActivity
import dev.vulcanlauncher.model.GlassStyle

/** A button of the card: its words and what it does. */
class CardButton(val label: String, val run: () -> Unit)

/**
 * The card of a warning or a question from WiFi Traffic, in the theme of home's menus. The words come from WiFi
 * Traffic. [main] is on the right, under the thumb, the brighter one when it is a question's ([asks]); a warning's stay
 * alike, so neither is pressed in haste. [quiet] is a line of text under the two.
 */
fun VulcanActivity.wifiCard(
    title: String,
    lines: List<String>,
    rows: List<View> = emptyList(),
    other: CardButton,
    main: CardButton?,
    quiet: CardButton? = null,
    asks: Boolean = false,
): LinearLayout {
    val glass = cardGlass()
    val paint = surfacePalette("now")
    val ink = glass?.ink ?: paint.onSurface
    val soft = glass?.inkQuiet ?: paint.onSurfaceVariant
    val radius = (glass?.radius ?: 22) * dp
    val pad = (18 * dp).toInt()
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        if (glass != null) dress(this, glass, radius) else background = rounded(paint.surfaceContainer, radius)
        setPadding(pad, pad, pad, pad)
        isClickable = true
        addView(text(title, 18f, ink, medium = true))
        for (line in lines) addView(text(line, 14f, soft), LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 4 })
        for (row in rows) addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 4 })
        addView(
            LinearLayout(context).apply {
                // By their first lines, a button with two lines slid down and was cut off.
                isBaselineAligned = false
                addView(cardButton(other, false, glass, paint), LinearLayout.LayoutParams(0, -1, 1f))
                main?.let {
                    addView(
                        cardButton(it, asks, glass, paint),
                        LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = pad / 2 },
                    )
                }
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad },
        )
        quiet?.let {
            addView(
                text(it.label, 14f, glass?.inkAccent ?: paint.primary, medium = true).apply {
                    gravity = Gravity.CENTER
                    minHeight = (44 * dp).toInt()
                    background = pressable(null, 20 * dp, ink)
                    setOnClickListener { _ -> it.run() }
                },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 2 },
            )
        }
    }
}

/**
 * A button of the card in the theme's own fills, the brighter one when [chosen]. Long words take two lines, and the row
 * keeps both buttons one height.
 */
internal fun VulcanActivity.cardButton(button: CardButton, chosen: Boolean, glass: GlassStyle?, paint: Palette): View {
    val fill =
        when {
            glass == null -> if (chosen) paint.primary else paint.secondaryContainer
            chosen -> chosenFill(glass.dark)
            else -> (if (glass.dark) 0x1FFFFFFF else 0x66FFFFFF)
        }
    val ink = glass?.ink ?: if (chosen) paint.onPrimary else paint.onSecondaryContainer
    val face = rounded(fill, 20 * dp, glass?.let { rimColor(it.dark) } ?: 0)
    return text(button.label, 14f, ink, medium = true).apply {
        gravity = Gravity.CENTER
        minHeight = (48 * dp).toInt()
        setPadding((12 * dp).toInt(), (6 * dp).toInt(), (12 * dp).toInt(), (6 * dp).toInt())
        background = pressable(face, 20 * dp, ink)
        setOnClickListener { button.run() }
    }
}

/** The glass of the launcher's menus, which the cards wear too; null with Glass off. */
internal fun VulcanActivity.cardGlass() = home.glassFor("menu")

/** The blur under a window of its own that holds a card, in px; 0 where the phone or the theme has none. */
private fun VulcanActivity.windowBlur(): Int {
    if (Build.VERSION.SDK_INT < 31 || !windowManager.isCrossWindowBlurEnabled) return 0
    return ((cardGlass()?.blur ?: 0) * dp).toInt()
}

/** Blurs what is behind [window], as the theme's glass does: a card in it would show it through. */
fun VulcanActivity.blurBehind(window: Window) {
    val radius = windowBlur()
    if (radius <= 0 || Build.VERSION.SDK_INT < 31) return
    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
    window.attributes = window.attributes.apply { blurBehindRadius = radius }
}

/** Dresses [card] as the launcher's menus. Without a blur it is all but solid, so nothing shows through the words. */
private fun VulcanActivity.dress(card: View, glass: GlassStyle, radius: Float) {
    val solid = glass.copy(opacity = maxOf(glass.opacity, 97))
    if (this is MainActivity) return home.glassSurface(card, if (home.viewBlur && glass.blur > 0) glass else solid, radius)
    val blurred = windowBlur() > 0
    val worn = if (blurred) glass else solid
    card.background = home.glassPane(worn, radius, worn.tint(blurred))
}

/** Where on the screen the cards stand: one place for the question and the warnings, as the owner chose. */
enum class CardPlace(val key: String, val gravity: Int) {
    TOP("top", Gravity.TOP),
    CENTER("center", Gravity.CENTER_VERTICAL),
    BOTTOM("bottom", Gravity.BOTTOM);

    companion object {
        /** Anything but a known place is the bottom, as it was before there was a choice. */
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: BOTTOM
    }
}

/** The widest a card gets, in dp: on the unfolded screen it stands in the middle. */
private const val CARD_MAX_DP = 420

/** The width of a card with [room] px beside its margins, on a screen of [density]. */
fun cardWidth(room: Int, density: Float) = minOf(room, (CARD_MAX_DP * density).toInt()).coerceAtLeast(0)

/** The dimmed screen under a card, which it holds at [place], [top] and [bottom] px from the edges. */
class CardFrame(a: VulcanActivity, card: View, place: CardPlace, top: Int = 0, bottom: Int = 0) : FrameLayout(a) {
    private val density = a.dp

    init {
        setBackgroundColor(0x66000000)
        isClickable = true
        val pad = (12 * density).toInt()
        addView(
            a.scrolled(card),
            LayoutParams(-1, -2, place.gravity or Gravity.CENTER_HORIZONTAL).apply {
                setMargins(pad, top + pad, pad, bottom + pad)
            },
        )
    }

    // Measured, not set once: the question outlives a fold, and the width changes with it.
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val lp = getChildAt(0).layoutParams as ViewGroup.MarginLayoutParams
        val room = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight - lp.leftMargin - lp.rightMargin
        lp.width = cardWidth(room, density)
        super.onMeasure(widthSpec, heightSpec)
    }
}

/** A made-up question at [place], to see where the cards will stand: every button only closes it. */
fun VulcanActivity.showSampleCard(place: CardPlace) {
    val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
    val close = { dialog.dismiss() }
    val mb = getString(R.string.wifi_unit_mb)
    val card =
        wifiCard(
            getString(R.string.wifi_sample_title),
            listOf(getString(R.string.wifi_sample_info)),
            rows = listOf(120, 45).mapIndexed { i, n -> wifiCheck(getString(R.string.wifi_sample_app, i + 1), "$n $mb") },
            other = CardButton(getString(R.string.cancel), close),
            main = CardButton(getString(R.string.wifi_sample_connect), close),
            asks = true,
        )
    dialog.setContentView(
        CardFrame(this, card, place).apply {
            fitsSystemWindows = true
            setOnClickListener { close() }
        },
    )
    dialog.window?.let {
        it.setLayout(-1, -1)
        blurBehind(it)
    }
    dialog.show()
}

/** A ticked line of the question: an application and what it spends. */
fun VulcanActivity.wifiCheck(name: String, value: String): CheckBox {
    val glass = cardGlass()
    val paint = surfacePalette("now")
    return CheckBox(this).apply {
        text = "$name · $value"
        textSize = 15f
        setTextColor(glass?.ink ?: paint.onSurface)
        buttonTintList = ColorStateList.valueOf(glass?.inkAccent ?: paint.primary)
        isChecked = true
        minHeight = (44 * dp).toInt()
    }
}

/** The card in a scroll: with large text or a low window its buttons must still be reachable. */
fun VulcanActivity.scrolled(card: View) =
    ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        addView(card)
    }
