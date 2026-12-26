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
            val list =
                runCatching {
                        JSONArray(
                            a.contentResolver
                                .call(Uri.parse("content://$p.launcher"), "events", null, null)!!
                                .getString("json"),
                        )
                    }
                    .getOrNull() ?: return@execute
            a.runOnUiThread { show(p, list) }
        }
    }

    private fun show(p: String, list: JSONArray) {
        // Not over something the owner is busy with.
        if (!a.resumed || a.overlay != null || a.overlays.menu != null || a.drawerOrNull?.visible == true) return
        val event =
            (0 until list.length())
                .map { list.getJSONObject(it) }
                .firstOrNull { key(it) !in shown } ?: return
        shown += key(event)
        a.showOverlay(Overlay(OverlayKind.MENU, card(p, event), coversTop = false))
    }

    private fun key(event: JSONObject) = "${event.optString("id")}/${event.optLong("at")}"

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

    private fun card(p: String, event: JSONObject): View {
        val id = event.optString("id")
        val lines = event.optJSONArray("lines")
        val pad = (12 * a.dp).toInt()
        val card =
            a.wifiCard(
                event.optString("title"),
                (0 until (lines?.length() ?: 0)).map { lines!!.getString(it) },
                other = CardButton(event.optString("secondary")) { answer(p, id, false) },
                main =
                    event.optString("primary").takeIf { it.isNotEmpty() }?.let { CardButton(it) { answer(p, id, true) } },
            )
        return FrameLayout(a).apply {
            setBackgroundColor(0x66000000)
            isClickable = true
            addView(
                card,
                FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                    setMargins(pad, pad, pad, a.insets.bottom + pad)
                },
            )
        }
    }
}
