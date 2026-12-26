package dev.vulcanlauncher.settings

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.InputType
import android.text.format.DateFormat
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.VulcanActivity
import dev.vulcanlauncher.model.AI_BATCH
import dev.vulcanlauncher.model.AI_MODEL_GPT
import dev.vulcanlauncher.model.AI_MODEL_LLAMA
import dev.vulcanlauncher.model.AiApp
import dev.vulcanlauncher.model.App
import dev.vulcanlauncher.model.CAT_FINANCE
import dev.vulcanlauncher.model.CAT_HEALTH
import dev.vulcanlauncher.model.CAT_SHOPPING
import dev.vulcanlauncher.model.CAT_TOOLS
import dev.vulcanlauncher.model.CUSTOM_CAT
import dev.vulcanlauncher.model.Group
import dev.vulcanlauncher.model.GroupType
import dev.vulcanlauncher.model.SMART_FOLDERS
import dev.vulcanlauncher.model.SMART_SKIP
import dev.vulcanlauncher.model.SmartCat
import dev.vulcanlauncher.model.Surface
import dev.vulcanlauncher.model.aiContent
import dev.vulcanlauncher.model.aiModelName
import dev.vulcanlauncher.model.aiPing
import dev.vulcanlauncher.model.aiRequest
import dev.vulcanlauncher.model.aiResults
import dev.vulcanlauncher.model.groups
import dev.vulcanlauncher.model.groupsToJson
import dev.vulcanlauncher.model.mergedCat
import dev.vulcanlauncher.model.releaseApps
import dev.vulcanlauncher.model.smartCat
import dev.vulcanlauncher.model.smartCategory
import dev.vulcanlauncher.model.smartGroups
import dev.vulcanlauncher.model.smartOffer
import dev.vulcanlauncher.panel
import dev.vulcanlauncher.ui.Toggle
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.readAsSwitch
import dev.vulcanlauncher.ui.symbol
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tonalButton
import org.json.JSONArray
import org.json.JSONObject

private const val MANUAL = "smartManual"
private const val NAMES = "smartNames"
private const val UNDO = "smartUndo"
private const val AI_CACHE = "smartAi"
private const val SINCE = "smartSince"
private const val ASKED = "smartAsked"
private const val NO_ASK = "smartNoAsk"
private const val CUSTOM = "smartCustom"
private const val MERGED = "smartMerged"
private var offering = false
const val SMART_KEEP_FOLDERS_OFF = "smartResort"
const val SMART_KEEP_IN_DRAWER = "smartKeepInDrawer"

/** A proposal is on screen: kept while the process lives, so folding the phone doesn't lose it. */
private var previewing = false

/** The AI request on its way, by number: a later one, or Cancel, drops its answer. */
private var asking = 0
private var request = 0
private var aiError: String? = null

private const val NEWS_PACKAGE = "com.premiumnews.reader"

private val TITLES =
    mapOf(
        SmartCat.COMMUNICATION to R.string.smart_communication,
        SmartCat.SOCIAL to R.string.smart_social,
        SmartCat.AI to R.string.smart_ai,
        SmartCat.INTERNET to R.string.smart_internet,
        SmartCat.FINANCE to R.string.cat_finance,
        SmartCat.NEWS to R.string.smart_news,
        SmartCat.MEDIA to R.string.smart_media,
        SmartCat.PHOTOGRAPHY to R.string.smart_photo,
        SmartCat.NAVIGATION to R.string.smart_navigation,
        SmartCat.PRODUCTIVITY to R.string.smart_work,
        SmartCat.SHOPPING to R.string.cat_shopping,
        SmartCat.TRAVEL to R.string.smart_travel,
        SmartCat.HEALTH to R.string.cat_health,
        SmartCat.GAMES to R.string.smart_games,
        SmartCat.TOOLS to R.string.cat_tools,
    )

