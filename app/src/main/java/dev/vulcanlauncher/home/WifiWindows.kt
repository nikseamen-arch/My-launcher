package dev.vulcanlauncher.home

import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.ui.glassFor
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.ink
import dev.vulcanlauncher.ui.inkAccent
import dev.vulcanlauncher.ui.inkQuiet
import dev.vulcanlauncher.ui.pageTint
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.styleFullscreenDialog
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tint
import java.util.Locale

/** As often as the Wi-Fi page asks for speeds. */
private const val EVERY_MS = 3_000L

private fun MainActivity.askJson(pkg: String, method: String, extras: Bundle?): String? =
    runCatching { contentResolver.call(Uri.parse("content://$pkg.launcher"), method, null, extras)?.getString("json") }
        .getOrNull()

private fun MainActivity.wifiSize(bytes: Long): String {
    val locale = resources.configuration.locales[0] ?: Locale.getDefault()
    val (number, unit) = byteParts(bytes, locale)
    val units = intArrayOf(R.string.wifi_unit_b, R.string.wifi_unit_kb, R.string.wifi_unit_mb, R.string.wifi_unit_gb)
    return number + " " + getString(units[unit])
}

private fun MainActivity.icon(pkg: String): ImageView {
    val view = ImageView(this)
    val kept = WifiCache.icons[pkg]
    if (kept != null) view.setImageDrawable(kept)
    else
        runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()?.let {
            WifiCache.icons.put(pkg, it)
            view.setImageDrawable(it)
        }
    return view
}

/** A window over the Wi-Fi page in home's glass; [column] is filled by the caller. Swiping [handle] down closes it. */
private class WifiWindow(val a: MainActivity, closed: () -> Unit) {
    val glass = a.glassFor("news")
    private val m3 = a.surfacePalette("now")
    val ink = glass?.ink ?: m3.onSurface
    val quiet = glass?.inkQuiet ?: m3.onSurfaceVariant
    val accent = glass?.inkAccent ?: m3.primary
    val radius = (glass?.radius ?: 22) * a.dp
    val pad = (16 * a.dp).toInt()
    val dialog = Dialog(a, android.R.style.Theme_Translucent_NoTitleBar)
    var open = true
        private set

    val column =
        LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, a.insets.top + pad / 2, pad, a.insets.bottom + pad)
        }

    private val scroll = ScrollView(a).apply { addView(column) }

    /** Buttons that stay under the list; hidden until a window puts some there. */
    val bar =
        LinearLayout(a).apply {
            gravity = Gravity.END
            visibility = View.GONE
            setPadding(pad, pad / 2, pad, a.insets.bottom + pad)
        }

    fun card() =
        LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = glass?.let { a.glassPane(it, radius, it.tint(true)) } ?: a.rounded(m3.surfaceContainer, radius)
            setPadding(pad, pad * 3 / 4, pad, pad * 3 / 4)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad * 3 / 4 }
        }

    fun button(label: String, action: () -> Unit) =
        a.text(label, 15f, accent, medium = true).apply {
            gravity = Gravity.CENTER
            background = a.pressable(a.rounded(accent and 0xFFFFFF or 0x1F000000, 24 * a.dp), 24 * a.dp, ink)
            setOnClickListener { action() }
        }

    fun swipeDown(handle: View) {
        var from = 0f
        handle.isClickable = true
        handle.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) from = e.rawY
            if (e.actionMasked == MotionEvent.ACTION_UP && e.rawY - from > 64 * a.dp) dialog.dismiss()
            false
        }
    }

    init {
        dialog.setContentView(
            LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(bar, -1, -2)
            },
        )
        a.styleFullscreenDialog(dialog)
        dialog.window?.apply {
            var blurred = false
            if (Build.VERSION.SDK_INT >= 31 && windowManager.isCrossWindowBlurEnabled) {
                addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                attributes = attributes.apply { blurBehindRadius = (64 * a.dp).toInt() }
                blurred = true
            }
            val dark = glass?.dark ?: true
            val tint = glass?.pageTint(blurred) ?: m3.surface
            val alpha = maxOf(tint ushr 24, if (blurred) 0xD0 else 0xF8)
            setBackgroundDrawable(ColorDrawable((alpha shl 24) or (tint and 0xFFFFFF)))
            if (Build.VERSION.SDK_INT >= 30) {
                val light =
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
            }
        }
        dialog.setOnDismissListener {
            open = false
            a.dialogs -= dialog
            closed()
        }
        a.dialogs += dialog
        dialog.show()
    }
}

