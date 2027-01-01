package dev.vulcanlauncher.ui

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.VulcanActivity
import dev.vulcanlauncher.home.WifiCache
import dev.vulcanlauncher.home.wifiIo
import dev.vulcanlauncher.model.GlassStyle

/** A button of the card: its words and what it does. */
class CardButton(val label: String, val run: () -> Unit)

/** WiFi Traffic's name, over the title of each of its cards. */
private const val WIFI_TRAFFIC = "WiFi Traffic"

/** How much of the dark glass's fill a card keeps over the blur, in %: the settings cards' look. */
private const val CARD_FILL = 75

/**
 * The card of a warning or a question from WiFi Traffic, looking like a card of Settings. The words come from WiFi
 * Traffic: [above] and [below] are plain lines around the panel that holds [rows]. The icon is [pkg]'s, the application
 * the card is about, or a Wi-Fi tile. [main] is on the right, under the thumb, the brighter one when it is a question's
 * ([asks]); a warning's stay alike, so neither is pressed in haste. [quiet] is a line of text under the two.
 */
fun VulcanActivity.wifiCard(
    title: String,
    rows: List<View>,
    other: CardButton,
    main: CardButton?,
    pkg: String? = null,
    above: List<String> = emptyList(),
    below: List<String> = emptyList(),
    quiet: CardButton? = null,
    asks: Boolean = false,
): LinearLayout {
    val glass = cardGlass()
    val paint = surfacePalette("now")
    val ink = glass?.ink ?: paint.onSurface
    val soft = glass?.inkQuiet ?: paint.onSurfaceVariant
    val accent = glass?.inkAccent ?: paint.primary
    val radius = (glass?.radius ?: 22) * dp
    val pad = (16 * dp).toInt()
    fun below(gap: Float) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (gap * dp).toInt() }
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        if (glass != null) dress(this, glass, radius) else background = rounded(paint.surfaceContainer, radius)
        setPadding(pad, pad, pad, pad)
        isClickable = true
        addView(
            LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(appIcon(pkg.orEmpty(), wifiTile(paint)), (44 * dp).toInt(), (44 * dp).toInt())
                addView(
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(text(WIFI_TRAFFIC, 12f, accent))
                        addView(text(title, 17f, ink, medium = true))
                    },
                    LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = (12 * dp).toInt() },
                )
            },
            LinearLayout.LayoutParams(-1, -2),
        )
        for (line in above) addView(text(line, 14f, soft), below(10f))
        if (rows.isNotEmpty()) addView(inset(rows, glass, paint), below(14f))
        for (line in below) addView(text(line, 13f, soft), below(10f))
        addView(
            LinearLayout(context).apply {
                // By their first lines, a button with two lines slid down and was cut off.
                isBaselineAligned = false
                addView(cardButton(other, false, null, paint), LinearLayout.LayoutParams(0, -1, 1f))
                main?.let {
                    addView(
                        cardButton(it, asks, null, paint).apply { tag = CARD_MAIN },
                        LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = pad / 2 },
                    )
                }
            },
            below(14f),
        )
        quiet?.let {
            addView(
                text(it.label, 14f, accent, medium = true).apply {
                    gravity = Gravity.CENTER
                    minHeight = (44 * dp).toInt()
                    background = pressable(null, 20 * dp, ink)
                    setOnClickListener { _ -> it.run() }
                },
                below(6f),
            )
        }
    }
}

/** The panel sunk into a card, its [rows] divided by hairlines. */
private fun VulcanActivity.inset(rows: List<View>, glass: GlassStyle?, paint: Palette): View {
    val line =
        when {
            glass == null -> paint.outlineVariant
            glass.dark -> 0x1FFFFFFF
            else -> 0x1F000000
        }
    val fill =
        when {
            glass == null -> paint.surfaceHigh
            glass.dark -> 0x2E000000
            else -> 0x59FFFFFF
        }
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(fill, 16 * dp, line)
        clipToOutline = true
        rows.forEachIndexed { i, row ->
            if (i > 0)
                addView(
                    View(context).apply { setBackgroundColor(line) },
                    LinearLayout.LayoutParams(-1, maxOf(1, (dp / 2).toInt())).apply {
                        marginStart = (14 * dp).toInt()
                        marginEnd = (14 * dp).toInt()
                    },
                )
            addView(row, LinearLayout.LayoutParams(-1, -2))
        }
    }
}