private fun VulcanActivity.json(key: String) =
    runCatching { JSONObject(store.data.getString(key, "{}")!!) }.getOrElse { JSONObject() }

private fun VulcanActivity.put(key: String, name: String, value: String) =
    store.data.edit().putString(key, json(key).put(name, value).toString()).apply()

private fun VulcanActivity.strings(key: String): Map<String, String> {
    val o = json(key)
    return o.keys().asSequence().associateWith { o.optString(it) }
}

private fun VulcanActivity.folderName(id: String) =
    json(NAMES).optString(id).ifEmpty {
        SmartCat.of(id)?.let { getString(TITLES.getValue(it)) } ?: json(CUSTOM).optString(id)
    }

/** Every category offered: the built-in ones and the user's, without those merged into another. */
private fun VulcanActivity.categories(): List<String> {
    val merged = strings(MERGED)
    return (SmartCat.entries.map { it.id } + strings(CUSTOM).keys.sorted()).filter { it !in merged }
}

/** Each shown app and its category (null: not known), without the ones the user left out. */
private fun VulcanActivity.classified(): List<Pair<App, String?>> {
    // Apps whose intent filters say what they are, for those nothing else places.
    fun role(cat: Int, vararg intents: Intent) =
        intents.flatMap { packageManager.queryIntentActivities(it, 0) }.map { it.activityInfo.packageName to cat }
    fun main(c: String) = Intent(Intent.ACTION_MAIN).addCategory(c)
    val roles =
        (role(CAT_TOOLS, main(Intent.CATEGORY_APP_CALCULATOR), main(Intent.CATEGORY_APP_FILES)) +
                role(ApplicationInfo.CATEGORY_NEWS, main(Intent.CATEGORY_APP_WEATHER)) +
                role(
                    ApplicationInfo.CATEGORY_PRODUCTIVITY,
                    main(Intent.CATEGORY_APP_CALENDAR),
                    main(Intent.CATEGORY_APP_EMAIL),
                ) +
                role(ApplicationInfo.CATEGORY_SOCIAL, main(Intent.CATEGORY_APP_MESSAGING)) +
                role(ApplicationInfo.CATEGORY_MAPS, main(Intent.CATEGORY_APP_MAPS)) +
                role(ApplicationInfo.CATEGORY_AUDIO, main(Intent.CATEGORY_APP_MUSIC)) +
                role(CAT_HEALTH, main(Intent.CATEGORY_APP_FITNESS)) +
                role(ApplicationInfo.CATEGORY_IMAGE, main(Intent.CATEGORY_APP_GALLERY)))
            .reversed()
            .toMap() // the first role listed wins
    val manual = json(MANUAL)
    val ai = json(AI_CACHE)
    val custom = strings(CUSTOM)
    val merged = strings(MERGED)
    // Hidden and Private Space apps stay out, as they do out of All apps.
    val hidden = home.repo.spaces.hidden
    return home.repo.apps.values
        .filter { home.repo.spaces.shows(it, Surface.SUGGEST, hidden) }
        .filter { manual.optString(it.key) != SMART_SKIP }
        .sortedBy { it.title.lowercase() }
        .map { a ->
            val info = a.info.applicationInfo
            @Suppress("DEPRECATION")
            val guess =
                smartCategory(
                    info.category,
                    info.flags and ApplicationInfo.FLAG_IS_GAME != 0,
                    roles[a.pkg],
                    a.pkg,
                    a.title,
                    info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                )
            val own = manual.optString(a.key).ifEmpty { null }
            // A choice of a category since deleted counts as none.
            val kept = own?.takeUnless { it.startsWith(CUSTOM_CAT) && it !in custom }
            val id =
                if (kept != null && kept in custom) kept
                else (smartCat(kept, a.pkg, guess) ?: SmartCat.of(ai.optString(a.pkg)))?.id
            a to id?.let { mergedCat(it, merged) }
        }
}

private fun VulcanActivity.on(key: String) = store.data.getBoolean(key, false)

