package dev.vulcanlauncher.home

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.model.GlassStyle
import dev.vulcanlauncher.settings.Reorder
import dev.vulcanlauncher.settings.moveItem
import dev.vulcanlauncher.ui.Palette
import dev.vulcanlauncher.ui.glassPane
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tint
import dev.vulcanlauncher.ui.viewBlur

// Layout data, like NOW_ORDER: it is part of the backup, not a global look or theme setting.
internal const val TOOLS_TILE_ORDER = "toolsTileOrder"
internal val TOOLS_DEFAULT_TILES = listOf("wifi", "bluetooth", "display", "vpn", "nfc", "sound", "dnd", "battery")

/** null means the initial layout, an empty string means the user removed every tile. */
internal fun toolsTileOrder(saved: String?, known: Set<String>): List<String> =
    (saved?.split(',') ?: TOOLS_DEFAULT_TILES).filter { it in known }.distinct()

private data class ToolTile(
    val id: String,
    val title: Int,
    val icon: Int,
    val group: Int,
    val actions: List<String>,
    val feature: String? = null,
)

private val tileCatalog = listOf(
    ToolTile("wifi", R.string.tools_wifi, R.drawable.tools_ic_wifi, 0, listOf("android.settings.WIFI_SETTINGS"), PackageManager.FEATURE_WIFI),
    ToolTile("bluetooth", R.string.tools_bluetooth, R.drawable.tools_ic_bluetooth, 0, listOf("android.settings.BLUETOOTH_SETTINGS"), PackageManager.FEATURE_BLUETOOTH),
    ToolTile("mobile", R.string.tools_mobile, R.drawable.tools_ic_mobile, 0, listOf("android.settings.NETWORK_OPERATOR_SETTINGS", "android.settings.DATA_ROAMING_SETTINGS"), PackageManager.FEATURE_TELEPHONY),
    ToolTile("vpn", R.string.tools_vpn, R.drawable.tools_ic_vpn, 0, listOf("android.settings.VPN_SETTINGS")),
    ToolTile("nfc", R.string.tools_nfc, R.drawable.tools_ic_nfc, 0, listOf("android.settings.NFC_SETTINGS"), PackageManager.FEATURE_NFC),
    ToolTile("airplane", R.string.tools_airplane, R.drawable.tools_ic_airplane, 0, listOf("android.settings.AIRPLANE_MODE_SETTINGS")),
    ToolTile("display", R.string.tools_display, R.drawable.tools_ic_display, 1, listOf("android.settings.DISPLAY_SETTINGS")),
    ToolTile("sound", R.string.tools_sound, R.drawable.tools_ic_sound, 1, listOf("android.settings.SOUND_SETTINGS")),
    ToolTile("dnd", R.string.tools_dnd, R.drawable.tools_ic_dnd, 1, listOf("android.settings.ZEN_MODE_SETTINGS")),
    ToolTile("battery", R.string.tools_battery, R.drawable.tools_ic_battery, 1, listOf("android.intent.action.POWER_USAGE_SUMMARY", "android.settings.BATTERY_SAVER_SETTINGS")),
    ToolTile("storage", R.string.tools_storage, R.drawable.tools_ic_storage, 1, listOf("android.settings.INTERNAL_STORAGE_SETTINGS")),
    ToolTile("apps", R.string.sec_apps, R.drawable.tools_ic_apps, 2, listOf("android.settings.APPLICATION_SETTINGS", "android.settings.MANAGE_APPLICATIONS_SETTINGS")),
    ToolTile("notifications", R.string.tools_notifications, R.drawable.tools_ic_notifications, 2, listOf("android.settings.NOTIFICATION_SETTINGS", "android.settings.ALL_APPS_NOTIFICATION_SETTINGS")),
    ToolTile("location", R.string.tools_location, R.drawable.tools_ic_location, 2, listOf("android.settings.LOCATION_SOURCE_SETTINGS")),
    ToolTile("security", R.string.tools_security, R.drawable.tools_ic_vpn, 2, listOf("android.settings.SECURITY_SETTINGS")),
    ToolTile("accessibility", R.string.tools_accessibility, R.drawable.tools_ic_accessibility, 2, listOf("android.settings.ACCESSIBILITY_SETTINGS")),
    ToolTile("date", R.string.tools_date, R.drawable.tools_ic_date, 2, listOf("android.settings.DATE_SETTINGS")),
    ToolTile("language", R.string.tools_language, R.drawable.tools_ic_language, 2, listOf("android.settings.LOCALE_SETTINGS")),
)
private val tileById = tileCatalog.associateBy { it.id }
private val groupLabels = listOf(R.string.tools_connections, R.string.tools_device, R.string.action_tab_system)

