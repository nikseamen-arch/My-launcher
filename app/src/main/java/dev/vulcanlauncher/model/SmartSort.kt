package dev.vulcanlauncher.model

// Smart folders: which category an app belongs to, decided on the phone. Pure, so it is unit-tested.

/** The categories, in the order folders are offered. [id] is stored, so it never changes. */
enum class SmartCat(val id: String) {
    COMMUNICATION("communication"),
    SOCIAL("social"),
    AI("ai"),
    INTERNET("internet"),
    FINANCE("finance"),
    NEWS("news"),
    MEDIA("media"),
    PHOTOGRAPHY("photography"),
    NAVIGATION("navigation"),
    PRODUCTIVITY("productivity"),
    SHOPPING("shopping"),
    TRAVEL("travel"),
    HEALTH("health"),
    GAMES("games"),
    TOOLS("tools");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id }
    }
}

/** The stored choice "leave this app out of sorting". */
const val SMART_SKIP = "skip"

/** Well-known packages; a name ending in "." covers every package under it. */
private val KNOWN: Map<SmartCat, List<String>> =
    mapOf(
        SmartCat.COMMUNICATION to
            listOf(
                "org.telegram.messenger", "org.thunderdog.challegram", "com.whatsapp", "com.whatsapp.w4b",
                "com.viber.voip", "org.thoughtcrime.securesms", "com.google.android.gm", "com.microsoft.office.outlook",
                "com.discord", "com.skype.raider", "us.zoom.videomeetings", "com.google.android.apps.messaging",
                "com.samsung.android.messaging", "com.google.android.dialer", "com.samsung.android.dialer",
                "com.samsung.android.app.contacts", "com.google.android.contacts", "ru.mail.mailapp",
                "ru.yandex.mail", "jp.naver.line.android", "com.imo.android.imoim",
            ),
        SmartCat.SOCIAL to
            listOf(
                "com.vkontakte.android", "com.instagram.android", "com.instagram.barcelona", "com.facebook.katana",
                "com.twitter.android", "com.zhiliaoapp.musically", "com.reddit.frontpage", "com.linkedin.android",
                "ru.ok.android", "com.snapchat.android", "com.pinterest",
            ),
        SmartCat.AI to
            listOf(
                "com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard", "ai.x.grok",
                "com.microsoft.copilot", "com.deepseek.chat", "ai.perplexity.app.android",
            ),
        SmartCat.INTERNET to
            listOf(
                "app.steklo.traffic", "com.android.chrome", "org.mozilla.firefox", "com.brave.browser",
                "com.sec.android.app.sbrowser", "com.opera.browser", "com.microsoft.emmx",
                "com.yandex.browser", "com.starlink.mobile", "com.wireguard.android", "net.openvpn.openvpn",
                "org.amnezia.vpn", "com.v2ray.ang",
            ),
        SmartCat.FINANCE to
            listOf(
                "ru.sberbankmobile", "com.idamob.tinkoff.android", "ru.alfabank.mobile.android", "ru.vtb24.mobilebanking.android",
                "com.paypal.android.p2pmobile", "com.revolut.revolut", "com.binance.dev", "com.bybit.app",
                "com.samsung.android.spay", "com.google.android.apps.walletnfcrel",
            ),
        SmartCat.NEWS to listOf("com.premiumnews.reader", "ru.fourpda.client", "com.devhd.feedly", "flipboard.app"),
        SmartCat.MEDIA to
            listOf(
                "com.google.android.youtube", "com.google.android.apps.youtube.music", "com.spotify.music",
                "org.videolan.vlc", "com.netflix.mediaclient", "ru.yandex.music", "ru.kinopoisk",
                "com.sec.android.app.music", "com.mxtech.videoplayer.ad",
            ),
        SmartCat.PHOTOGRAPHY to
            listOf(
                "com.sec.android.app.camera", "com.sec.android.gallery3d", "com.google.android.apps.photos",
                "com.google.android.GoogleCamera", "com.adobe.lrmobile", "com.niksoftware.snapseed",
            ),
        SmartCat.NAVIGATION to
            listOf("com.google.android.apps.maps", "ru.yandex.yandexmaps", "ru.dublgis.dgismobile", "com.waze"),
        SmartCat.PRODUCTIVITY to
            listOf(
                "com.google.android.apps.docs", "com.google.android.apps.docs.editors.", "com.google.android.keep",
                "com.google.android.calendar", "com.samsung.android.calendar", "com.samsung.android.app.notes",
                "com.microsoft.office.", "com.adobe.reader", "notion.id",
            ),
        SmartCat.SHOPPING to
            listOf(
                "ru.ozon.app.android", "com.wildberries.ru", "com.alibaba.aliexpresshd", "com.amazon.mShop.android.shopping",
                "com.avito.android", "ru.beru.android",
            ),
        SmartCat.TRAVEL to
            listOf("com.booking", "com.airbnb.android", "ru.aviasales.ru", "ru.rzd.pass", "com.tripadvisor.tripadvisor"),
        SmartCat.HEALTH to listOf("com.sec.android.app.shealth", "com.google.android.apps.fitness", "com.strava"),
        SmartCat.TOOLS to
            listOf(
                "com.sec.android.app.myfiles", "com.sec.android.app.popupcalculator", "com.google.android.calculator",
                "com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.settings",
                "com.android.vending", "com.sec.android.app.samsungapps",
            ),
    )