private fun SettingsActivity.switchRow(title: Int, info: Int, on: Boolean, change: (Boolean) -> Unit) =
    Toggle(this, on).let { toggle ->
        listItem(null, getString(title), getString(info), trailing = toggle) {
                toggle.checked = !toggle.checked
                change(toggle.checked)
            }
            .apply { readAsSwitch(toggle) }
    }

/** Settings > Smart folders: options, the proposal and undoing the last one. */
fun SettingsActivity.smartFoldersPage(list: LinearLayout) {
    list.addView(
        text(getString(R.string.smart_intro), 14f, m3.onSurfaceVariant).apply {
            setPadding((32 * dp).toInt(), (8 * dp).toInt(), (32 * dp).toInt(), 0)
        },
    )
    panel(
        list,
        null,
        listOf(
            switchRow(R.string.smart_protect, R.string.smart_protect_info, !on(SMART_KEEP_FOLDERS_OFF)) {
                store.data.edit().putBoolean(SMART_KEEP_FOLDERS_OFF, !it).apply()
                refresh()
            },
            switchRow(R.string.smart_ask_new, R.string.smart_ask_new_info, !on(NO_ASK)) {
                store.data.edit().putBoolean(NO_ASK, !it).apply()
            },
            switchRow(R.string.smart_keep, R.string.smart_keep_info, on(SMART_KEEP_IN_DRAWER)) {
                store.data.edit().putBoolean(SMART_KEEP_IN_DRAWER, it).apply()
            },
        ),
    )
    fun button(label: Int, click: () -> Unit) =
        list.addView(
            tonalButton(getString(label), onClick = click).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(-1, -2).apply {
                setMargins((24 * dp).toInt(), (12 * dp).toInt(), (24 * dp).toInt(), 0)
            },
        )
    aiSection(list)
    if (json(MANUAL).length() > 0)
        panel(
            list,
            null,
            listOf(
                listItem(null, getString(R.string.smart_reset), getString(R.string.smart_reset_info)) { resetManual() },
            ),
        )
    if (!previewing) {
        button(R.string.smart_analyze) { analyzeSmart() }
        if (store.data.contains(UNDO)) button(R.string.smart_undo) { undoSmart() }
        return
    }

    val all = classified()
    val groups = store.groups()
    val foldered = groups.filter { it.type == GroupType.FOLDER }.flatMap { it.apps }.toSet()
    val offered = if (on(SMART_KEEP_FOLDERS_OFF)) all else all.filter { it.first.key !in foldered }
    val byCat = offered.groupBy { it.second }.mapValues { (_, l) -> l.map { it.first } }
    fun row(title: String, apps: List<App>, cat: String?, note: String? = null) =
        listItem(
            groupIcon(apps.map { it.key }),
            "$title · ${apps.size}",
            note ?: apps.joinToString { home.repo.label(it) },
            appIcon = true,
            summaryLines = 2,
        ) {
            editProposal(title, apps, cat)
        }
    val status =
        when {
            asking != 0 -> getString(R.string.smart_asking)
            aiError != null -> getString(R.string.smart_ai_failed, aiError)
            else -> null
        }
    status?.let {
        list.addView(
            text(it, 14f, m3.onSurfaceVariant).apply {
                setPadding((32 * dp).toInt(), (16 * dp).toInt(), (32 * dp).toInt(), 0)
            },
        )
    }
    val rows =
        categories().mapNotNull { cat ->
            val apps = byCat[cat] ?: return@mapNotNull null
            val exists = groups.any { it.type == GroupType.FOLDER && it.name == folderName(cat) }
            // A new folder needs two apps; one alone stays in the list.
            val alone = apps.size < 2 && !exists
            row(folderName(cat), apps, cat, if (alone) getString(R.string.smart_alone) else null)
        }
    if (rows.isEmpty() && byCat[null] == null)
        list.addView(
            text(getString(R.string.no_new_categories), 15f, m3.onSurfaceVariant).apply {
                gravity = Gravity.CENTER
                setPadding(0, (24 * dp).toInt(), 0, 0)
            },
        )
    if (rows.isNotEmpty()) panel(list, getString(R.string.smart_preview), rows)
    button(R.string.smart_new_category) { newCategory(null) }
    if (strings(MERGED).isNotEmpty())
        button(R.string.smart_unmerge) {
            store.data.edit().remove(MERGED).apply()
            refresh()
        }
    byCat[null]?.let { panel(list, getString(R.string.smart_unknown), listOf(row(getString(R.string.smart_unknown), it, null))) }
    if (rows.isNotEmpty())
        button(R.string.smart_apply) {
            applySmart(
                byCat.entries
                    .mapNotNull { (cat, apps) -> cat?.let { folderName(it) to apps.map { a -> a.key } } }
                    .toMap(),
            )
        }
    button(R.string.cancel) {
        previewing = false
        asking = 0
        refresh()
    }
}

