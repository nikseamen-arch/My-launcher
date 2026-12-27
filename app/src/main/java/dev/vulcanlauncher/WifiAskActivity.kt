package dev.vulcanlauncher

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import dev.vulcanlauncher.home.TRAFFIC
import dev.vulcanlauncher.ui.CardButton
import dev.vulcanlauncher.ui.scrolled
import dev.vulcanlauncher.ui.wifiCard
import dev.vulcanlauncher.ui.wifiCheck

/**
 * The question WiFi Traffic asks before it connects Starlink, shown in the theme of home: which of the applications
 * to cut off first. Only the choice goes back; the blocking and the connection are WiFi Traffic's.
 */
class WifiAskActivity : VulcanActivity() {
    override val home
        get() = checkNotNull(MainActivity.running?.get())

    override val handOffs = dev.vulcanlauncher.home.HandOffs(read = { null }, write = {}, ended = { _, _, _ -> })

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (callingPackage !in TRAFFIC) return finish()
        val h = MainActivity.running?.get()
        // Home isn't there to take the theme from: WiFi Traffic asks in its own dialog.
        if (h == null || h.isDestroyed) {
            setResult(RESULT_FIRST_USER)
            return finish()
        }
        store = h.store
        looks = h.looks
        applyOrientation()
        recolor()
        fun strings(name: String) = intent.getStringArrayExtra(name).orEmpty()
        fun word(name: String) = intent.getStringExtra(name).orEmpty()
        val values = strings("values")
        val pkgs = strings("pkgs")
        val checks = strings("names").mapIndexed { i, name -> wifiCheck(name, values.getOrNull(i).orEmpty()) }

        fun done(block: List<String>?) {
            if (block == null) setResult(RESULT_CANCELED)
            else setResult(RESULT_OK, Intent().putExtra("block", block.toTypedArray()))
            finish()
        }

        val card =
            wifiCard(
                word("title"),
                word("note").lines(),
                rows = checks,
                other = CardButton(word("cancel")) { done(null) },
                main = CardButton(word("primary")) { done(pkgs.filterIndexed { i, _ -> checks.getOrNull(i)?.isChecked == true }) },
                quiet = CardButton(word("skip")) { done(emptyList()) },
            )
        val pad = (12 * dp).toInt()
        root =
            FrameLayout(this).apply {
                setBackgroundColor(0x66000000)
                fitsSystemWindows = true
                addView(
                    scrolled(card),
                    FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(pad, pad, pad, pad) },
                )
            }
        setContentView(root)
    }
}
