package dev.vulcanlauncher.ui

import android.app.Dialog
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.R
import dev.vulcanlauncher.VulcanActivity

/** A button of the card: its words and what it does. */
class CardButton(val label: String, val run: () -> Unit)

/**
 * The card of a warning or a question from WiFi Traffic, in the theme of the Wi-Fi page. The words come from WiFi
 * Traffic. [main] is on the right, under the thumb, in the accent colour when it is a question's ([asks]); a warning's
 * stay alike, so neither is pressed in haste. [quiet] is a line of text under the two.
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
    val glass = home.glassFor("news")
    val paint = surfacePalette("now")
    val ink = glass?.ink ?: paint.onSurface
    val soft = glass?.inkQuiet ?: paint.onSurfaceVariant
    val radius = (glass?.radius ?: 22) * dp
    val pad = (18 * dp).toInt()
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        // Without blur behind it the glass is nearly opaque, so the words read over any wallpaper.
        background = glass?.let { home.glassPane(it, radius, it.tint(false)) } ?: rounded(paint.surfaceContainer, radius)
        setPadding(pad, pad, pad, pad)
        isClickable = true
        addView(text(title, 18f, ink, medium = true))
        for (line in lines) addView(text(line, 14f, soft), LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 4 })
        for (row in rows) addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 4 })
        addView(
            LinearLayout(context).apply {
                addView(tonalButton(other.label, paint, other.run), LinearLayout.LayoutParams(0, -2, 1f))
                main?.let {
                    val accent = glass?.inkAccent ?: paint.primary
                    addView(
                        if (asks) accentButton(it, accent) else tonalButton(it.label, paint, it.run),
                        LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = pad / 2 },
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

private fun VulcanActivity.accentButton(button: CardButton, fill: Int): View {
    val ink = onColor(fill)
    return text(button.label, 14f, ink, medium = true).apply {
        gravity = Gravity.CENTER
        minHeight = (48 * dp).toInt()
        setPadding((16 * dp).toInt(), 0, (16 * dp).toInt(), 0)
        background = pressable(rounded(fill, 20 * dp), 20 * dp, ink)
        setOnClickListener { button.run() }
    }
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
    dialog.window?.setLayout(-1, -1)
    dialog.show()
}

/** A ticked line of the question: an application and what it spends. */
fun VulcanActivity.wifiCheck(name: String, value: String): CheckBox {
    val glass = home.glassFor("news")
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