/** One instance belongs to one Tools page. Editing only refreshes its tile card, never home or the calendar. */
internal class ToolsTiles(
    private val a: MainActivity,
    private val card: LinearLayout,
    private val palette: Palette,
    private val glass: GlassStyle?,
    private val ink: Int,
    private val accent: Int,
) {
    private fun px(n: Int) = (n * a.dp).toInt()
    private fun col() = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    // Only public Android settings activities from system packages, never a third-party handler.
    private val targets = HashMap<String, List<Intent>>()
    private fun targets(tile: ToolTile): List<Intent> = targets.getOrPut(tile.id) {
        if (tile.feature != null && !a.packageManager.hasSystemFeature(tile.feature)) return@getOrPut emptyList()
        tile.actions.mapNotNull { action ->
            val intent = Intent(action)
            val info = a.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull { r ->
                r.activityInfo.exported && r.activityInfo.applicationInfo.flags and
                    (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            }?.activityInfo ?: return@mapNotNull null
            intent.setComponent(ComponentName(info.packageName, info.name))
        }
    }

    private fun order(): List<String> = toolsTileOrder(
        a.store.data.getString(TOOLS_TILE_ORDER, null),
        tileById.keys,
    )

    private fun available(ids: List<String>) = ids.mapNotNull(tileById::get).filter { targets(it).isNotEmpty() }

    private fun open(tile: ToolTile) {
        if (targets(tile).none { runCatching { a.startActivity(Intent(it)) }.isSuccess }) {
            targets.remove(tile.id)
            a.toast(R.string.cant_open, a.getString(tile.title))
        }
    }

    private fun image(tile: ToolTile, color: Int) = ImageView(a).apply {
        setImageResource(tile.icon)
        setColorFilter(color)
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun tileView(tile: ToolTile) = col().apply {
        val corner = 16 * a.dp
        val face = glass?.let { a.glassPane(it, corner, it.tint(a.viewBlur)) }
            ?: a.rounded(palette.surfaceHigh, corner)
        background = a.pressable(face, corner, accent)
        gravity = Gravity.CENTER
        setPadding(px(3), px(6), px(3), px(6))
        contentDescription = a.getString(tile.title)
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        addView(image(tile, accent), LinearLayout.LayoutParams(px(26), px(26)))
        addView(a.text(a.getString(tile.title), 11f, ink, medium = true).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(5) })
        setOnClickListener { open(tile) }
    }

    fun render() {
        card.removeAllViews()
        card.addView(a.text(a.getString(R.string.tools_quick), 17f, ink, medium = true))
        val selected = available(order())
        if (selected.isEmpty()) {
            card.addView(a.text(a.getString(R.string.tools_add_tile), 15f, accent).apply {
                minHeight = px(48)
                gravity = Gravity.CENTER_VERTICAL
                setOnClickListener { showEditor() }
            })
            return
        }
        val screenWidth = a.resources.configuration.screenWidthDp
        val width = if (screenWidth >= 600) screenWidth / 2 else screenWidth
        val font = a.resources.configuration.fontScale
        val cols = if (width < 300 || font >= 1.6f) 2 else if (width < 340 || font >= 1.25f) 3 else 4
        val height = px((80 * font.coerceAtLeast(1f)).toInt())
        for (group in selected.chunked(cols)) {
            card.addView(row().apply {
                for (tile in group) {
                    addView(tileView(tile), LinearLayout.LayoutParams(0, height, 1f).apply {
                        setMargins(px(3), px(5), px(3), px(2))
                    })
                }
                repeat(cols - group.size) {
                    addView(View(a), LinearLayout.LayoutParams(0, height, 1f).apply {
                        setMargins(px(3), px(5), px(3), px(2))
                    })
                }
            })
        }
    }

    fun showEditor() {
        targets.clear() // Recheck the device's available settings when opening the editor.
        // Draft changes take effect only after Done; Back discards them.
        val all = available(tileCatalog.map { it.id })
        val supportedIds = all.map { it.id }.toSet()
        var draft = order().filter { it in supportedIds }
        val list = col()
        val rows = col()
        list.setPadding(px(16), px(8), px(16), px(12))
        list.addView(a.text(a.getString(R.string.tools_tiles), 17f, a.m3.onSurface, medium = true))
        list.addView(rows)
        val add = a.text(a.getString(R.string.tools_add_tile), 16f, a.m3.primary, medium = true).apply {
            gravity = Gravity.CENTER_VERTICAL
            minHeight = px(48)
            setPadding(px(12), px(6), px(12), px(6))
            background = a.pressable(a.rounded(a.m3.surfaceHigh, 12 * a.dp), 12 * a.dp)
        }
        list.addView(add)
        var revision = 0
        fun rebuild() {
            val current = ++revision
            rows.removeAllViews()
            val shown = draft.mapNotNull(tileById::get)
            val views = shown.map { tile ->
                row().apply {
                    minimumHeight = px(52)
                    addView(image(tile, a.m3.primary), LinearLayout.LayoutParams(px(26), px(26)))
                    addView(a.text(a.getString(tile.title), 16f, a.m3.onSurface).apply {
                        setPadding(px(12), 0, 0, 0)
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                }.also { rows.addView(it, LinearLayout.LayoutParams(-1, -2)) }
            }
            val reorder = Reorder(a, views) { from, to ->
                if (current == revision && rows.isAttachedToWindow) {
                    draft = moveItem(draft, from, to)
                    rebuild()
                }
            }
            views.forEachIndexed { index, view ->
                val tile = shown[index]
                view.addView(reorder.handle(view), LinearLayout.LayoutParams(px(48), px(48)))
                view.addView(a.text("⊖", 24f, a.m3.onSurfaceVariant).apply {
                    gravity = Gravity.CENTER
                    contentDescription = a.getString(R.string.remove) + ": " + a.getString(tile.title)
                    background = a.pressable(null, 24 * a.dp)
                    setOnClickListener {
                        draft = draft.filterNot { it == tile.id }
                        rebuild()
                    }
                }, LinearLayout.LayoutParams(px(48), px(48)))
            }
            if (shown.isEmpty()) rows.addView(a.text(a.getString(R.string.tools_no_tiles), 14f, a.m3.onSurfaceVariant))
            add.isEnabled = draft.size < all.size
            add.visibility = if (add.isEnabled) View.VISIBLE else View.GONE
        }
        add.setOnClickListener { choose(all, draft) { picked -> draft = (draft + picked).distinct(); rebuild() } }
        rebuild()
        val scroll = ScrollView(a).apply { addView(list) }
        val dialog = a.sheet()
            .setTitle(a.getString(R.string.tools_page_settings))
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(a.getString(R.string.reset), null)
            .setPositiveButton(a.getString(R.string.done)) { _, _ ->
                a.store.edit { data.putString(TOOLS_TILE_ORDER, draft.joinToString(",")) }
                render()
            }
            .show()
        dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            draft = TOOLS_DEFAULT_TILES.filter { it in supportedIds }
            rebuild()
        }
    }

    private fun choose(all: List<ToolTile>, existing: List<String>, onPicked: (List<String>) -> Unit) {
        val picked = linkedSetOf<String>()
        val body = col().apply { setPadding(px(16), px(6), px(16), px(8)) }
        val search = EditText(a).apply {
            hint = a.getString(R.string.settings_search)
            setSingleLine(true)
            setTextColor(a.m3.onSurface)
            setHintTextColor(a.m3.onSurfaceVariant)
        }
        val choices = col()
        body.addView(search, LinearLayout.LayoutParams(-1, -2))
        body.addView(ScrollView(a).apply { addView(choices) }, LinearLayout.LayoutParams(-1, -2))
        fun rebuild(query: String) {
            choices.removeAllViews()
            for ((group, label) in groupLabels.withIndex()) {
                val shown = all.filter { it.group == group && a.getString(it.title).contains(query.trim(), ignoreCase = true) }
                if (shown.isEmpty()) continue
                choices.addView(a.text(a.getString(label), 14f, a.m3.onSurfaceVariant, medium = true).apply {
                    setPadding(0, px(12), 0, px(4))
                })
                for (tile in shown) {
                    val checked = tile.id in existing || tile.id in picked
                    choices.addView(row().apply {
                        minimumHeight = px(48)
                        addView(image(tile, a.m3.primary), LinearLayout.LayoutParams(px(26), px(26)))
                        addView(a.text(a.getString(tile.title), 15f, a.m3.onSurface).apply {
                            setPadding(px(12), 0, 0, 0)
                        }, LinearLayout.LayoutParams(0, -2, 1f))
                        addView(a.text(if (checked) "✓" else "+", 22f, a.m3.primary).apply {
                            gravity = Gravity.CENTER
                        }, LinearLayout.LayoutParams(px(48), px(48)))
                        isSelected = checked
                        contentDescription = a.getString(tile.title)
                        if (tile.id !in existing) setOnClickListener {
                            if (!picked.add(tile.id)) picked.remove(tile.id)
                            rebuild(search.text.toString())
                        }
                    })
                }
            }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { rebuild(s.toString()) }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        rebuild("")
        a.sheet().setTitle(a.getString(R.string.tools_add_tile)).setView(body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(a.getString(R.string.done)) { _, _ -> onPicked(picked.toList()) }
            .show()
    }
}