/** One application's speeds and connections, asked anew while the window is open. */
fun MainActivity.showWifiApp(app: WifiApp, openTraffic: () -> Unit, closed: () -> Unit) {
    val pkg = trafficPackage() ?: return openTraffic()
    val w = WifiWindow(this, closed)
    val pad = w.pad
    var fw = app.fw
    var live: WifiAppLive? = null
    var answered = false
    var render: () -> Unit = {}

    fun toggle(block: Boolean) {
        wifiIo.execute {
            val result = askBlock(pkg, app.pkg, block)
            runOnUiThread {
                if (!w.open) return@runOnUiThread
                if (result == "OK") fw = if (block) "blocked" else "free"
                else {
                    val say = if (result == "NO_WIFI") R.string.wifi_needs_wifi else R.string.wifi_block_failed
                    android.widget.Toast.makeText(this, say, android.widget.Toast.LENGTH_SHORT).show()
                }
                render()
            }
        }
    }

    val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    w.column.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = pad })
    w.column.addView(body)
    w.column.addView(
        w.button(getString(R.string.wifi_open_in)) {
            w.dialog.dismiss()
            openTraffic()
        },
        LinearLayout.LayoutParams(-1, (48 * dp).toInt()).apply { topMargin = pad / 2 },
    )
    w.swipeDown(header)

    render = {
        val off = fw == "blocked" || fw == "waiting"
        header.removeAllViews()
        header.addView(
            text("‹", 32f, w.ink).apply {
                gravity = Gravity.CENTER
                contentDescription = getString(R.string.news_back)
                setOnClickListener { w.dialog.dismiss() }
            },
            (40 * dp).toInt(),
            (48 * dp).toInt(),
        )
        header.addView(icon(app.pkg), LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt()))
        header.addView(
            text(app.name, 20f, w.ink, medium = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(pad * 3 / 4, 0, 0, 0)
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        if (fw.isNotEmpty())
            header.addView(
                BlockButton(this, fw, w.quiet, dp).apply {
                    contentDescription = getString(if (off) R.string.wifi_allow else R.string.wifi_block)
                    setOnClickListener { toggle(!off) }
                },
                (48 * dp).toInt(),
                (48 * dp).toInt(),
            )

        body.removeAllViews()
        val now = live
        body.addView(
            w.card().apply {
                if (off) {
                    addView(text(getString(R.string.wifi_cut_off), 18f, BLOCK_RED, medium = true))
                } else {
                    addView(
                        LinearLayout(context).apply {
                            listOf(R.string.wifi_down to now?.rx, R.string.wifi_up to now?.tx).forEach { (name, rate) ->
                                addView(
                                    LinearLayout(context).apply {
                                        orientation = LinearLayout.VERTICAL
                                        addView(text(getString(name), 13f, w.quiet))
                                        val value =
                                            if (rate == null || now?.waiting == true) "…"
                                            else getString(R.string.wifi_per_second, wifiSize(rate))
                                        addView(text(value, 22f, w.ink, medium = true))
                                    },
                                    LinearLayout.LayoutParams(0, -2, 1f),
                                )
                            }
                        },
                    )
                    addView(text(getString(R.string.wifi_refreshes), 12f, w.quiet))
                }
                val today = now?.today ?: app.bytes
                addView(
                    text(getString(R.string.wifi_today_wifi, wifiSize(today)), 14f, w.ink)
                        .apply { setPadding(0, pad / 2, 0, 0) },
                )
            },
        )
        body.addView(
            w.card().apply {
                when {
                    off -> addView(text(getString(R.string.wifi_no_connections), 15f, w.quiet))
                    !answered -> addView(text(getString(R.string.news_loading), 15f, w.quiet))
                    now == null -> addView(text(getString(R.string.wifi_no_live), 15f, w.quiet))
                    else -> {
                        addView(text(getString(R.string.wifi_conns_title, now.connections.size), 15f, w.accent, medium = true))
                        now.connections.forEach { c ->
                            val kind =
                                when (portKind(c.port, c.udp)) {
                                    PortKind.SECURE -> R.string.wifi_port_secure
                                    PortKind.PLAIN -> R.string.wifi_port_plain
                                    PortKind.NOTIFICATIONS -> R.string.wifi_port_push
                                    PortKind.NAMES -> R.string.wifi_port_names
                                    PortKind.TIME -> R.string.wifi_port_time
                                    PortKind.OTHER -> 0
                                }
                            val port = getString(R.string.wifi_port, c.port)
                            addView(text("● " + c.ip, 15f, w.ink).apply { setPadding(0, pad / 2, 0, 0) })
                            addView(text(if (kind == 0) port else port + " · " + getString(kind), 12f, w.quiet))
                        }
                        addView(
                            text(getString(R.string.wifi_only_ip), 12f, w.quiet).apply { setPadding(0, pad, 0, 0) },
                        )
                    }
                }
            },
        )
    }
    render()

    val extras = Bundle().apply {
        putInt("uid", app.uid)
        putString("pkg", app.pkg)
    }
    // Asks while the window is on screen: not with another app over home, or the screen off.
    val ticker =
        object : View(this) {
            private val tick = Runnable { ask() }
            private var asking = false

            private fun ask() {
                if (asking || !w.open) return
                asking = true
                wifiIo.execute {
                    val answer = parseWifiApp(askJson(pkg, "app", extras))
                    runOnUiThread {
                        asking = false
                        if (!w.open) return@runOnUiThread
                        answered = true
                        live = answer
                        answer?.fw?.let { fw = it }
                        render()
                        removeCallbacks(tick)
                        if (windowVisibility == VISIBLE) postDelayed(tick, EVERY_MS)
                    }
                }
            }

            override fun onWindowVisibilityChanged(visibility: Int) {
                super.onWindowVisibilityChanged(visibility)
                removeCallbacks(tick)
                if (visibility == VISIBLE) ask()
            }

            override fun onDetachedFromWindow() {
                removeCallbacks(tick)
                super.onDetachedFromWindow()
            }
        }
    w.column.addView(ticker, 0, 0)
}

