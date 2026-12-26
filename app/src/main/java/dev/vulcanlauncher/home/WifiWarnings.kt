package dev.vulcanlauncher.home

import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.ui.CardButton
import dev.vulcanlauncher.ui.scrolled
import dev.vulcanlauncher.ui.wifiCard
import org.json.JSONArray
import org.json.JSONObject

/**
 * WiFi Traffic's warnings (heavy background use, a forgotten session) as a card over home, while home is what the user
 * sees. Elsewhere they are WiFi Traffic's notifications.
 */
class WifiWarnings(private val a: MainActivity) {
    private var pkg: String? = null
    private var watching = false
    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = look()
        }
    /** Warnings already shown: one closed with Back isn't put up again. */
    private val shown = HashSet<String>()

    private var open: Pair<Overlay, String>? = null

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
        if (!a.resumed || a.overlay != null || a.overlays.menu != null || a.drawerOrNull?.visible == true) return
        shown.retainAll(list.map { it.id }.toSet())
        val event = list.firstOrNull { it.id !in shown } ?: return
        shown += event.id
        val overlay = Overlay(OverlayKind.MENU, card(p, event), coversTop = false)
        open = overlay to event.id
        a.showOverlay(overlay)
        // The same words in the shade are not needed now; an older WiFi Traffic just keeps them there.
        val extras = Bundle().apply { putString("id", event.id) }
        wifiIo.execute {
            runCatching { a.contentResolver.call(Uri.parse("content://$p.launcher"), "eventShown", null, extras) }
        }
    }

    private fun answer(p: String, id: String, yes: Boolean) {
        a.overlays.close(a.overlays.menu)
        val extras =
            Bundle().apply {
                putString("id", id)
                putBoolean("yes", yes)
            }
        wifiIo.execute {
            runCatching { a.contentResolver.call(Uri.parse("content://$p.launcher"), "eventAction", null, extras) }
        }
    }

    private fun card(p: String, event: Warning): View {
        val pad = (12 * a.dp).toInt()
        val card =
            a.wifiCard(
                event.title,
                event.lines,
                other = CardButton(event.secondary) { answer(p, event.id, false) },
                main = event.primary.takeIf { it.isNotEmpty() }?.let { CardButton(it) { answer(p, event.id, true) } },
            )
        return FrameLayout(a).apply {
            setBackgroundColor(0x66000000)
            isClickable = true
            addView(
                a.scrolled(card),
                FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                    setMargins(pad, a.insets.top + pad, pad, a.insets.bottom + pad)
                },
            )
        }
    }
}

/** One warning as WiFi Traffic tells it. */
private class Warning(json: JSONObject) {
    val id: String = json.getString("id")
    val title: String = json.getString("title")
    val lines = json.getJSONArray("lines").let { l -> (0 until l.length()).map { l.getString(it) } }
    val primary: String = json.optString("primary")
    val secondary: String = json.optString("secondary")
}
