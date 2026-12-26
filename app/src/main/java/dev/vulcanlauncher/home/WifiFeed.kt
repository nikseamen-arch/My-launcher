package dev.vulcanlauncher.home

import org.json.JSONObject
import java.util.Locale

/** One application's line on the Wi-Fi page. */
data class WifiApp(
    val name: String,
    val pkg: String,
    val bytes: Long,
    val uid: Int = NO_UID,
    val fw: String = "",
    /** Bytes a second right now, -1 when WiFi Traffic doesn't measure it. */
    val rate: Long = -1,
    val connections: Int = 0,
)

/** WiFi Traffic's per-app blocking: whether it is in force and how many apps are listed. */
data class WifiFirewall(val state: String = "NONE", val count: Int = 0)

const val NO_UID = -1_000_000

/** What WiFi Traffic answered; a part it wasn't asked for is null. */
data class WifiData(
    val access: Boolean,
    val known: Boolean,
    val limit: Long,
    val used: Long,
    val rx: Long,
    val tx: Long,
    val apps: List<WifiApp>?,
    val appsTotal: Long,
    /** "Right now" has nothing to compare with yet. */
    val waiting: Boolean,
    /** Start of each of the last days and what went over Wi-Fi in it, oldest first. */
    val days: List<Pair<Long, Long>>?,
    val firewall: WifiFirewall = WifiFirewall(),
    /** "Right now" comes with speeds and connections: WiFi Traffic has Shizuku. */
    val live: Boolean = false,
)

/** WiFi Traffic's answer; null if it can't be read. */
fun parseWifi(json: String?): WifiData? = runCatching {
    val o = JSONObject(json!!)
    val limit = o.getJSONObject("limit")
    val speed = o.getJSONObject("speed")
    val apps = o.optJSONArray("apps")
    val days = o.optJSONArray("days")
    WifiData(
        access = o.getBoolean("access"),
        known = limit.getBoolean("known"),
        limit = limit.getLong("total"),
        used = limit.getLong("used"),
        rx = speed.getLong("rx"),
        tx = speed.getLong("tx"),
        apps = apps?.let(::wifiApps),
        appsTotal = o.optLong("appsTotal"),
        waiting = o.optBoolean("waiting"),
        days = days?.let { d ->
            (0 until d.length()).map { d.getJSONObject(it).getLong("at") to d.getJSONObject(it).getLong("bytes") }
        },
        live = o.optBoolean("live"),
        firewall =
            o.optJSONObject("fw")?.let { WifiFirewall(it.getString("state"), it.optInt("count")) } ?: WifiFirewall(),
    )
}
    .getOrNull()

private fun wifiApps(a: org.json.JSONArray): List<WifiApp> =
    (0 until a.length()).map {
        val row = a.getJSONObject(it)
        WifiApp(
            row.getString("name"),
            row.optString("pkg"),
            row.getLong("bytes"),
            row.optInt("uid", NO_UID),
            row.optString("fw"),
            row.optLong("rate", -1),
            row.optInt("conns"),
        )
    }

/** The cut off applications; null if WiFi Traffic can't list them. */
fun parseBlocked(json: String?): List<WifiApp>? = runCatching { wifiApps(JSONObject(json!!).getJSONArray("apps")) }
    .getOrNull()

data class WifiConnection(val ip: String, val port: Int, val udp: Boolean)

/** One application right now: bytes a second, today's bytes and what it is connected to. */
data class WifiAppLive(
    val waiting: Boolean,
    val rx: Long,
    val tx: Long,
    val today: Long,
    val fw: String,
    val connections: List<WifiConnection>,
)

/** Null when WiFi Traffic has no access to measure it, or is too old to answer. */
fun parseWifiApp(json: String?): WifiAppLive? = runCatching {
    val o = JSONObject(json!!)
    require(o.getBoolean("ok"))
    val list = o.getJSONArray("conns")
    WifiAppLive(
        waiting = o.optBoolean("waiting"),
        rx = o.getLong("rx"),
        tx = o.getLong("tx"),
        today = o.getLong("today"),
        fw = o.optString("fw"),
        connections =
            (0 until list.length()).map {
                val c = list.getJSONObject(it)
                WifiConnection(c.getString("ip"), c.getInt("port"), c.optBoolean("udp"))
            },
    )
}
    .getOrNull()

enum class PortKind { SECURE, PLAIN, NOTIFICATIONS, NAMES, TIME, OTHER }

/** What a port is usually used for. */
fun portKind(port: Int, udp: Boolean): PortKind =
    when {
        port == 443 || port == 853 -> PortKind.SECURE
        port == 80 && !udp -> PortKind.PLAIN
        port in 5228..5230 -> PortKind.NOTIFICATIONS
        port == 53 -> PortKind.NAMES
        port == 123 && udp -> PortKind.TIME
        else -> PortKind.OTHER
    }

/** A byte count as number and unit index (0: B, 1: KB, 2: MB, 3: GB), 1024 to a step, as WiFi Traffic counts. */
fun byteParts(bytes: Long, locale: Locale): Pair<String, Int> {
    var value = bytes.coerceAtLeast(0).toDouble()
    var unit = 0
    while (value >= 1000 && unit < 3) {
        value /= 1024
        unit++
    }
    val digits = if (unit == 0 || value >= 100) 0 else if (value >= 10) 1 else 2
    return String.format(locale, "%.${digits}f", value) to unit
}

/** The share of the limit still left, 0 to 100. */
fun percentLeft(limit: Long, used: Long): Int =
    if (limit <= 0) 0 else ((limit - used).coerceAtLeast(0) * 100.0 / limit).toInt().coerceIn(0, 100)

/** The list's height that makes a page of [content] pixels, the list being [list] of them, take [room]. */
fun filledHeight(list: Int, room: Int, content: Int, min: Int): Int = maxOf(min, list + room - content)