private fun knownCategory(pkg: String): SmartCat? =
    KNOWN.entries.firstOrNull { (_, names) -> names.any { if (it.endsWith(".")) pkg.startsWith(it) else pkg == it } }?.key

/**
 * [manual] (the user's own choice) first, then the known package, then what [smartCategory] makes of the declared
 * category, role and words. null: not known, or left out ([SMART_SKIP]).
 */
fun smartCat(manual: String?, pkg: String, fallback: Int?): SmartCat? {
    if (manual != null) return SmartCat.of(manual)
    knownCategory(pkg)?.let {
        return it
    }
    // ApplicationInfo.CATEGORY_*: 0 game, 1 audio, 2 video, 3 image, 4 social, 5 news, 6 maps, 7 productivity.
    return when (fallback) {
        0 -> SmartCat.GAMES
        1,
        2 -> SmartCat.MEDIA
        3 -> SmartCat.PHOTOGRAPHY
        4 -> SmartCat.SOCIAL
        5 -> SmartCat.NEWS
        6 -> SmartCat.NAVIGATION
        7 -> SmartCat.PRODUCTIVITY
        CAT_FINANCE -> SmartCat.FINANCE
        CAT_SHOPPING -> SmartCat.SHOPPING
        CAT_HEALTH -> SmartCat.HEALTH
        CAT_TOOLS -> SmartCat.TOOLS
        else -> null
    }
}

/** With [protect] off, the apps about to be sorted leave the folders they are in; a folder left empty goes. */
fun releaseApps(groups: List<Group>, sorted: Set<String>): List<Group> =
    groups.mapNotNull { g ->
        if (g.type != GroupType.FOLDER || g.apps.none { it in sorted }) g
        else g.copy(apps = g.apps.filter { it !in sorted }).takeIf { it.apps.isNotEmpty() }
    }

/** Where a newly installed app is offered: into [folder] ([exists]), or a new one with the loose apps [with] it. */
data class SmartOffer(val folder: String, val exists: Boolean, val with: List<String> = emptyList())

/**
 * For an app of the category called [name], whose other apps are [peers]: the folder of that name, else the folder
 * that is mostly this category (two or more of them), else a new folder when another app of it is loose. null: ask
 * nothing.
 */
fun smartOffer(name: String, peers: Set<String>, groups: List<Group>): SmartOffer? {
    val folders = groups.filter { it.type == GroupType.FOLDER }
    folders
        .firstOrNull { it.name == name }
        ?.let {
            return SmartOffer(it.name, true)
        }
    folders
        .map { f -> f to f.apps.count { it in peers } }
        .filter { (f, n) -> n >= 2 && n * 2 > f.apps.size }
        .maxByOrNull { it.second }
        ?.let {
            return SmartOffer(it.first.name, true)
        }
    val loose = peers - folders.flatMap { it.apps }.toSet()
    return if (loose.isEmpty()) null else SmartOffer(name, false, loose.toList())
}

/** A category the user made; its stored id. Only the user puts apps in it. */
const val CUSTOM_CAT = "custom:"

/** The category [id] ends up in after the merges in [merged] (from id to id); a loop stops where it closes. */
fun mergedCat(id: String, merged: Map<String, String>): String {
    val seen = hashSetOf(id)
    var at = id
    while (true) {
        val next = merged[at] ?: return at
        if (!seen.add(next)) return at
        at = next
    }
}