/** Works out the proposal and shows it; also what "Smart sorting" on home and in the drawer starts with. */
fun SettingsActivity.analyzeSmart() {
    previewing = true
    aiError = null
    askAi(classified())
    refresh()
}

/** Forgets every category the user chose for an app, after asking; the categories themselves stay. */
private fun SettingsActivity.resetManual() =
    dialog()
        .setTitle(R.string.smart_reset)
        .setMessage(R.string.smart_reset_info)
        .setPositiveButton(R.string.smart_reset_yes) { _, _ ->
            store.data.edit().remove(MANUAL).apply()
            toast(R.string.smart_cleared)
            refresh()
        }
        .setNegativeButton(R.string.cancel, null)
        .show()

/** The apps of one proposed folder: tap one to move it elsewhere; the category itself can be changed. */
private fun SettingsActivity.editProposal(title: String, apps: List<App>, cat: String?) {
    sheet()
        .setTitle(title)
        .setItems(apps.map { home.repo.label(it) }.toTypedArray()) { _, i -> moveApp(apps[i]) }
        .apply { if (cat != null) setNeutralButton(R.string.smart_edit) { _, _ -> editCategory(cat) } }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

private fun SettingsActivity.editCategory(cat: String) {
    val own = cat.startsWith(CUSTOM_CAT)
    val actions =
        listOfNotNull(
            getString(R.string.smart_rename),
            getString(R.string.smart_merge),
            if (own) getString(R.string.smart_delete) else null,
        )
    sheet()
        .setTitle(folderName(cat))
        .setItems(actions.toTypedArray()) { _, i ->
            when (i) {
                0 -> renameCategory(cat)
                1 -> mergeCategory(cat)
                else -> {
                    val all = json(CUSTOM).apply { remove(cat) }
                    val merged = json(MERGED)
                    strings(MERGED).filter { it.value == cat }.keys.forEach { merged.remove(it) }
                    store.data.edit().putString(CUSTOM, all.toString()).putString(MERGED, merged.toString()).apply()
                    refresh()
                }
            }
        }
        .show()
}

private fun SettingsActivity.mergeCategory(cat: String) {
    val targets = categories() - cat
    sheet()
        .setTitle(getString(R.string.smart_merge_title, folderName(cat)))
        .setItems(targets.map { folderName(it) }.toTypedArray()) { _, i ->
            put(MERGED, cat, targets[i])
            refresh()
        }
        .show()
}

private fun SettingsActivity.moveApp(app: App) {
    val cats = categories()
    val labels =
        cats.map { folderName(it) } +
            getString(R.string.smart_new_category) +
            getString(R.string.smart_skip) +
            getString(R.string.smart_auto)
    sheet()
        .setTitle(home.repo.label(app))
        .setItems(labels.toTypedArray()) { _, i ->
            when (i - cats.size) {
                0 -> newCategory(app)
                1 -> put(MANUAL, app.key, SMART_SKIP)
                2 -> {
                    val all = json(MANUAL).apply { remove(app.key) }
                    store.data.edit().putString(MANUAL, all.toString()).apply()
                }
                else -> put(MANUAL, app.key, cats[i])
            }
            refresh()
        }
        .show()
}

/** Asks for a folder name; [ok] gets one no other category has. */
private fun SettingsActivity.askName(title: Int, current: String, cat: String?, ok: (String) -> Unit) {
    val field = EditText(this).apply { setText(current) }
    dialog()
        .setTitle(title)
        .setView(field)
        .setPositiveButton(R.string.ok) { _, _ ->
            val name = field.text.toString().trim()
            val taken = categories().any { it != cat && folderName(it).equals(name, ignoreCase = true) }
            if (taken) toast(R.string.group_exists) else if (name.isNotEmpty()) ok(name)
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

private fun SettingsActivity.renameCategory(cat: String) =
    askName(R.string.smart_rename, folderName(cat), cat) {
        put(NAMES, cat, it)
        refresh()
    }

/** A category of the user's own, with [app] moved into it; without one it is filled from the other folders. */
private fun SettingsActivity.newCategory(app: App?) =
    askName(R.string.smart_new_category, "", null) { name ->
        val id = CUSTOM_CAT + System.currentTimeMillis()
        put(CUSTOM, id, name)
        if (app != null) put(MANUAL, app.key, id)
        else toast(R.string.smart_new_category_hint)
        refresh()
    }

private fun SettingsActivity.applySmart(byName: Map<String, List<String>>) {
    val before = store.groups()
    val base =
        if (on(SMART_KEEP_FOLDERS_OFF)) releaseApps(before, byName.values.flatten().toSet()) else before
    val (out, made, added) = smartGroups(base, byName, on(SMART_KEEP_IN_DRAWER))
    val undo =
        JSONObject()
            .put("groups", groupsToJson(before))
            .put("order", JSONArray(store.strings("drawerOrder").toList()).toString())
    previewing = false
    asking = 0
    saveGroups(out)
    store.data.edit().putString(UNDO, undo.put("applied", groupsToJson(store.groups())).toString()).apply()
    toast(getString(R.string.smart_done, made, added))
    refresh()
}

/** Puts the folders back as they were before the last sorting; asks first when they were changed since. */
private fun SettingsActivity.undoSmart() {
    val undo = json(UNDO)
    fun restore() {
        saveGroups(dev.vulcanlauncher.model.groupsFromJson(undo.optString("groups", "[]")))
        store.data.edit().putString("drawerOrder", undo.optString("order", "[]")).remove(UNDO).apply()
        home.drawerOrNull?.invalidate()
        refresh()
    }
    if (undo.optString("applied") == groupsToJson(store.groups())) restore()
    else
        dialog()
            .setMessage(R.string.smart_undo_changed)
            .setPositiveButton(R.string.smart_undo) { _, _ -> restore() }
            .setNegativeButton(R.string.cancel, null)
            .show()
}

/** Sends the apps nothing on the phone could place, if the AI may be used; their places are cached. */
private fun SettingsActivity.askAi(all: List<Pair<App, String?>>) {
    if (asking != 0) return
    val cache = json(AI_CACHE)
    val apps =
        all.filter { it.second == null && !cache.has(it.first.pkg) }
            .map { AiApp(it.first.pkg, it.first.title) }
            .distinctBy { it.pkg }
    if (apps.isEmpty()) return
    val prefs = AiPrefs(this)
    val model = aiModelName(prefs.endpoint, prefs.model)
    val bodies = apps.chunked(AI_BATCH).map { it to aiRequest(model, it) }
    val block = aiBlock(this, prefs, bodies.first().second.toByteArray().size)
    if (block != null) {
        // Offline or not set up is a choice, not a failure: the status card says it.
        if (block != AiBlock.OFFLINE && block != AiBlock.SETUP) aiError = getString(blockText(block))
        return
    }
    val id = ++request
    asking = id
    Thread {
            var failed: String? = null
            for ((batch, body) in bodies) {
                if (asking != id) break
                val blocked = aiBlock(applicationContext, prefs, body.toByteArray().size)
                if (blocked != null) {
                    failed = getString(blockText(blocked))
                    break
                }
                val result = runCatching {
                    aiResults(aiContent(aiPost(prefs, body)) ?: error("format"), batch) ?: error("format")
                }
                val places = result.getOrNull()
                if (places == null) {
                    failed = result.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }
                    break
                }
                runOnUiThread { places.forEach { (pkg, cat) -> put(AI_CACHE, pkg, cat) } }
            }
            runOnUiThread {
                if (asking != id) return@runOnUiThread
                asking = 0
                aiError = failed
                remember(prefs, failed)
                if (!isDestroyed && page == SMART_FOLDERS) refresh()
            }
        }
        .start()
}

private fun blockText(block: AiBlock) =
    when (block) {
        AiBlock.OFFLINE -> R.string.smart_status_offline
        AiBlock.SETUP -> R.string.smart_status_setup
        AiBlock.NO_NETWORK -> R.string.smart_status_no_network
        AiBlock.METERED -> R.string.smart_status_metered
        AiBlock.LIMIT -> R.string.smart_status_limit
    }

/** The result of the last real request, for the status card. */
private fun remember(prefs: AiPrefs, error: String?) =
    prefs.p.edit().putString("lastError", error.orEmpty()).putLong("lastAt", System.currentTimeMillis()).apply()

/** Status, offline switch, connection and traffic. */
private fun SettingsActivity.aiSection(list: LinearLayout) {
    val prefs = AiPrefs(this)
    val at = prefs.p.getLong("lastAt", 0)
    val last = prefs.p.getString("lastError", "")!!
    val block = aiBlock(this, prefs)
    val (status, note, color) =
        when {
            block != null -> Triple(getString(blockText(block)), null, 0xFF9E9EA6.toInt())
            at == 0L -> Triple(getString(R.string.smart_status_unchecked), null, 0xFFE0B040.toInt())
            else ->
                Triple(
                    getString(if (last.isEmpty()) R.string.smart_status_ok else R.string.smart_status_error),
                    listOf(DateFormat.getTimeFormat(this).format(at), last).filter { it.isNotEmpty() }.joinToString(" · "),
                    if (last.isEmpty()) 0xFF5AC878.toInt() else 0xFFE06050.toInt(),
                )
        }
    val dot =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setSize((14 * dp).toInt(), (14 * dp).toInt())
        }
    val (sent, received) = prefs.used()
    val limit = if (prefs.limitKb <= 0) getString(R.string.smart_no_limit) else "${prefs.limitKb} KB"
    val rows =
        mutableListOf<View>(
            listItem(dot, status, note, onClick = null),
            switchRow(R.string.smart_offline, R.string.smart_offline_info, prefs.offline) {
                prefs.offline = it
                asking = 0
                refresh()
            },
            listItem(null, getString(R.string.smart_connection), getString(R.string.smart_connection_info)) {
                editConnection()
            },
        )
    // Offered only with Premium News installed.
    if (runCatching { packageManager.getPackageInfo(NEWS_PACKAGE, 0) }.isSuccess)
        rows += listItem(null, getString(R.string.smart_from_news), getString(R.string.smart_from_news_info)) {
            takeFromNews()
        }
    panel(list, getString(R.string.smart_ai_title), rows)
    panel(
        list,
        getString(R.string.smart_traffic),
        listOf(
            listItem(
                null,
                getString(R.string.smart_limit, limit),
                getString(R.string.smart_used, Formatter.formatShortFileSize(this, sent), Formatter.formatShortFileSize(this, received)),
            ) {
                val choices = listOf(64, 256, 1024, 0)
                sheet()
                    .setTitle(R.string.smart_traffic)
                    .setItems(choices.map { if (it == 0) getString(R.string.smart_no_limit) else "$it KB" }.toTypedArray()) {
                        _,
                        i ->
                        prefs.limitKb = choices[i]
                        refresh()
                    }
                    .show()
            },
            switchRow(R.string.smart_unmetered, R.string.smart_unmetered_info, prefs.unmeteredOnly) {
                prefs.unmeteredOnly = it
                refresh()
            },
            listItem(null, getString(R.string.smart_clear_cache), getString(R.string.smart_clear_cache_info)) {
                store.data.edit().remove(AI_CACHE).apply()
                toast(R.string.smart_cleared)
                refresh()
            },
        ),
    )
}

/** The same fields as Premium News's "Cloudflare proxy" sheet. */
private fun SettingsActivity.editConnection() {
    val prefs = AiPrefs(this)
    val box =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
        }
    fun field(hint: Int, value: String, secret: Boolean = false) =
        EditText(this).apply {
            setHint(hint)
            setSingleLine()
            inputType =
                InputType.TYPE_CLASS_TEXT or
                    if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD
                    else InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText(value)
            box.addView(this)
        }
    val endpoint = field(R.string.smart_url, prefs.endpoint)
    val token = field(R.string.smart_token, prefs.token, secret = true)
    val model = field(R.string.smart_model, prefs.model)
    box.addView(
        LinearLayout(this).apply {
            for ((name, id) in listOf("Llama 3.3" to AI_MODEL_LLAMA, "GPT-4.1" to AI_MODEL_GPT))
                addView(tonalButton(name) { model.setText(id) })
        },
    )
    val header = field(R.string.smart_header, prefs.header)
    val value = field(R.string.smart_header_value, prefs.value, secret = true)
    dialog()
        .setTitle(R.string.smart_connection)
        .setView(ScrollView(this).apply { addView(box) })
        .setPositiveButton(R.string.smart_check) { _, _ ->
            prefs.endpoint = endpoint.text.toString()
            prefs.token = token.text.toString()
            prefs.model = model.text.toString()
            prefs.header = header.text.toString()
            prefs.value = value.text.toString()
            check(prefs)
        }
        .setNegativeButton(R.string.cancel, null)
        .setNeutralButton(R.string.smart_clear) { _, _ ->
            prefs.p.edit().clear().putBoolean("offline", prefs.offline).apply()
            refresh()
        }
        .show()
}