/** A warning's line in the panel, with its amounts of data brighter than the words. */
fun VulcanActivity.wifiFact(line: String): View {
    val glass = cardGlass()
    val paint = surfacePalette("now")
    val words =
        SpannableString(line).apply {
            for (at in amounts(line)) {
                val ink = ForegroundColorSpan(glass?.ink ?: paint.onSurface)
                setSpan(ink, at.first, at.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), at.first, at.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    return text(words, 14f, glass?.inkQuiet ?: paint.onSurfaceVariant).apply {
        setPadding((14 * dp).toInt(), (11 * dp).toInt(), (14 * dp).toInt(), (11 * dp).toInt())
    }
}

private val AMOUNT = Regex("""\d+(?:[.,]\d+)?[\s\u00A0\u202F]?(?:[КМГТ]?Б|[KMGT]?B)(?:/[сs])?(?!\p{L})""")

/** Where [line] names an amount of data or a speed ("48 МБ", "2.4 MB/s"). */
fun amounts(line: String): List<IntRange> = AMOUNT.findAll(line).map { it.range }.toList()

/** The Wi-Fi sign on a tile of the theme, for a card about the connection itself. */
private fun VulcanActivity.wifiTile(paint: Palette): Drawable =
    glassTile(symbol("wifi", size = 25f), 44)
        ?: LayerDrawable(arrayOf(rounded(paint.secondaryContainer, 12 * dp), symbol("wifi", paint.onSecondaryContainer, 25f)))
            .apply {
                setLayerGravity(1, Gravity.CENTER)
                setLayerSize(1, (25 * dp).toInt(), (25 * dp).toInt())
            }

/** [pkg]'s icon, read off the main thread; [otherwise] until then, and for an application Android doesn't show us. */
private fun VulcanActivity.appIcon(pkg: String, otherwise: Drawable): ImageView =
    ImageView(this).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val kept = WifiCache.icons[pkg]
        setImageDrawable(kept ?: otherwise)
        if (kept == null && pkg.isNotEmpty())
            wifiIo.execute {
                val icon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull() ?: return@execute
                runOnUiThread {
                    WifiCache.icons.put(pkg, icon)
                    setImageDrawable(icon)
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

/**
 * Dresses [card] as a card of Settings: the menus' glass, a dark one lighter over the blur. Without a blur it is all but
 * solid, so nothing shows through the words.
 */
private fun VulcanActivity.dress(card: View, glass: GlassStyle, radius: Float) {
    val clear = if (glass.dark) glass.copy(opacity = glass.opacity * CARD_FILL / 100) else glass
    val solid = glass.copy(opacity = maxOf(glass.opacity, 97))
    if (this is MainActivity) return home.glassSurface(card, if (home.viewBlur && glass.blur > 0) clear else solid, radius)
    val blurred = windowBlur() > 0
    val worn = if (blurred) clear else solid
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
            rows = listOf(120, 45).mapIndexed { i, n -> WifiChoice(this, getString(R.string.wifi_sample_app, i + 1), "$n $mb") },
            above = listOf(getString(R.string.wifi_sample_info)),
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

/** A ticked line of the question: an application and what it spends. A tap anywhere on it turns the tick. */
@SuppressLint("ViewConstructor")
class WifiChoice(a: VulcanActivity, name: String, value: String, pkg: String = "") : LinearLayout(a) {
    private val box = CheckBox(a)
    val chosen
        get() = box.isChecked

    init {
        val glass = a.cardGlass()
        val paint = a.surfacePalette("now")
        val ink = glass?.ink ?: paint.onSurface
        val soft = glass?.inkQuiet ?: paint.onSurfaceVariant
        val dp = a.dp
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = (48 * dp).toInt()
        setPaddingRelative((14 * dp).toInt(), (6 * dp).toInt(), (6 * dp).toInt(), (6 * dp).toInt())
        background = a.pressable(null, 0f, ink)
        val blank = a.rounded(soft and 0xFFFFFF or 0x33000000, 9 * dp)
        addView(a.appIcon(pkg, blank), (32 * dp).toInt(), (32 * dp).toInt())
        addView(
            a.text(name, 15f, ink).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            },
            LayoutParams(0, -2, 1f).apply {
                marginStart = (11 * dp).toInt()
                marginEnd = (8 * dp).toInt()
            },
        )
        addView(a.text(value, 13f, soft))
        box.apply {
            isChecked = true
            isClickable = false
            isFocusable = false
            background = null
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            buttonTintList =
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(glass?.inkAccent ?: paint.primary, soft),
                )
        }
        addView(box)
        setOnClickListener { box.toggle() }
        contentDescription = "$name, $value"
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = CheckBox::class.java.name
        info.isCheckable = true
        @Suppress("DEPRECATION")
        info.isChecked = box.isChecked
    }
}

/** The tag of a card's main button, for a card that keeps it off until something is chosen. */
const val CARD_MAIN = "main"

/** One network of WiFi Traffic's question. One that can't be chosen is dimmed and says why in [mark]. */
class WifiNetwork(a: VulcanActivity, name: String, note: String, mark: String) : LinearLayout(a) {
    private val radio = RadioButton(a)
    var chosen
        get() = radio.isChecked
        set(value) {
            radio.isChecked = value
        }

    init {
        val glass = a.cardGlass()
        val paint = a.surfacePalette("now")
        val ink = glass?.ink ?: paint.onSurface
        val soft = glass?.inkQuiet ?: paint.onSurfaceVariant
        val dp = a.dp
        val usable = mark.isEmpty()
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = (56 * dp).toInt()
        setPaddingRelative((8 * dp).toInt(), (6 * dp).toInt(), (14 * dp).toInt(), (6 * dp).toInt())
        if (usable) background = a.pressable(null, 0f, ink)
        radio.apply {
            isClickable = false
            isFocusable = false
            background = null
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            buttonTintList =
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(glass?.inkAccent ?: paint.primary, soft),
                )
        }
        addView(radio)
        addView(
            LinearLayout(context).apply {
                orientation = VERTICAL
                addView(a.text(name, 15f, ink, medium = true))
                addView(a.text(note, 13f, soft))
            },
            LayoutParams(0, -2, 1f).apply { marginStart = (6 * dp).toInt() },
        )
        if (!usable) addView(a.text(mark, 12f, soft, medium = true))
        isEnabled = usable
        alpha = if (usable) 1f else .45f
        contentDescription = listOf(name, note, mark).filter { it.isNotEmpty() }.joinToString(", ")
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = RadioButton::class.java.name
        info.isCheckable = true
        @Suppress("DEPRECATION")
        info.isChecked = radio.isChecked
    }
}

/** The card in a scroll: with large text or a low window its buttons must still be reachable. */
fun VulcanActivity.scrolled(card: View) =
    ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        addView(card)
    }