/** Only the cut off applications, to let them back without looking for each in the list. */
fun MainActivity.showWifiBlocked(closed: () -> Unit) {
    val pkg = trafficPackage() ?: return
    val w = WifiWindow(this, closed)
    val pad = w.pad
    var fill: (WifiApp?) -> Unit = {}

    fun change(apps: List<WifiApp>, block: Boolean, undo: WifiApp?) {
        wifiIo.execute {
            var result: String? = "OK"
            for (app in apps) {
                result = askBlock(pkg, app.pkg, block)
                if (result != "OK") break
            }
            runOnUiThread {
                if (!w.open) return@runOnUiThread
                if (result != "OK") {
                    val say = if (result == "NO_WIFI") R.string.wifi_needs_wifi else R.string.wifi_block_failed
                    android.widget.Toast.makeText(this, say, android.widget.Toast.LENGTH_SHORT).show()
                }
                fill(undo.takeIf { result == "OK" })
            }
        }
    }

    fun show(apps: List<WifiApp>?, undo: WifiApp?) {
        w.column.removeAllViews()
        val header =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(text(getString(R.string.wifi_blocked_title, apps?.size ?: 0), 22f, w.ink, medium = true))
                addView(text(getString(R.string.wifi_blocked_hint), 13f, w.quiet))
                setPadding(0, pad / 2, 0, pad)
            }
        w.swipeDown(header)
        w.column.addView(header)
        // Close is on the right, under a right thumb.
        w.column.setPadding(pad, insets.top + pad / 2, pad, pad)
        w.bar.visibility = View.VISIBLE
        w.bar.removeAllViews()
        fun half(label: String, gap: Int, action: () -> Unit) =
            w.bar.addView(
                w.button(label, action),
                LinearLayout.LayoutParams(0, (52 * dp).toInt(), 1f).apply { marginStart = gap },
            )
        if (undo == null && apps != null && apps.size > 1)
            half(getString(R.string.wifi_allow_all), 0) {
                sheet()
                    .setMessage(R.string.wifi_allow_all_ask)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.wifi_allow) { _, _ -> change(apps, false, null) }
                    .show()
            }
        half("✕  " + getString(R.string.wifi_close), if (w.bar.childCount > 0) pad / 2 else 0) { w.dialog.dismiss() }
        if (apps == null) {
            w.column.addView(text(getString(R.string.wifi_old), 15f, w.ink))
            return
        }
        apps.forEach { app ->
            w.column.addView(
                LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, pad / 2, 0, pad / 2)
                    addView(icon(app.pkg), LinearLayout.LayoutParams((36 * dp).toInt(), (36 * dp).toInt()))
                    addView(
                        LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(pad * 3 / 4, 0, pad / 2, 0)
                            addView(text(app.name, 16f, w.ink))
                            addView(text(getString(R.string.wifi_today_of, wifiSize(app.bytes)), 12f, w.quiet))
                        },
                        LinearLayout.LayoutParams(0, -2, 1f),
                    )
                    addView(
                        BlockButton(context, "blocked", w.quiet, dp).apply {
                            contentDescription = getString(R.string.wifi_allow)
                            setOnClickListener { change(listOf(app), false, app) }
                        },
                        (48 * dp).toInt(),
                        (48 * dp).toInt(),
                    )
                },
            )
        }
        if (undo != null)
            w.column.addView(
                w.card().apply {
                    addView(text(getString(R.string.wifi_allowed_done, undo.name), 14f, w.ink))
                    addView(
                        w.button(getString(R.string.undo)) { change(listOf(undo), true, null) },
                        LinearLayout.LayoutParams(-1, (44 * dp).toInt()).apply { topMargin = pad / 2 },
                    )
                },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad / 2 },
            )
    }

    fill = { undo ->
        wifiIo.execute {
            val apps = parseBlocked(askJson(pkg, "blocked", null))
            runOnUiThread { if (w.open) show(apps, undo) }
        }
    }
    fill(null)
}