/** One tiny real request, so "AI is available" is never a guess. */
private fun SettingsActivity.check(prefs: AiPrefs) {
    val body = aiPing(aiModelName(prefs.endpoint, prefs.model))
    val block = aiBlock(this, prefs, body.length)
    if (block != null) {
        toast(blockText(block))
        refresh()
        return
    }
    toast(R.string.smart_checking)
    Thread {
            val error = runCatching { aiContent(aiPost(prefs, body)) ?: error("format") }.exceptionOrNull()
            runOnUiThread {
                remember(prefs, error?.let { it.message ?: it.javaClass.simpleName })
                if (!isDestroyed && page == SMART_FOLDERS) refresh()
            }
        }
        .start()
}

/** Copies Premium News's connection over its signature-checked channel. */
private fun SettingsActivity.takeFromNews() {
    // Only an app signed with our key is asked, or trusted.
    if (packageManager.checkSignatures(packageName, NEWS_PACKAGE) != PackageManager.SIGNATURE_MATCH) {
        toast(R.string.smart_news_update)
        return
    }
    val got =
        runCatching { contentResolver.call(Uri.parse("content://$NEWS_PACKAGE.feed"), "ai", null, null) }.getOrNull()
    val endpoint = got?.getString("endpoint")
    if (endpoint == null) toast(R.string.smart_news_update)
    else if (endpoint.isEmpty() || got.getString("token").isNullOrEmpty()) toast(R.string.smart_news_empty)
    else {
        val prefs = AiPrefs(this)
        prefs.endpoint = endpoint
        prefs.token = got.getString("token").orEmpty()
        prefs.header = got.getString("header").orEmpty()
        prefs.value = got.getString("value").orEmpty()
        prefs.model = got.getString("model").orEmpty().ifEmpty { AI_MODEL_LLAMA }
        check(prefs)
    }
}

