package dev.vulcanlauncher.home

import android.app.ActivityOptions
import android.app.PendingIntent
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.ui.CARD_MAIN
import dev.vulcanlauncher.ui.CardButton
import dev.vulcanlauncher.ui.CardFrame
import dev.vulcanlauncher.ui.WifiNetwork
import dev.vulcanlauncher.ui.wifiCard
import dev.vulcanlauncher.ui.wifiFact
import org.json.JSONArray
import org.json.JSONObject

/**
 * WiFi Traffic's warnings (heavy background use, a forgotten session) as a card over home, while home is what the user
 * sees. Elsewhere they are WiFi Traffic's notifications.
 */
class WifiWarnings(private val a: MainActivity) {
    private var pkg: String? = null
    private var watching = false
    private val handler = Handler(Looper.getMainLooper())
    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) = look()
        }
    /** Warnings already shown: one closed with Back isn't put up again. */
    private val shown = HashSet<String>()

    private var open: Pair<Overlay, String>? = null

    /** A warning came while something was open over home: it is asked for again once that closes. */
    private var late = false

    private val busy
        get() = a.overlay != null || a.overlays.menu != null || a.drawerOrNull?.visible == true

    /** Something over home opened or closed. */
    fun homeChanged() {
        if (!late || busy) return
        late = false
        // Not at once: a panel often closes only for the next one to open.
        handler.postDelayed({ if (a.resumed) look() }, 400)
    }

    private fun events(p: String) = Uri.parse("content://$p.launcher/events")

    fun start() {
        val p = a.trafficPackage() ?: return
        pkg = p
        // An older WiFi Traffic, or none that answers: nothing to watch.
        watching = runCatching { a.contentResolver.registerContentObserver(events(p), false, observer) }.isSuccess
        look()
    }

    fun stop() {
        if (watching) a.contentResolver.unregisterContentObserver(observer)
        watching = false
    }

    private fun look() {
        val p = pkg ?: return
        wifiIo.execute {
            // Read whole here: an answer of another shape is no answer, not a crash on the main thread.
            val list =
                runCatching {
                        val json =
                            JSONArray(
                                a.contentResolver
                                    .call(Uri.parse("content://$p.launcher"), "events", null, null)!!
                                    .getString("json"),
                            )
                        (0 until json.length()).map { Warning(json.getJSONObject(it)) }
                    }
                    .getOrNull() ?: return@execute
            a.runOnUiThread { show(p, list) }
        }
    }

    private fun show(p: String, list: List<Warning>) {
        // A card whose warning is over or replaced goes away: its button would do nothing.
        val (old, id) = open ?: (null to "")
        if (old != null && old === a.overlays.menu && list.none { it.id == id }) a.overlays.close(old)
        // Not over something the owner is busy with.
        if (!a.resumed) return // looked for again on return
        if (busy) {
            late = list.any { it.id !in shown }
            return
        }
        shown.retainAll(list.map { it.id }.toSet())
        val event = list.firstOrNull { it.id !in shown } ?: return
        shown += event.id
        val overlay = Overlay(OverlayKind.MENU, card(p, event), coversTop = false)
        open = overlay to event.id
        a.showOverlay(overlay)
        late = list.any { it.id !in shown } // the next one, once this is closed
        // The same words in the shade are not needed now; an older WiFi Traffic just keeps them there.
        val extras = Bundle().apply { putString("id", event.id) }
        wifiIo.execute {
            runCatching { a.contentResolver.call(Uri.parse("content://$p.launcher"), "eventShown", null, extras) }
        }
    }

    private fun answer(p: String, id: String, yes: Boolean, slot: Int = -1) {
        a.overlays.close(a.overlays.menu)
        val extras =
            Bundle().apply {
                putString("id", id)
                putBoolean("yes", yes)
                // "Choose" opens WiFi Traffic's own window: a provider can't, the home screen in front can.
                putBoolean("window", true)
                // The network chosen on the card: WiFi Traffic checks it again and connects without its list.
                if (slot >= 0) putInt("slot", slot)
            }
        wifiIo.execute {
            val done =
                runCatching { a.contentResolver.call(Uri.parse("content://$p.launcher"), "eventAction", null, extras) }
                    .getOrNull()
            // It says itself why it couldn't; nothing back means that it never got the answer.
            a.runOnUiThread {
                if (a.isDestroyed) return@runOnUiThread
                if (done == null) return@runOnUiThread a.toast(R.string.wifi_answer_failed)
                @Suppress("DEPRECATION") val window = done.getParcelable<PendingIntent>("open")
                if (window != null) open(window)
            }
        }
    }

    private fun open(window: PendingIntent) {
        // From Android 14 the sender has to say that its own visibility may start the window.
        val options =
            if (Build.VERSION.SDK_INT >= 34)
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            else null
        runCatching { window.send(a, 0, null, null, null, null, options) }
            .onFailure { a.toast(R.string.wifi_answer_failed) }
    }

    /** "Which network?" with the networks on the card itself; "connect" stays off until one is chosen. */
    private fun choice(p: String, event: Warning): View {
        var slot = -1
        val rows = event.networks.map { WifiNetwork(a, it.name, it.note, it.mark) }
        val card =
            a.wifiCard(
                event.title,
                rows = rows,
                above = event.lines,
                other = CardButton(event.secondary) { answer(p, event.id, false) },
                main =
                    CardButton(a.getString(R.string.wifi_sample_connect)) {
                        if (slot >= 0) answer(p, event.id, true, slot)
                    },
                asks = true,
            )
        val main = card.findViewWithTag<View>(CARD_MAIN)
        fun arm() {
            main.isEnabled = slot >= 0
            main.alpha = if (slot >= 0) 1f else .4f
        }
        arm()
        rows.zip(event.networks).forEach { (row, network) ->
            if (network.mark.isEmpty())
                row.setOnClickListener {
                    slot = network.slot
                    rows.forEach { other -> other.chosen = other === row }
                    arm()
                }
        }
        return CardFrame(a, card, a.wifiPlace, a.insets.top, a.insets.bottom)
    }

    private fun card(p: String, event: Warning): View {
        if (event.primary.isNotEmpty() && event.networks.isNotEmpty()) return choice(p, event)
        val card =
            a.wifiCard(
                event.title,
                rows = event.lines.map(a::wifiFact),
                pkg = event.pkg,
                other = CardButton(event.secondary) { answer(p, event.id, false) },
                main = event.primary.takeIf { it.isNotEmpty() }?.let { CardButton(it) { answer(p, event.id, true) } },
            )
        return CardFrame(a, card, a.wifiPlace, a.insets.top, a.insets.bottom)
    }
}

/** One warning as WiFi Traffic tells it. */
private class Warning(json: JSONObject) {
    val id: String = json.getString("id")
    val title: String = json.getString("title")
    /** The application a warning about background use names; null for one about the session. */
    val pkg: String? = json.optString("target").takeIf { json.optString("type") == "heavy" }
    val lines = json.getJSONArray("lines").let { l -> (0 until l.length()).map { l.getString(it) } }
    val primary: String = json.optString("primary")
    val secondary: String = json.optString("secondary")
    /** The accounts of a "which network?" question; empty for every other warning. */
    val networks =
        json.optJSONArray("rows")?.let { r ->
            (0 until r.length()).map {
                val row = r.getJSONObject(it)
                Network(row.getInt("slot"), row.getString("name"), row.optString("note"), row.optString("tag"))
            }
        } ?: emptyList()
}

private class Network(val slot: Int, val name: String, val note: String, val mark: String)
