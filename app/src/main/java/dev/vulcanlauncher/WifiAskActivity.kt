package dev.vulcanlauncher

import android.content.Intent
import android.os.Bundle
import dev.vulcanlauncher.home.TRAFFIC
import dev.vulcanlauncher.home.wifiPlace
import dev.vulcanlauncher.ui.CardButton
import dev.vulcanlauncher.ui.CardFrame
import dev.vulcanlauncher.ui.WifiChoice
import dev.vulcanlauncher.ui.blurBehind
import dev.vulcanlauncher.ui.wifiCard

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
        val checks =
            strings("names").mapIndexed { i, name ->
                WifiChoice(this, name, values.getOrNull(i).orEmpty(), pkgs.getOrNull(i).orEmpty())
            }
        val note = word("note").lines()

        fun done(block: List<String>?) {
            if (block == null) setResult(RESULT_CANCELED)
            else setResult(RESULT_OK, Intent().putExtra("block", block.toTypedArray()))
            finish()
        }

        val card =
            wifiCard(
                word("title"),
                rows = checks,
                above = note.take(1),
                below = note.drop(1),
                other = CardButton(word("cancel")) { done(null) },
                main = CardButton(word("primary")) { done(pkgs.filterIndexed { i, _ -> checks.getOrNull(i)?.chosen == true }) },
                quiet = CardButton(word("skip")) { done(emptyList()) },
                asks = true,
            )
        root = CardFrame(this, card, h.wifiPlace).apply { fitsSystemWindows = true }
        setContentView(root)
        blurBehind(window)
    }
}
