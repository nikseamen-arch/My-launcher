package dev.vulcanlauncher.settings

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.model.App
import dev.vulcanlauncher.model.CAT_FINANCE
import dev.vulcanlauncher.model.CAT_HEALTH
import dev.vulcanlauncher.model.CAT_SHOPPING
import dev.vulcanlauncher.model.CAT_TOOLS
import dev.vulcanlauncher.model.Group
import dev.vulcanlauncher.model.GroupType
import dev.vulcanlauncher.model.SMART_SKIP
import dev.vulcanlauncher.model.SmartCat
import dev.vulcanlauncher.model.Surface
import dev.vulcanlauncher.model.groups
import dev.vulcanlauncher.model.groupsToJson
import dev.vulcanlauncher.model.releaseApps
import dev.vulcanlauncher.model.smartCat
import dev.vulcanlauncher.model.smartCategory
import dev.vulcanlauncher.model.smartGroups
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
const val SMART_KEEP_FOLDERS_OFF = "smartResort"
const val SMART_KEEP_IN_DRAWER = "smartKeepInDrawer"

/** A proposal is on screen: kept while the process lives, so folding the phone doesn't lose it. */
private var previewing = false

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

private fun SettingsActivity.json(key: String) =
    runCatching { JSONObject(store.data.getString(key, "{}")!!) }.getOrElse { JSONObject() }

private fun SettingsActivity.put(key: String, name: String, value: String) =
    store.data.edit().putString(key, json(key).put(name, value).toString()).apply()

private fun SettingsActivity.folderName(cat: SmartCat) =
    json(NAMES).optString(cat.id).ifEmpty { getString(TITLES.getValue(cat)) }

/** Each shown app and its category (null: not known), without the ones the user left out. */
private fun SettingsActivity.classified(): List<Pair<App, SmartCat?>> {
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
    // Hidden and Private Space apps stay out, as they do out of All apps.
    val hidden = home.repo.spaces.hidden
    return home.repo.apps.values
        .filter { home.repo.spaces.shows(it, Surface.SUGGEST, hidden) }
        .filter { manual.optString(it.key) != SMART_SKIP }
        .sortedBy { it.title.lowercase() }
        .map { a ->
            val ai = a.info.applicationInfo
            @Suppress("DEPRECATION")
            val guess =
                smartCategory(
                    ai.category,
                    ai.flags and ApplicationInfo.FLAG_IS_GAME != 0,
                    roles[a.pkg],
                    a.pkg,
                    a.title,
                    ai.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                )
            a to smartCat(manual.optString(a.key).ifEmpty { null }, a.pkg, guess)
        }
}

private fun SettingsActivity.on(key: String) = store.data.getBoolean(key, false)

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
            switchRow(R.string.folder_keep_in_drawer, R.string.smart_keep_info, on(SMART_KEEP_IN_DRAWER)) {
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
    if (!previewing) {
        button(R.string.smart_analyze) {
            previewing = true
            refresh()
        }
        if (store.data.contains(UNDO)) button(R.string.smart_undo) { undoSmart() }
        return
    }

    val all = classified()
    val groups = store.groups()
    val foldered = groups.filter { it.type == GroupType.FOLDER }.flatMap { it.apps }.toSet()
    val offered = if (on(SMART_KEEP_FOLDERS_OFF)) all else all.filter { it.first.key !in foldered }
    val byCat = offered.groupBy { it.second }.mapValues { (_, l) -> l.map { it.first } }
    fun row(title: String, apps: List<App>, cat: SmartCat?, note: String? = null) =
        listItem(
            groupIcon(apps.map { it.key }),
            "$title · ${apps.size}",
            note ?: apps.joinToString { home.repo.label(it) },
            appIcon = true,
            summaryLines = 2,
        ) {
            editProposal(title, apps, cat)
        }
    val rows =
        SmartCat.entries.mapNotNull { cat ->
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
        refresh()
    }
}

/** The apps of one proposed folder: tap one to move it elsewhere; the folder can be renamed. */
private fun SettingsActivity.editProposal(title: String, apps: List<App>, cat: SmartCat?) {
    sheet()
        .setTitle(title)
        .setItems(apps.map { home.repo.label(it) }.toTypedArray()) { _, i -> moveApp(apps[i]) }
        .apply { if (cat != null) setNeutralButton(R.string.smart_rename) { _, _ -> renameCategory(cat) } }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

private fun SettingsActivity.moveApp(app: App) {
    val cats = SmartCat.entries
    val labels = cats.map { folderName(it) } + getString(R.string.smart_skip) + getString(R.string.smart_auto)
    sheet()
        .setTitle(home.repo.label(app))
        .setItems(labels.toTypedArray()) { _, i ->
            if (i <= cats.size) put(MANUAL, app.key, cats.getOrNull(i)?.id ?: SMART_SKIP)
            else {
                val all = json(MANUAL).apply { remove(app.key) }
                store.data.edit().putString(MANUAL, all.toString()).apply()
            }
            refresh()
        }
        .show()
}

private fun SettingsActivity.renameCategory(cat: SmartCat) {
    val field = EditText(this).apply { setText(folderName(cat)) }
    dialog()
        .setTitle(R.string.smart_rename)
        .setView(field)
        .setPositiveButton(R.string.ok) { _, _ ->
            val name = field.text.toString().trim()
            val taken = SmartCat.entries.any { it != cat && folderName(it).equals(name, ignoreCase = true) }
            if (taken) toast(R.string.group_exists)
            else {
                put(NAMES, cat.id, name)
                refresh()
            }
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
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