private const val RECENT = 3 * 86_400_000L

/** A new app of no known category: the user picks one of the folders, or none. */
private fun MainActivity.chooseFolder(app: App) {
    val names = store.groups().filter { it.type == GroupType.FOLDER }.map { it.name }.distinct()
    offering = true
    dialog()
        .setTitle(getString(R.string.smart_offer_pick, repo.label(app)))
        .setItems(names.toTypedArray()) { _, i ->
            saveGroups(
                store.groups().map {
                    if (it.type == GroupType.FOLDER && it.name == names[i]) it.copy(apps = (it.apps + app.key).distinct())
                    else it
                },
            )
        }
        .setNegativeButton(R.string.smart_offer_none, null)
        .setOnDismissListener { offering = false }
        .show()
}

/**
 * The drawer is open: offers a folder for one app installed since this was first looked at. Each app is asked about
 * once. Only what the phone already knows is used; the AI is never asked from here.
 */
fun MainActivity.offerNewAppFolder() {
    if (offering || on(NO_ASK) || !drawer.visible) return
    val since =
        store.data.getString(SINCE, null)?.toLongOrNull()
            ?: run {
                store.data.edit().putString(SINCE, System.currentTimeMillis().toString()).apply()
                return
            }
    val asked = json(ASKED)
    fun mark(a: App) = "${a.key}@${a.info.firstInstallTime}"
    val fresh = repo.apps.values.filter { it.info.firstInstallTime > since && !asked.has(mark(it)) }
    if (fresh.isEmpty()) return
    val all = classified()
    val groups = store.groups()
    val foldered = groups.filter { it.type == GroupType.FOLDER }.flatMap { it.apps }.toSet()
    for (app in fresh) {
        // Not listed: hidden, or left out of sorting by the user.
        val entry = all.firstOrNull { it.first.key == app.key } ?: continue
        if (app.key in foldered) continue
        val cat = entry.second
        val peers = all.filter { cat != null && it.second == cat && it.first.key != app.key }.map { it.first.key }.toSet()
        val offer = cat?.let { smartOffer(folderName(it), peers, groups) }
        if (offer == null) {
            // Nothing to suggest (an app nothing can place): ask where, but only about a recent install.
            if (System.currentTimeMillis() - app.info.firstInstallTime > RECENT || foldered.isEmpty()) continue
            put(ASKED, mark(app), "1")
            chooseFolder(app)
            return
        }
        put(ASKED, mark(app), "1")
        offering = true
        val name = repo.label(app)
        val message =
            if (offer.exists) getString(R.string.smart_offer_add, name, offer.folder)
            else
                getString(
                    R.string.smart_offer_new,
                    offer.folder,
                    (listOf(name) + offer.with.mapNotNull { repo.app(it) }.map { repo.label(it) }).joinToString(),
                )
        dialog()
            .setMessage(message)
            .setPositiveButton(R.string.smart_yes) { _, _ ->
                val now = store.groups()
                saveGroups(
                    if (offer.exists)
                        now.map {
                            if (it.type == GroupType.FOLDER && it.name == offer.folder)
                                it.copy(apps = (it.apps + app.key).distinct())
                            else it
                        }
                    else
                        now +
                            Group(
                                offer.folder,
                                GroupType.FOLDER,
                                listOf(app.key) + offer.with,
                                keepInDrawer = on(SMART_KEEP_IN_DRAWER),
                            ),
                )
            }
            .setNegativeButton(R.string.smart_no, null)
            .setOnDismissListener { offering = false }
            .show()
        return
    }
}
