package dev.vulcanlauncher

import android.content.ComponentName
import android.content.Intent
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.vulcanlauncher.drawer.EASE
import dev.vulcanlauncher.home.WIFI_BLOCKS
import dev.vulcanlauncher.home.HAND_OFF
import dev.vulcanlauncher.home.HandOff
import dev.vulcanlauncher.home.HandOffEnd
import dev.vulcanlauncher.home.HandOffs
import dev.vulcanlauncher.home.REQ_ACTION_SHORTCUT
import dev.vulcanlauncher.home.REQ_BACKUP
import dev.vulcanlauncher.home.REQ_BACKUP_FOLDER
import dev.vulcanlauncher.home.REQ_DOC
import dev.vulcanlauncher.home.REQ_PERMISSION
import dev.vulcanlauncher.home.REQ_RESTORE
import dev.vulcanlauncher.home.backupIoWorker
import dev.vulcanlauncher.home.granted
import dev.vulcanlauncher.home.readForReviewAsync
import dev.vulcanlauncher.home.setWifiPage
import dev.vulcanlauncher.home.showImport
import dev.vulcanlauncher.home.showWifiBlock
import dev.vulcanlauncher.home.newsAvailable
import dev.vulcanlauncher.home.trafficPackage
import dev.vulcanlauncher.home.weatherInstalled
import dev.vulcanlauncher.home.wifiHidden
import dev.vulcanlauncher.home.wifiPageOn
import dev.vulcanlauncher.home.wifiPlace
import dev.vulcanlauncher.icons.SHAPES
import dev.vulcanlauncher.icons.SHAPE_NAMES
import dev.vulcanlauncher.icons.customCorners
import dev.vulcanlauncher.icons.iconPacks
import dev.vulcanlauncher.importer.ImportedBackup
import dev.vulcanlauncher.importer.MAX_BACKUP_BYTES
import dev.vulcanlauncher.importer.RESTORING_WIDGETS
import dev.vulcanlauncher.importer.SKIPPED_WIDGETS
import dev.vulcanlauncher.importer.isJsonText
import dev.vulcanlauncher.importer.readAtMost
import dev.vulcanlauncher.model.ALL_SETTINGS
import dev.vulcanlauncher.model.BADGES
import dev.vulcanlauncher.model.Choice
import dev.vulcanlauncher.model.DOCK_GROUP
import dev.vulcanlauncher.settings.slidePanelLink
import dev.vulcanlauncher.settings.slidePanelPage
import dev.vulcanlauncher.settings.SLIDE_PANEL_PAGE
import dev.vulcanlauncher.model.DRAWER
import dev.vulcanlauncher.model.DRAWER_FOLDERS
import dev.vulcanlauncher.model.FOCUS_FALLBACK
import dev.vulcanlauncher.model.FOCUS_TARGET
import dev.vulcanlauncher.model.FOLDERS
import dev.vulcanlauncher.model.GESTURES
import dev.vulcanlauncher.model.GESTURE_KEYS
import dev.vulcanlauncher.model.GROUP_TITLES
import dev.vulcanlauncher.model.GroupType
import dev.vulcanlauncher.model.HIDDEN_SETTINGS
import dev.vulcanlauncher.model.HOME
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.model.LOOK
import dev.vulcanlauncher.model.LOOKS
import dev.vulcanlauncher.model.LOOKS_BY_KEY
import dev.vulcanlauncher.model.NAMED_ROWS
import dev.vulcanlauncher.model.NIGHT_MODES
import dev.vulcanlauncher.model.NIGHT_MODE_NAMES
import dev.vulcanlauncher.model.NOW
import dev.vulcanlauncher.model.NotSavedException
import dev.vulcanlauncher.model.PAGE_KEYS
import dev.vulcanlauncher.model.ROW_TITLES
import dev.vulcanlauncher.model.Reload
import dev.vulcanlauncher.model.SEARCH_GROUP
import dev.vulcanlauncher.model.SECTIONS
import dev.vulcanlauncher.model.SMART_FOLDERS
import dev.vulcanlauncher.model.Store
import dev.vulcanlauncher.model.TABS_GROUP
import dev.vulcanlauncher.model.TRIMMED_SETTINGS
import dev.vulcanlauncher.model.WEATHER_PAGE
import dev.vulcanlauncher.model.actionName
import dev.vulcanlauncher.model.checked
import dev.vulcanlauncher.model.choiceName
import dev.vulcanlauncher.model.choiceValueName
import dev.vulcanlauncher.model.foldable
import dev.vulcanlauncher.model.groupsFromJson
import dev.vulcanlauncher.model.groupsToJson
import dev.vulcanlauncher.model.iconGlassStyle
import dev.vulcanlauncher.model.importedLayout
import dev.vulcanlauncher.model.innerScreen
import dev.vulcanlauncher.model.isDock
import dev.vulcanlauncher.model.isSchedule
import dev.vulcanlauncher.model.mergedGroups
import dev.vulcanlauncher.model.missingApps
import dev.vulcanlauncher.model.name
import dev.vulcanlauncher.model.scheduleName
import dev.vulcanlauncher.model.searchForm
import dev.vulcanlauncher.model.settingRank
import dev.vulcanlauncher.settings.COLORS
import dev.vulcanlauncher.settings.CONTRIBUTORS_PAGE
import dev.vulcanlauncher.settings.ICON_PACK_PAGE
import dev.vulcanlauncher.settings.NOW_CARD_KEYS
import dev.vulcanlauncher.settings.VisualCardItem
import dev.vulcanlauncher.settings.backupPage
import dev.vulcanlauncher.settings.badgesPage
import dev.vulcanlauncher.settings.canvasDrawable
import dev.vulcanlauncher.settings.card
import dev.vulcanlauncher.settings.chooseWallpaper
import dev.vulcanlauncher.settings.colorsLink
import dev.vulcanlauncher.settings.colorsPage
import dev.vulcanlauncher.settings.CopyNow
import dev.vulcanlauncher.settings.confirmRestoreFile
import dev.vulcanlauncher.settings.folderPicked
import dev.vulcanlauncher.settings.contributorsPage
import dev.vulcanlauncher.settings.dockAfterLaunchRow
import dev.vulcanlauncher.settings.dockBackgroundRow
import dev.vulcanlauncher.settings.dockIconsLayoutRow
import dev.vulcanlauncher.settings.drawerAnimRow
import dev.vulcanlauncher.settings.drawerFastScrollRow
import dev.vulcanlauncher.settings.drawerFrequentRow
import dev.vulcanlauncher.settings.drawerGridIconsRow
import dev.vulcanlauncher.settings.drawerSearchRow
import dev.vulcanlauncher.settings.drawerSortRow
import dev.vulcanlauncher.settings.drawerStyleOpacityRow
import dev.vulcanlauncher.settings.drawerTabsPositionRow
import dev.vulcanlauncher.settings.folderGridRow
import dev.vulcanlauncher.settings.folderIconRow
import dev.vulcanlauncher.settings.folderLabelsRow
import dev.vulcanlauncher.settings.folderWindowRow
import dev.vulcanlauncher.settings.foldersLink
import dev.vulcanlauncher.settings.foldersPage
import dev.vulcanlauncher.settings.gestureActionRow
import dev.vulcanlauncher.settings.glassRow
import dev.vulcanlauncher.settings.glassWindow
import dev.vulcanlauncher.settings.hideAppsMenu
import dev.vulcanlauncher.settings.homeClockStyleRow
import dev.vulcanlauncher.settings.homeFirstRow
import dev.vulcanlauncher.settings.homeGridPaddingRow
import dev.vulcanlauncher.settings.homeIconsLabelsRow
import dev.vulcanlauncher.settings.homeIndicatorRow
import dev.vulcanlauncher.settings.homeOrientationRow
import dev.vulcanlauncher.settings.homeStatusBarRow
import dev.vulcanlauncher.settings.homeTransitionRow
import dev.vulcanlauncher.settings.homeWallpaperScrollRow
import dev.vulcanlauncher.settings.homeWidgetFrameRow
import dev.vulcanlauncher.settings.iconPackPage
import dev.vulcanlauncher.settings.lookAppAnimRow
import dev.vulcanlauncher.settings.lookIconPackRow
import dev.vulcanlauncher.settings.lookIconShapeRow
import dev.vulcanlauncher.settings.lookNightModeRow
import dev.vulcanlauncher.settings.lookWiggleRow
import dev.vulcanlauncher.settings.NEWS_SETTINGS
import dev.vulcanlauncher.settings.nowPage
import dev.vulcanlauncher.settings.pageArrow
import dev.vulcanlauncher.settings.pickTheme
import dev.vulcanlauncher.settings.popupItemsRow
import dev.vulcanlauncher.settings.popupStyleRow
import dev.vulcanlauncher.settings.searchEngineRow
import dev.vulcanlauncher.settings.sheetToggle
import dev.vulcanlauncher.settings.analyzeSmart
import dev.vulcanlauncher.settings.smartFoldersPage
import dev.vulcanlauncher.settings.tabsLink
import dev.vulcanlauncher.settings.tabsPage
import dev.vulcanlauncher.settings.themeNames
import dev.vulcanlauncher.settings.themesLink
import dev.vulcanlauncher.settings.themesPage
import dev.vulcanlauncher.settings.visualCardGrid
import dev.vulcanlauncher.settings.weatherPage
import dev.vulcanlauncher.ui.CardPlace
import dev.vulcanlauncher.ui.Toggle
import dev.vulcanlauncher.ui.glass
import dev.vulcanlauncher.ui.housing
import dev.vulcanlauncher.ui.iconButton
import dev.vulcanlauncher.ui.legend
import dev.vulcanlauncher.ui.listItem
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.readAsSwitch
import dev.vulcanlauncher.ui.showSampleCard
import dev.vulcanlauncher.ui.symbol
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tonalButton
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

// Settings: a screen of its own (SettingsActivity), as Launcher3's: categories, then one page per category. Picking a
// value opens a dialog; a change only marks home stale, and home is built again once, when it shows
// (MainActivity.onStart).

private val CATEGORY_INFO =
    mapOf(
        HOME to ("home" to R.string.cat_home),
        DOCK_GROUP to ("dock" to R.string.cat_dock),
        DRAWER to ("apps" to R.string.cat_drawer),
        FOLDERS to ("folder" to R.string.cat_folders),
        LOOK to ("palette" to R.string.cat_look),
        BADGES to ("badge" to R.string.cat_badges),
        GESTURES to ("gesture" to R.string.cat_gestures),
        NOW to ("sun" to R.string.cat_now),
        SEARCH_GROUP to ("search" to R.string.cat_search),
    )

/** The categories of the first panel on the settings home; the others are in the second. */
private val SCREEN_GROUPS = setOf(HOME, DOCK_GROUP, DRAWER, FOLDERS, NOW)

// Launcher pages under settings home, beside the categories.
const val BACKUP = "Backup"
const val PERMISSIONS = "Permissions"
const val THEMES = "Themes"

/** Colors sits under Look & feel and Dock under Home screen, as in Nova; Tabs and Folders under App drawer. */
private val PARENT =
    mapOf(
        COLORS to LOOK,
        THEMES to LOOK,
        ICON_PACK_PAGE to LOOK,
        TABS_GROUP to DRAWER,
        DRAWER_FOLDERS to DRAWER,
        SLIDE_PANEL_PAGE to DOCK_GROUP,
    )

private fun depth(page: String) =
    when (page) {
        "" -> 0
        in PARENT -> 2
        else -> 1
    }

/** Where each settings page was scrolled when it was left for a deeper one, so back returns to the same spot. */
private val leftAt = mutableMapOf<String, Int>()

/**
 * Opens settings at [page] ("" for settings home), scrolled to the setting [focus] when given, and on the backup
 * [opened] from another app (named so) when given.
 */
fun MainActivity.showSettings(
    page: String = "",
    focus: String? = null,
    opened: String? = null,
    openedFile: String? = null,
    wallpaper: Boolean = false,
    sort: Boolean = false,
) {
    // Its own task, as in Nova and Lawnchair: in home's task the Home gesture animated home away with it (#100).
    // Cleared each time so it opens on [page], not where it was left.
    startActivity(
        Intent(this, SettingsActivity::class.java)
            .putExtra("page", page)
            .putExtra("wallpaper", wallpaper)
            .putExtra("sort", sort)
            .putExtra("focus", focus)
            .putExtra("opened", opened)
            .putExtra("openedFile", openedFile)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )
}

class SettingsActivity : VulcanActivity() {
    // ponytail: reads the launcher's live state (apps, drawer, widgets) from the activity under it. Brought back alone
    // after the process died, settings just closes (onCreate); a store-backed app model would let it stand alone.
    override val home
        get() = checkNotNull(MainActivity.running?.get())

    /** The page showing ("" for settings home), its panel and its scroll. */
    var page: String? = null
    var slideProfile: Boolean? = null
    var panel: View? = null
    var scroll: ScrollView? = null
    /** Holds the page panels, inside the system bars. */
    lateinit var pages: android.widget.FrameLayout
    private var leavingForChild = false
    private var userLeft = false
    internal var pendingBackup: Pair<String, String>? = null
    private var activeIo = 0

    /** Settings must survive Home/Recents while a confirmed asynchronous restore is running. */
    internal fun beginIo() {
        activeIo++
    }

    internal fun endIo() {
        activeIo = (activeIo - 1).coerceAtLeast(0)
    }

    /** The backup being made by hand, or how the last one went. */
    internal val copyNow = CopyNow()

    /** Something the search in Settings finds: a setting, a row of a page or a page ([buildSearchIndex]). */
    internal data class SearchEntry(
        val title: String,
        val subtitle: String,
        val titleNorm: String,
        val haystackNorm: String,
        val open: (View) -> Unit,
    )

    /** Settings' open hand-off (a file or folder picker), kept across a rotation; without home, Settings closes. */
    private var handOff: String? = null
    override val handOffs = HandOffs(read = { handOff }, write = { handOff = it }, ended = ::handedBack)

    override fun onCreate(state: android.os.Bundle?) {
        super.onCreate(state)
        handOff = state?.getString(HAND_OFF)
        val h = MainActivity.running?.get()
        if (h == null || h.isDestroyed) {
            finish()
            return
        }
        if (state == null) leftAt.clear()
        store = h.store
        looks = h.looks
        applyOrientation()
        recolor()
        // The system bars and the keyboard pad the pages; the window's surface colour runs on under them. Dialogs dim
        // the whole window (root), bars included.
        pages = android.widget.FrameLayout(this).apply { fitsSystemWindows = true }
        root = android.widget.FrameLayout(this).apply { addView(pages) }
        setContentView(root)
        bars()
        glassWindow()
        showPage(
            state?.getString("page") ?: intent.getStringExtra("page").orEmpty(),
            state?.getInt("scroll") ?: 0,
            restoring = state != null,
            focus = if (state == null) intent.getStringExtra("focus") else null,
        )
        val openedName = if (state == null) intent.getStringExtra("opened") else state.getString("openedName")
        val openedFile = if (state == null) intent.getStringExtra("openedFile") else state.getString("openedFile")
        if (openedName != null && openedFile != null) openBackup(openedName, openedFile)
        if (state == null && intent.getBooleanExtra("wallpaper", false)) chooseWallpaper()
        if (state == null && intent.getBooleanExtra("sort", false)) analyzeSmart()
    }

    /**
     * A setting changed: home is built again when it shows unless [reload] says it reads the setting when used, and
     * this page now, in the new colours and where it was.
     */
    fun changed(reload: Reload = Reload.REBUILD) {
        val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed } ?: return finish()
        if (reload == Reload.REBUILD) h.stale = true
        applyOrientation()
        recolor()
        bars()
        glassWindow()
        refresh()
    }

    fun refresh() = page?.let { showPage(it, scroll?.scrollY ?: 0, restoring = true) }

    override fun onResume() {
        super.onResume()
        leavingForChild = false
        userLeft = false
        val h = MainActivity.running?.get()
        if (h == null || h.isDestroyed) {
            finish()
            return
        }
        // A fold while settings were up: show and change the settings of the screen now in use.
        h.looks.inner = innerScreen(this, h.looks)
        // Back from the Android page that grants one, or from installing an app with settings here: show the new state. (Not on the first resume: it was just built.)
        val searching = panel?.findViewWithTag<EditText>("settingsSearch")?.visibility == View.VISIBLE
        if ((page == PERMISSIONS || page == BADGES || page == NOW || (page == "" && !searching)) && panel?.isAttachedToWindow == true)
            refresh()
    }

    override fun startActivity(intent: Intent?, options: android.os.Bundle?) {
        leavingForChild = true
        try {
            super.startActivity(intent, options)
        } catch (t: Throwable) {
            leavingForChild = false
            throw t
        }
    }

    @Deprecated("Plain Activity result API is fine without androidx")
    override fun startActivityForResult(intent: Intent?, requestCode: Int, options: android.os.Bundle?) {
        leavingForChild = true
        try {
            super.startActivityForResult(intent, requestCode, options)
        } catch (t: Throwable) {
            leavingForChild = false
            throw t
        }
    }

    /** Marks an outgoing runtime permission request so full-screen OEM permission sheets don't finish Settings. */
    internal fun requestPermissionsSafely(permissions: Array<String>, requestCode: Int) {
        leavingForChild = true
        try {
            requestPermissions(permissions, requestCode)
        } catch (t: Throwable) {
            leavingForChild = false
            throw t
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!leavingForChild) userLeft = true
    }

    override fun onStop() {
        super.onStop()
        // Settings is excluded from Recents: when the user leaves via Home/Recents instead of opening a picker or
        // system sub-screen, finish it so its ViewRootImpl and view tree aren't retained alongside MainActivity.
        // Keep Settings alive if a dialog/sheet (ColorEditor, GroupEditor, StyleLink) is open so brief switches
        // (e.g. copying a hex color or style link) don't discard unsaved edits.
        if (userLeft && !leavingForChild && !isChangingConfigurations && dialogs.isEmpty() && activeIo == 0) finish()
    }

    override fun onSaveInstanceState(out: android.os.Bundle) {
        super.onSaveInstanceState(out)
        out.putString(HAND_OFF, handOff)
        page?.let {
            out.putString("page", it)
            out.putInt("scroll", scroll?.scrollY ?: 0)
        }
        pendingBackup?.let { (name, file) ->
            out.putString("openedName", name)
            out.putString("openedFile", file)
        }
    }

    override fun handleBack() {
        (panel?.tag as? Runnable)?.run() ?: finish()
    }

    /**
     * A permission a setting needs was refused. Once Android stops asking (after the second refusal), the request
     * returns at once with nothing shown, so the switch looked dead: offer Vulcan's App info, where it can be allowed.
     */
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val perm = permissions.firstOrNull() ?: return
        if (
            grantResults.firstOrNull() != android.content.pm.PackageManager.PERMISSION_DENIED ||
                shouldShowRequestPermissionRationale(perm)
        )
            return
        dialog()
            .setMessage(R.string.permission_blocked)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.app_info) { _, _ ->
                runCatching {
                    startActivity(
                        Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", packageName, null),
                        ),
                    )
                }
            }
            .show()
    }

    /**
     * After a restore, an import, a reset or manual restart: home starts again from what was stored, and settings
     * closes. [clearIconCache] also wipes the disk and RAM icon caches so any OEM theme engine refreshes cleanly
     * (#270).
     */
    fun restartHome(clearIconCache: Boolean = false) {
        MainActivity.running
            ?.get()
            ?.takeUnless { it.isDestroyed }
            ?.let {
                if (clearIconCache) it.repo.clearDiskIcons()
                it.recreate()
            }
        finish()
    }

    @Deprecated("Plain Activity result API is fine without androidx")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (MainActivity.running?.get()?.takeUnless { it.isDestroyed } == null) return finish()
        handOffs.result(requestCode, resultCode == RESULT_OK, data)
    }

    /** Every way one of Settings' hand-offs ends, once each. */
    private fun handedBack(handOff: HandOff, end: HandOffEnd, data: Intent?) {
        if (handOff.code == REQ_ACTION_SHORTCUT) return shortcutMade(end == HandOffEnd.DELIVERED, data, end)
        if (end == HandOffEnd.FAILED) return toast(R.string.no_app_handles)
        val uri = data?.data?.takeIf { end == HandOffEnd.DELIVERED } ?: return
        val h = home
        when (handOff.code) {
            REQ_BACKUP -> runCatching {
                    val bytes = store.export(h.repo.apps.values.toList()).toByteArray()
                    val out =
                        contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("Could not open file")
                    out.use { it.write(bytes) }
                    // A provider that took the write and kept nothing leaves a file no restore can read (#167). Its
                    // size is -1 when the provider can't say; only a known 0 counts.
                    val size = runCatching { contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } }
                    if (size.getOrNull() == 0L) throw java.io.IOException(getString(R.string.backup_empty))
                }
                    .onSuccess { toast(R.string.backup_saved) }
                    .onFailure { toast(R.string.backup_failed, it.message) }
            REQ_RESTORE -> confirmRestoreFile(uri)
            REQ_BACKUP_FOLDER -> folderPicked(uri)
            // The same review (and widget) steps as the first run, over home: settings closes onto them.
            REQ_DOC -> {
                beginIo()
                h.readForReviewAsync(uri) { picked ->
                    endIo()
                    if (picked != null && !isFinishing && !isDestroyed) {
                        h.showImport(picked)
                        finish()
                    }
                }
            }
        }
    }
}

/** [focus]: a setting's key or a row's name (from a search); the page opens with that row centred and briefly highlighted. */
fun SettingsActivity.showPage(page: String, scroll: Int = 0, restoring: Boolean = false, focus: String? = null) {
    // Page to page, the old page stays until the new one covers it.
    val old = panel
    val backward = old != null && !restoring && depth(page) < depth(this.page!!)
    val samePage = old != null && page == this.page
    if (old != null && !restoring && !backward && !samePage) this.scroll?.let { leftAt[this.page!!] = it.scrollY }
    val list =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, (16 * dp).toInt())
        }
    var search: ((String) -> Unit)? = null
    if (page == SLIDE_PANEL_PAGE && this.page != page) slideProfile = looks.inner
    when (page) {
        "" -> search = settingsHome(list)
        BADGES -> badgesPage(list)
        NOW -> nowPage(list)
        COLORS -> colorsPage(list, restoring)
        THEMES -> themesPage(list)
        ICON_PACK_PAGE -> iconPackPage(list)
        BACKUP -> backupPage(list)
        PERMISSIONS -> permissionsPage(list)
        TABS_GROUP -> tabsPage(list)
        DRAWER_FOLDERS -> foldersPage(list)
        SMART_FOLDERS -> smartFoldersPage(list)
        WEATHER_PAGE -> weatherPage(list)
        SLIDE_PANEL_PAGE -> slidePanelPage(list)
        CONTRIBUTORS_PAGE -> contributorsPage(list)
        else -> settingsCategory(page, list)
    }
    // The front page's two columns need more room than a list does.
    val maxW = ((if (page == "" && twoColumns()) 900 else 640) * dp).roundToInt()
    val container =
        object : android.widget.FrameLayout(this) {
                override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                    val mode = MeasureSpec.getMode(widthMeasureSpec)
                    val w = MeasureSpec.getSize(widthMeasureSpec)
                    val clamped =
                        if (mode != MeasureSpec.UNSPECIFIED && w > maxW) MeasureSpec.makeMeasureSpec(maxW, mode)
                        else widthMeasureSpec
                    super.onMeasure(clamped, heightMeasureSpec)
                }
            }
            .apply { addView(list, android.widget.FrameLayout.LayoutParams(-1, -2)) }
    val scrollView =
        ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(container, android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL))
        }
    val title =
        text(
                getString(
                    when (page) {
                        "" -> R.string.settings
                        COLORS -> R.string.custom_colors
                        THEMES -> R.string.themes_title
                        ICON_PACK_PAGE -> R.string.set_iconPack
                        BACKUP -> R.string.backup_restore
                        PERMISSIONS -> R.string.permissions
                        CONTRIBUTORS_PAGE -> R.string.contributors
                        SMART_FOLDERS -> R.string.smart_title
                        WEATHER_PAGE -> R.string.weather_title
                        SLIDE_PANEL_PAGE -> R.string.slide_title
                        else -> GROUP_TITLES.getValue(page)
                    },
                ),
                22f,
            )
            .apply {
                setPaddingRelative((8 * dp).toInt(), 0, 0, 0)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
    // Settings home, as One UI: a search button in the bar turns the title into the search field.
    val field = search?.let { onQuery ->
        EditText(this).apply {
            tag = "settingsSearch"
            visibility = View.GONE
            hint = getString(R.string.settings_search)
            setSingleLine()
            textSize = 18f
            setTextColor(m3.onSurface)
            setHintTextColor(m3.onSurfaceVariant)
            background = null
            setPaddingRelative((8 * dp).toInt(), 0, 0, 0)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            addTextChangedListener(
                object : TextWatcher {
                    override fun afterTextChanged(s: Editable?) {
                        onQuery(s.toString())
                        scrollView.scrollTo(0, 0)
                    }

                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                },
            )
        }
    }
    val ime = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
    val searchButton = field?.let { f ->
        iconButton("search", getString(R.string.settings_search), m3.onSurface) { v ->
            v.visibility = View.GONE
            title.visibility = View.GONE
            f.visibility = View.VISIBLE
            f.requestFocus()
            ime.showSoftInput(f, 0)
        }
    }
    // Back closes an open search before it leaves the page.
    val back = Runnable {
        if (field?.visibility == View.VISIBLE) {
            ime.hideSoftInputFromWindow(field.windowToken, 0)
            field.setText("")
            field.visibility = View.GONE
            title.visibility = View.VISIBLE
            searchButton?.visibility = View.VISIBLE
        } else if (page == "") finish() else PARENT[page].orEmpty().let { showPage(it, leftAt[it] ?: 0) }
    }
    val panel =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // With Glass the window's blurred wallpaper is the page.
            if (home.glass() == null) setBackgroundColor(m3.surface)
            isClickable = true
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = (64 * dp).toInt() // not a fixed height: a large font scale would cut the title off
                    setPadding((4 * dp).toInt(), 0, (4 * dp).toInt(), 0)
                    addView(iconButton("back", getString(R.string.back), m3.onSurface) { back.run() })
                    addView(title, LinearLayout.LayoutParams(0, -2, 1f))
                    field?.let { addView(it, LinearLayout.LayoutParams(0, -1, 1f)) }
                    searchButton?.let { addView(it) }
                },
                LinearLayout.LayoutParams(-1, -2),
            )
            addView(scrollView, LinearLayout.LayoutParams(-1, 0, 1f))
            tag = back
        }
    // Drop any previous pages still fading out so rapid navigation never leaks view trees in pages.
    for (i in pages.childCount - 1 downTo 0) {
        val child = pages.getChildAt(i)
        if (child !== old) {
            child.animate().cancel()
            pages.removeViewAt(i)
        }
    }
    old?.animate()?.cancel()
    // Back: the parent page goes under the current one, which slides away to uncover it.
    pages.addView(panel, if (old == null) 0 else pages.indexOfChild(old) + if (backward) 0 else 1)
    this.panel = panel
    this.page = page
    this.scroll = scrollView
    // Before the first frame, not after it (post): drawn once at the top, a rebuilt page flashed other rows.
    if (scroll > 0 || focus != null)
        scrollView.viewTreeObserver.addOnPreDrawListener(
            object : android.view.ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    scrollView.viewTreeObserver.removeOnPreDrawListener(this)
                    val target = focus?.let { FOCUS_TARGET[it] ?: it }
                    val row = target?.let {
                        list.findViewWithTag<View>(it)
                            ?: FOCUS_FALLBACK[it]?.let { up -> list.findViewWithTag<View>(up) }
                            ?: rowTitled(list, it)
                    }
                    if (row == null) scrollView.scrollTo(0, scroll)
                    else {
                        val r = android.graphics.Rect().also(row::getDrawingRect)
                        list.offsetDescendantRectToMyCoords(row, r)
                        scrollView.scrollTo(0, r.centerY() - scrollView.height / 2)
                        // As Android's settings: the found row lights up, then fades.
                        row.background?.setHotspot(row.width / 2f, row.height / 2f)
                        row.isPressed = true
                        row.postDelayed({ row.isPressed = false }, 700)
                    }
                    return true
                }
            },
        )
    // Pages slide; Android's "Remove animations" turns this off along with the system's own transitions.
    // From the end side, mirrored in a right-to-left language.
    val shift = 32 * dp * if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) -1 else 1
    when {
        // The first page comes with the screen, in the system's own animation.
        old == null -> {}
        // A setting changed, or the page is refreshed: at once.
        // A see-through page over another would show both.
        restoring || samePage || home.glass() != null -> pages.removeView(old)
        // The parent stays put under it.
        backward -> {
            old.animate()
                .alpha(0f)
                .translationX(shift)
                .setDuration(150)
                .setInterpolator(EASE)
                .withEndAction { pages.removeView(old) }
                .start()
        }
        else -> {
            panel.alpha = 0f
            panel.translationX = shift
            panel
                .animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(150)
                .setInterpolator(EASE)
                .withEndAction { pages.removeView(old) }
                .start()
        }
    }
}

/** The row of [list] with the name [title], for rows that are no setting of [LOOKS] and have no tag. */
private fun rowTitled(list: LinearLayout, title: String): View? {
    fun find(v: View): View? =
        when (v) {
            is android.widget.TextView -> v.takeIf { it.text.toString() == title }
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
            else -> null
        }
    val found = find(list) ?: return null
    return generateSequence(found) { it.parent as? View }.takeWhile { it !== list }.firstOrNull { it.isClickable }
        ?: found
}

private fun SettingsActivity.twoColumns() = home.store.inner && resources.configuration.screenWidthDp >= 600

/** Builds the settings home into [page]; returns the search: given a query, its matches replace the page. */
private fun SettingsActivity.settingsHome(page: LinearLayout): (String) -> Unit {
    val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    page.addView(results)
    page.addView(list)
    // Anew for each visit: a switch turned on another page changes what there is to find.
    val index by lazy(LazyThreadSafetyMode.NONE) { buildSearchIndex() }
    val search = { q: String ->
        results.removeAllViews()
        list.visibility = if (q.isBlank()) View.VISIBLE else View.GONE
        if (q.isNotBlank()) {
            val query = searchForm(q)
            val hits =
                index
                    .mapNotNull { entry ->
                        settingRank(entry.titleNorm, entry.haystackNorm, query)?.let { entry to it }
                    }
                    .sortedByDescending { it.second }
                    .map { it.first }
            if (hits.isEmpty())
                results.addView(
                    text(getString(R.string.settings_no_match), 15f, m3.onSurfaceVariant).apply {
                        gravity = Gravity.CENTER
                        setPadding(0, (32 * dp).toInt(), 0, 0)
                    },
                )
            else
                panel(
                    results,
                    null,
                    hits.map { entry ->
                        listItem(null, entry.title, entry.subtitle) { v ->
                            getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                                .hideSoftInputFromWindow(v.windowToken, 0)
                            entry.open(v)
                        }
                    },
                )
        }
    }
    fun category(name: String) =
        CATEGORY_INFO.getValue(name).let { (icon, info) ->
            listItem(
                symbol(icon, m3.onPrimaryContainer),
                getString(GROUP_TITLES.getValue(name)),
                getString(info),
                tonalIcon = true,
            ) {
                showPage(name)
            }
        }
    // The unfolded screen of a foldable: the name on top, then the two panels side by side.
    val wide = twoColumns()
    val (first, second) =
        if (!wide) list to list
        else {
            list.addView(nameplate())
            val columns = List(2) { LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } }
            list.addView(
                LinearLayout(this).apply { columns.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) } },
            )
            columns[0] to columns[1]
        }
    val smart =
        listItem(
            symbol("sparkle", m3.onPrimaryContainer),
            getString(R.string.smart_title),
            getString(R.string.smart_info),
            tonalIcon = true,
        ) {
            showPage(SMART_FOLDERS)
        }
    // Only with the clock app, which is where the weather comes from.
    val weather =
        if (!weatherInstalled()) emptyList()
        else
            listOf(
                listItem(
                    symbol("sparkle", m3.onPrimaryContainer),
                    getString(R.string.weather_title),
                    getString(R.string.weather_info),
                    tonalIcon = true,
                ) {
                    showPage(WEATHER_PAGE)
                },
            )
    panel(
        first,
        getString(R.string.panel_screens),
        listOf(HOME, DOCK_GROUP, DRAWER, FOLDERS).map(::category) + smart + weather + category(NOW),
    )
    panel(first, getString(R.string.panel_controls), listOf(LOOK, GESTURES, SEARCH_GROUP, BADGES).map(::category))
    panel(
        second,
        getString(R.string.panel_launcher),
        listOf(
            listItem(
                symbol("globe", m3.onPrimaryContainer),
                getString(R.string.language),
                L10n.currentLanguageTag(this)?.let(L10n::nativeLanguageName) ?: getString(R.string.language_system),
                tonalIcon = true,
            ) {
                pickLanguage()
            },
            listItem(
                symbol("archive", m3.onPrimaryContainer),
                getString(R.string.backup_restore),
                getString(R.string.backup_restore_info),
                tonalIcon = true,
            ) {
                showPage(BACKUP)
            },
            listItem(
                symbol("shield", m3.onPrimaryContainer),
                getString(R.string.permissions),
                getString(R.string.permissions_info),
                tonalIcon = true,
            ) {
                showPage(PERMISSIONS)
            },
            listItem(
                symbol("home", m3.onPrimaryContainer),
                getString(R.string.default_home),
                getString(
                    if (runCatching { home.launcherApps.hasShortcutHostPermission() }.getOrDefault(false))
                        R.string.default_home_is
                    else R.string.default_home_info,
                ),
                tonalIcon = true,
            ) {
                runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                    .onFailure { toast(R.string.no_app_handles) }
            },
            Toggle(this, allSettings).let { toggle ->
                listItem(
                        symbol("show", m3.onPrimaryContainer),
                        getString(R.string.show_all_settings),
                        getString(R.string.show_all_settings_info),
                        trailing = toggle,
                        tonalIcon = true,
                    ) {
                        toggle.checked = !toggle.checked
                        home.store.edit { data.putBoolean(ALL_SETTINGS, toggle.checked) }
                    }
                    .apply { readAsSwitch(toggle) }
            },
        ),
    )
    // Name and version close the page: the settings themselves come first.
    if (!wide) list.addView(nameplate())
    return search
}

private fun SettingsActivity.showAboutDialog() {
    dialog()
        .setTitle(R.string.app_name)
        .setIcon(R.mipmap.ic_launcher)
        .setMessage(R.string.about_text)
        .setNeutralButton(R.string.copy_diagnostics) { _, _ ->
            val text = CrashLog.deviceDiagnostics(this)
            getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("My Launcher diagnostics", text))
            if (android.os.Build.VERSION.SDK_INT < 33) toast(R.string.copied)
        }
        // Also draws every icon afresh, for a phone theme that changed them unseen.
        .setNegativeButton(R.string.restart) { _, _ -> restartHome(clearIconCache = true) }
        .setPositiveButton(R.string.ok, null)
        .show()
}

/** What is on the pages of Settings now, by the names it has there; rows before the settings inside them. */
private fun SettingsActivity.buildSearchIndex(): List<SettingsActivity.SearchEntry> {
    val out = ArrayList<SettingsActivity.SearchEntry>()
    val named = HashSet<Pair<String, String>>()
    fun addEntry(title: String, subtitle: String, extraKeywords: String = "", open: (View) -> Unit) {
        if (!named.add(title to subtitle)) return
        val hay = searchForm("$title $subtitle $extraKeywords")
        out += SettingsActivity.SearchEntry(title, subtitle, searchForm(title), hay, open)
    }
    val launcher = getString(R.string.panel_launcher)
    fun groupTitle(group: String) = getString(GROUP_TITLES.getValue(group))
    val drawerTitle = groupTitle(DRAWER)
    val lookTitle = groupTitle(LOOK)
    // The pages.
    for ((group, about) in CATEGORY_INFO) {
        val under = getString(if (group in SCREEN_GROUPS) R.string.panel_screens else R.string.panel_controls)
        addEntry(groupTitle(group), under, getString(about.second)) { showPage(group) }
    }

    /** The rows of a [page] that aren't settings of [LOOKS], each by its name and what is said under it. */
    fun rows(page: String, title: Int, vararg rows: Pair<Int, Int>) {
        for ((name, info) in rows)
            addEntry(getString(name), getString(title), if (info != 0) getString(info) else "") {
                showPage(page, focus = getString(name))
            }
    }
    /** What [c] can be set to, by name; "on" and "off" would find every switch. */
    fun options(c: Choice) =
        if (c.values.size == 2 && "on" in c.values && "off" in c.values) ""
        else c.names.filter { it != 0 }.joinToString(" ") { getString(it) }
    // Rows that hold several settings, by the name on the row.
    val glass = chosenGlass() != null
    val rowOf = HashMap<String, String>() // setting to its row's name
    val fixedRows = HashSet<String>()
    for ((group, token) in NAMED_ROWS) {
        if (!offered(token) || token in HIDDEN_SETTINGS) continue
        val members = token.split('+').mapNotNull { LOOKS_BY_KEY[it] }.filter(::shows)
        if (members.isEmpty() && "iconPack" !in token) continue
        val name = if (glass && "drawerStyle" in token) R.string.set_drawerStyle else ROW_TITLES.getValue(token)
        val title = getString(name)
        if ('+' in token) token.split('+').forEach { rowOf[it] = title } else fixedRows += token
        val own = if ("glassTheme" in token) getString(R.string.glass_own_title) else ""
        // A setting with no entry of its own below, as the row bears its name, is found by its options here.
        val choices =
            members.filter { '+' !in token || getString(it.title) == title }.joinToString(" ") { options(it) }
        addEntry(title, groupTitle(group), "$own $choices") { showPage(group, focus = token) }
    }
    // The settings themselves, also those inside such a row.
    val iconPack = Choice(LOOK, "iconPack", R.string.set_iconPack, "", listOf(""))
    val newsShown = home.newsAvailable() && looks.str("nowPage") == "news"
    for (c in listOf(iconPack) + LOOKS) {
        if (c.group !in GROUP_TITLES || !shows(c) || c.key in fixedRows) continue
        if (c.key == "foldLayout" && !foldable(this)) continue
        // Hidden on the page: the glass theme sets both, and the news page has no cards.
        if (glass && c.key in listOf("drawerAlpha", "drawerTheme")) continue
        if (c.key in NOW_CARD_KEYS || !newsShown && c.key in NEWS_SETTINGS) continue
        val title = getString(c.title)
        val row = rowOf[c.key]
        if (row == title) continue
        val info = if (c.info != 0) getString(c.info) else ""
        addEntry(title, listOfNotNull(groupTitle(c.group), row).joinToString(" · "), "$info ${options(c)}") {
            showPage(c.group, focus = c.key)
        }
    }
    addEntry(getString(R.string.smart_title), getString(R.string.panel_screens), getString(R.string.smart_info)) {
        showPage(SMART_FOLDERS)
    }
    rows(
        SMART_FOLDERS,
        R.string.smart_title,
        R.string.smart_protect to R.string.smart_protect_info,
        R.string.smart_ask_new to R.string.smart_ask_new_info,
        R.string.smart_keep to R.string.smart_keep_info,
        R.string.smart_analyze to 0,
        R.string.smart_offline to R.string.smart_offline_info,
        R.string.smart_connection to R.string.smart_connection_info,
        R.string.smart_traffic to 0,
        R.string.smart_unmetered to R.string.smart_unmetered_info,
        R.string.smart_clear_cache to R.string.smart_clear_cache_info,
    )
    if (weatherInstalled()) {
        addEntry(
            getString(R.string.weather_title),
            getString(R.string.panel_screens),
            getString(R.string.weather_info),
        ) {
            showPage(WEATHER_PAGE)
        }
        rows(
            WEATHER_PAGE,
            R.string.weather_title,
            R.string.weather_on to R.string.weather_on_info,
            R.string.weather_when to 0,
            R.string.weather_mode to 0,
            R.string.weather_intensity to 0,
            R.string.weather_time to 0,
            R.string.weather_effects to 0,
            R.string.weather_grade to R.string.weather_grade_info,
            R.string.weather_light to R.string.weather_light_info,
            R.string.weather_eco to R.string.weather_eco_info,
            R.string.weather_picture to R.string.weather_draw,
            R.string.weather_try to 0,
        )
    }
    if (home.newsAvailable() && looks.str("nowPage") != "off")
        rows(NOW, R.string.side_pages, R.string.now_content to R.string.now_content_info)
    if (home.trafficPackage() != null) {
        rows(NOW, R.string.side_pages, R.string.wifi_title to 0, R.string.wifi_place to R.string.wifi_place_info)
        if (home.wifiPageOn)
            rows(
                NOW,
                R.string.side_pages,
                R.string.wifi_block_limit to R.string.wifi_title,
                R.string.wifi_block_apps to R.string.wifi_title,
                R.string.wifi_block_week to R.string.wifi_title,
            )
    }
    // Always index English "language" so a user who accidentally switched locales can find Language immediately.
    addEntry(getString(R.string.language), launcher, "language locale") { pickLanguage() }
    addEntry(
        getString(R.string.backup_restore),
        launcher,
        "${getString(R.string.backup_restore_info)} ${getString(R.string.import_launcher_backup)} backup import export restore",
    ) {
        showPage(BACKUP)
    }
    rows(BACKUP, R.string.backup_restore, R.string.backup_switch to 0)
    if (store.autoBackupsOn) rows(BACKUP, R.string.backup_restore, R.string.backup_how_often to 0)
    rows(
        BACKUP,
        R.string.backup_restore,
        R.string.backup_now to 0,
        R.string.backup_folder_mine to R.string.backup_folder_off_note,
        R.string.backup_to_file to R.string.backup_save_summary,
        R.string.restore_from_file to R.string.backup_restore_file_summary,
        R.string.backup_style_links to 0,
        R.string.import_launcher_backup to 0,
        R.string.reset_defaults to R.string.backup_reset_summary,
    )
    addEntry(getString(R.string.permissions), launcher, getString(R.string.permissions_info)) { showPage(PERMISSIONS) }
    rows(
        PERMISSIONS,
        R.string.permissions,
        R.string.perm_notifications to R.string.perm_notifications_info,
        R.string.perm_accessibility to R.string.perm_accessibility_info,
        R.string.perm_default to R.string.perm_default_info,
    )
    rows(
        "",
        R.string.panel_launcher,
        R.string.default_home to R.string.default_home_info,
        R.string.show_all_settings to R.string.show_all_settings_info,
    )
    addEntry(getString(R.string.group_tabs), drawerTitle, getString(R.string.cat_drawer)) { showPage(TABS_GROUP) }
    addEntry(getString(R.string.group_drawer_folders), drawerTitle, getString(R.string.cat_drawer)) {
        showPage(DRAWER_FOLDERS)
    }
    addEntry(getString(R.string.hidden_apps), drawerTitle, getString(R.string.hidden_apps_info)) { hideAppsMenu() }
    addEntry(getString(R.string.custom_colors), lookTitle, getString(R.string.cat_look)) { showPage(COLORS) }
    addEntry(getString(R.string.themes_title), lookTitle, themeNames()) { showPage(THEMES) }
    addEntry(
        getString(R.string.wallpaper_saturation_title),
        lookTitle,
        getString(R.string.wallpaper_saturation_info),
    ) {
        chooseWallpaper()
    }
    addEntry(getString(R.string.contributors), launcher, getString(R.string.contrib_info)) {
        showPage(CONTRIBUTORS_PAGE)
    }
    addEntry(getString(R.string.about), launcher, "version diagnostics crash log") { showAboutDialog() }
    return out
}

private fun SettingsActivity.pickLanguage() {
    val tags = L10n.availableLanguages(resources)
    val current = L10n.currentLanguageTag(this)
    val selected = if (current == null) 0 else (L10n.matchLanguageIndex(current, tags) + 1).coerceAtLeast(0)
    val labels = (listOf(getString(R.string.language_system)) + tags.map(L10n::nativeLanguageName)).toTypedArray()
    sheet()
        .setTitle(R.string.language)
        .setSingleChoiceItems(labels, selected) { d, which ->
            d.dismiss()
            val next = if (which == 0) null else tags[which - 1]
            if (next == current) return@setSingleChoiceItems
            L10n.setLanguage(this, next)
            if (android.os.Build.VERSION.SDK_INT < 33) {
                MainActivity.running?.get()?.takeUnless { it.isDestroyed }?.recreate()
                recreate()
            }
        }
        .show()
}

private val SettingsActivity.versionName
    get() = packageManager.getPackageInfo(packageName, 0).versionName

/** Rows on one raised face, divided by hairlines, under a printed legend: one panel of the appliance. */
fun SettingsActivity.panel(list: LinearLayout, title: String?, rows: List<View>) {
    if (title != null)
        list.addView(
            legend(title, 12f).apply {
                setPaddingRelative((32 * dp).toInt(), (20 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
            },
        )
    list.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            card(this)
            clipToOutline = true
            setPadding(0, (4 * dp).toInt(), 0, (4 * dp).toInt())
            rows.forEachIndexed { i, row ->
                // The hairline starts under the text, past a row's icon well.
                if (i > 0)
                    addView(
                        View(context).apply { setBackgroundColor(m3.outlineVariant) },
                        LinearLayout.LayoutParams(-1, maxOf(1, (dp / 2).roundToInt())).apply {
                            marginStart =
                                ((if ((rows[i - 1] as? LinearLayout)?.getChildAt(0) is ImageView) 72 else 16) * dp)
                                    .toInt()
                            marginEnd = (16 * dp).toInt()
                        },
                    )
                addView(row)
            }
        },
        LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(
                (16 * dp).toInt(),
                if (title == null) (8 * dp).toInt() else 0,
                (16 * dp).toInt(),
                (8 * dp).toInt(),
            )
        },
    )
}

/** The rating plate at the foot of settings: the name and version, printed on a raised face. A tap opens About. */
private fun SettingsActivity.nameplate(): View {
    val plate = nameplateRow()
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        card(this)
        clipToOutline = true
        addView(plate, LinearLayout.LayoutParams(-1, -2))
        layoutParams =
            LinearLayout.LayoutParams(-1, -2).apply {
                setMargins((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (4 * dp).toInt())
            }
    }
}

private fun SettingsActivity.nameplateRow() =
    LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = pressable(null)
        setOnClickListener { showAboutDialog() }
        setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt())
        addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(
                    text(getString(R.string.app_name), 34f).apply {
                        typeface =
                            android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
                        letterSpacing = -0.02f
                    },
                )
                addView(
                    legend(
                            "${getString(R.string.version, versionName)} · ${getString(R.string.about)}",
                            11f,
                            m3.onSurfaceVariant,
                        ).apply {
                        setPadding(0, (6 * dp).toInt(), 0, 0)
                    },
                )
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        addView(
            ImageView(context).apply {
                setImageResource(R.mipmap.ic_launcher)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            LinearLayout.LayoutParams((64 * dp).toInt(), (64 * dp).toInt()).apply {
                marginStart = (16 * dp).toInt()
            },
        )
    }

/** Android 17 ignores `icon_blacklist`'s `clock` token, so Hide the status bar clock is hidden on API 37+. */
private val SettingsActivity.allSettings
    get() = home.store.data.getBoolean(ALL_SETTINGS, false)

/** Whether [key]'s control belongs on screen: not trimmed, or the owner asked for everything. */
fun SettingsActivity.offered(key: String) = key !in TRIMMED_SETTINGS || allSettings

private fun SettingsActivity.shows(c: Choice) =
    c.key !in HIDDEN_SETTINGS &&
        offered(c.key) &&
        (c.key != "hideClock" || android.os.Build.VERSION.SDK_INT < 37) &&
        (c.key !in NEWS_SETTINGS || home.newsAvailable()) &&
        (c.key != "dockGlass" || looks.dockOn && glassBehindIcons())

/** Whether app icons stand on glass now: the dock's switch for it has nothing to do otherwise. */
private fun SettingsActivity.glassBehindIcons() =
    looks.iconPack.isEmpty() && iconGlassStyle(looks.str("iconGlass"), looks.str("glassTheme")) { looks.str(it) } != null

private fun SettingsActivity.settingsCategory(group: String, list: LinearLayout) {
    val choices = LOOKS.filter { it.group == group && shows(it) }
    fun pickNamed(c: Choice) {
        val names = c.values.indices.map { i -> choiceName(c, i) }
        val checked = c.values.indexOf(looks[c])
        val onPick =
            android.content.DialogInterface.OnClickListener { d, j ->
                d.dismiss()
                applyChoice(c, c.values[j])
                changed(c.reload)
            }
        sheet()
            .setTitle(c.title)
            .setSingleChoiceItems(names.toTypedArray(), checked, onPick)
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
    fun pick(c: Choice) =
        when {
            c.key == "accent" ->
                pickTheme(c) {
                    applyChoice(c, it)
                    changed()
                }
            else -> pickNamed(c)
        }
    fun row(c: Choice): View =
        when {
            c.values.toSet() == setOf("on", "off") -> {
                if (c.key == "dockOverlay" && !looks.dockOn) {
                    sheetToggle(
                        getString(c.title),
                        getString(R.string.dock_off_unused),
                        checked = looks[c] == "on",
                        enabled = false,
                    ) {}
                } else {
                    val toggle = Toggle(this, looks[c] == "on")
                    listItem(
                            null,
                            getString(c.title),
                            if (c.info != 0) getString(c.info) else null,
                            trailing = toggle,
                        ) {
                            toggle.checked = !toggle.checked
                            applyChoice(c, if (toggle.checked) "on" else "off")
                            if (c.key == "dock" || c.key == "webSearch") refresh()
                        }
                        .apply { readAsSwitch(toggle) }
                }
            }
            c.action -> gestureActionRow(c)
            else -> listItem(null, getString(c.title), valueName(c), trailing = swatch(c)) { pick(c) }
        }.apply { tag = c.key }
    val byKey = choices.associateBy { it.key }
    fun link(key: String): View? =
        if (!offered(key) || key in HIDDEN_SETTINGS) null
        else when (key) {
            // Consolidated Home screen rows (HomeSheets.kt)
            "cols+rows+subgrid+pageMargin" -> homeGridPaddingRow()
            "iconSize+labels+labelSize+labelColor+labelFont+labelLines+labelShadow" -> homeIconsLabelsRow()
            "indicator+indicatorColor" -> homeIndicatorRow()
            "scrollEffect" -> homeTransitionRow()
            "glanceStyle" -> homeClockStyleRow()
            "wallpaperScroll" -> homeWallpaperScrollRow()
            "widgetRadius+widgetPadding+widgetOverlap" -> homeWidgetFrameRow()
            "statusBar+darkStatusIcons+hideClock" -> homeStatusBarRow()
            "orientation" -> homeOrientationRow()
            "@dock" -> null
            // Consolidated Dock subpage rows (HomeSheets.kt)
            // The dock's own looks only while there is a dock.
            "dockCols+dockPages+dockIconSize+dockLabels+dockPadding" ->
                if (looks.dockOn) dockIconsLayoutRow() else null
            "dockBg+dockColor+dockAlpha+dockShadow+dockRadius+dockBlur+dockHeight" ->
                if (looks.dockOn) dockBackgroundRow() else null
            "dockBehindNav" -> byKey[key]?.takeIf { looks.dockOn }?.let(::row)
            "dockAfterLaunch" -> dockAfterLaunchRow()
            "slidePanel+slideApps+slideRows+slideCols+slideLabels+slideStyle+slideAlpha+slideSpeed+slideNotice" -> slidePanelLink()
            // Consolidated App drawer rows (DrawerSheets.kt)
            "drawerStyle+drawerAlpha+drawerTheme" -> drawerStyleOpacityRow()
            "drawerCols+drawerRows+drawerGridLand" -> drawerGridIconsRow(icons = false)
            "drawerIconSize+drawerLabels+drawerLabelSize" -> drawerGridIconsRow(icons = true)
            "drawerSearch+pullToSearch+showKeyboard" -> drawerSearchRow()
            "drawerAnim" -> drawerAnimRow()
            "drawerSort" -> drawerSortRow()
            "fillFromBottom" -> drawerTabsPositionRow()
            "frequent" -> drawerFrequentRow()
            "fastScroll" -> drawerFastScrollRow()
            // Consolidated Folders rows (FolderSheets.kt)
            "folderPreview+folderBg+folderIconColor" -> folderIconRow()
            "folderWindow+folderColor+folderAlpha+folderRadius" -> folderWindowRow()
            "folderCols+folderRows" -> folderGridRow()
            "folderIconSize+folderNames+folderLabelSize+folderLabelFont+folderLabelColor" -> folderLabelsRow()
            // Consolidated Look & feel rows (LookSheets.kt)
            "iconPack+themedIcons+autogen" -> lookIconPackRow()
            "shape+reshape+normalize+iconShadow+iconGlass+legacyIcons" -> lookIconShapeRow()
            "nightMode+nightStart+nightEnd" -> lookNightModeRow()
            "glassTheme+glassAlpha+glassBlur+glassGloss+glassEdge+glassEdgeWidth+glassRadius+glassShadow+glassDim+glassParts" -> glassRow()
            "launchAnim" -> lookAppAnimRow()
            "popupStyle" -> popupStyleRow()
            "popupItems" -> popupItemsRow()
            "wiggle" -> lookWiggleRow()
            // Consolidated Search & Gestures rows (SearchNowSheets.kt, GestureSheets.kt)
            "searchEngine" -> searchEngineRow()
            "homeFirst" -> homeFirstRow()
            "@hidden" ->
                listItem(
                    symbol("hide", m3.onPrimaryContainer),
                    getString(R.string.hidden_apps),
                    getString(R.string.hidden_apps_info),
                    tonalIcon = true,
                ) {
                    hideAppsMenu()
                }
            "foldLayout" -> byKey[key]?.takeIf { foldable(this) }?.let(::row)
            "@tabs" -> tabsLink()
            "@folders" -> foldersLink()
            "@colors" -> colorsLink()
            "@themes" -> themesLink()
            else -> byKey[key]?.let(::row)
        }?.apply { if (tag == null) tag = key }
    val sections = SECTIONS[group] ?: return panel(list, null, choices.map(::row))
    for ((title, keys) in sections) keys
        .mapNotNull(::link)
        .takeIf { it.isNotEmpty() }
        ?.let { panel(list, getString(sectionTitle(title)), it) }
}

/** The page to the right of home: on or off, and which blocks it shows. Nothing without WiFi Traffic to fill it. */
internal fun SettingsActivity.wifiPageRows(): List<List<View>> {
    if (home.trafficPackage() == null) return emptyList()
    fun switch(title: Int, on: Boolean, set: (Boolean) -> Unit): View {
        val toggle = Toggle(this, on)
        return listItem(null, getString(title), null, trailing = toggle) {
                toggle.checked = !toggle.checked
                set(toggle.checked)
            }
            .apply { readAsSwitch(toggle) }
    }
    val page =
        switch(R.string.wifi_title, home.wifiPageOn) {
            home.setWifiPage(it)
            refresh()
        }
    // The cards come up without the page too.
    val place = listOf(listOf(wifiPlaceRow()))
    if (!home.wifiPageOn) return listOf(listOf(page)) + place
    val names = listOf(R.string.wifi_block_limit, R.string.wifi_block_apps, R.string.wifi_block_week)
    val blocks = WIFI_BLOCKS.mapIndexed { i, block ->
        switch(names[i], block !in home.wifiHidden) { home.showWifiBlock(block, it) }
    }
    return listOf(listOf(page)) + place + listOf(blocks)
}

/** Where WiFi Traffic's cards stand, as three small screens, and a sample card there. */
private fun SettingsActivity.wifiPlaceRow(): View {
    val places = CardPlace.entries
    val names = listOf(R.string.wifi_place_top, R.string.wifi_place_center, R.string.wifi_place_bottom)
    fun screen(place: CardPlace) =
        canvasDrawable(44f, 84f) { c, w, h ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = m3.outlineVariant
            c.drawRoundRect(0f, 0f, w, h, 8 * dp, 8 * dp, p)
            val inset = 4 * dp
            val tall = 26 * dp
            val y =
                when (place) {
                    CardPlace.TOP -> inset
                    CardPlace.CENTER -> (h - tall) / 2
                    CardPlace.BOTTOM -> h - inset - tall
                }
            p.color = if (place == home.wifiPlace) m3.primary else m3.onSurfaceVariant
            c.drawRoundRect(inset, y, w - inset, y + tall, 5 * dp, 5 * dp, p)
        }
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (16 * dp).toInt()
        setPadding(pad, pad * 3 / 4, pad, pad)
        addView(text(getString(R.string.wifi_place), 16f, m3.onSurface))
        addView(text(getString(R.string.wifi_place_info), 14f, m3.onSurfaceVariant))
        addView(
            visualCardGrid(
                places.mapIndexed { i, it -> VisualCardItem(getString(names[i]), screen(it)) },
                places.indexOf(home.wifiPlace),
            ) { i ->
                home.wifiPlace = places[i]
                refresh()
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad * 3 / 4 },
        )
        addView(
            tonalButton(getString(R.string.wifi_place_try)) { showSampleCard(home.wifiPlace) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = pad * 3 / 4 },
        )
    }
}

/** A section's title without the part whose rows are trimmed away. */
private fun SettingsActivity.sectionTitle(title: Int) =
    when {
        title == R.string.sec_widgets_status && !offered("statusBar") -> R.string.sec_widgets_only
        title == R.string.sec_behavior_orientation && !offered("orientation") -> R.string.sec_behavior_only
        title == R.string.sec_colors_night && !offered("nightMode") -> R.string.sec_colors_only
        else -> title
    }

/** A colour setting's current colour as a small circle, or null for other settings. */
internal fun SettingsActivity.swatch(c: Choice): View? {
    if (!c.values.any { it.startsWith("#") }) return null
    return View(this).apply {
        background =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                // "system" on a housing-coloured part shows the housing it really draws in.
                setColor(
                    when (looks[c]) {
                        "system" ->
                            when {
                                !m3.housing -> m3.primary
                                c.key == "folderColor" -> m3.surfaceHigh
                                c.key in listOf("dockColor", "searchColor") -> m3.surface
                                else -> m3.primary
                            }
                        "appliance" -> m3.signal
                        "wallpaper" -> m3.primary
                        "amoled" -> 0xFF000000.toInt()
                        else -> looks.color(c.key)
                    },
                )
                // A visible ring: a housing-coloured swatch on a housing card was otherwise invisible. Not the outline:
                // it vanished on dark cards and matched the Dividers swatch.
                setStroke((1.5f * dp).toInt(), m3.onSurfaceVariant)
            }
        layoutParams = LinearLayout.LayoutParams((24 * dp).toInt(), (24 * dp).toInt())
    }
}

/** [c]'s value now. */
internal fun SettingsActivity.valueOf(c: Choice) = looks[c]

internal fun SettingsActivity.valueName(c: Choice) =
    when {
        c.action -> actionName(looks[c], home.repo::appLabel)
        // Under the Appliance look, "system" on a housing-coloured part draws in the housing colour.
        m3.housing && looks[c] == "system" && c.key in listOf("dockColor", "searchColor", "folderColor") ->
            getString(R.string.housing_follows_theme)
        c.isSchedule -> scheduleName(valueOf(c)) ?: valueOf(c)
        else -> valueOf(c).let { v -> choiceValueName(c, v).ifEmpty { getString(R.string.none) } }
    }

/**
 * Saves a setting, asking for a permission it needs first; home is built again when it shows if [Choice.reload] needs
 * it.
 */
internal fun SettingsActivity.applyChoice(c: Choice, value: String) {
    val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed }
    if (h == null) {
        finish()
        return
    }
    if (value == valueOf(c)) return
    looks[c] = value
    if (c.reload == Reload.REBUILD) h.stale = true
    val perm =
        when {
            value == "on" && c.key in listOf("contactSearch", "nowContacts") ->
                android.Manifest.permission.READ_CONTACTS
            value == "on" && c.key in listOf("nowCalendar", "calendarSearch") ->
                android.Manifest.permission.READ_CALENDAR
            c.key == "nightMode" && value == "sun" -> android.Manifest.permission.ACCESS_COARSE_LOCATION
            else -> null
        }
    when {
        c.key == "hideClock" && value != "off" && !granted(android.Manifest.permission.WRITE_SECURE_SETTINGS) ->
            dialog()
                .setTitle(R.string.setup_needed)
                .setMessage(getString(R.string.hide_clock_help, packageName))
                .setPositiveButton(R.string.ok, null)
                .show()
        perm != null && !granted(perm) -> requestPermissionsSafely(arrayOf(perm), REQ_PERMISSION)
    }
}

// ---- Backup, permissions ----

/**
 * Says how many restored icons home is about to drop because their apps aren't installed; the backup file still has
 * them.
 */
/** What a restore left out or changed ([Store.RestoreResult]), and the apps its icons wait for. */
fun VulcanActivity.toastRestored(result: Store.RestoreResult) {
    if (result.rejected.isNotEmpty()) toast(R.string.skipped_settings, result.rejected.joinToString())
    result.dropped.size.let { n ->
        if (n > 0) toast(resources.getQuantityString(R.plurals.restore_dropped, n, n, result.dropped.joinToString()))
    }
    result.repaired.size.let { n -> if (n > 0) toast(resources.getQuantityString(R.plurals.restore_repaired, n, n)) }
    if (result.replacedLayout) toastMissing()
}

fun VulcanActivity.toastMissing() {
    val n = missingApps(store.load(looks.sub).items, home.repo::uninstalled)
    if (n > 0) toast(resources.getQuantityString(R.plurals.restore_missing, n, n))
}

/**
 * A backup opened from another app ([EntryActivity], [name] as that app gave it, stored in unique temp file
 * [fileName]): Vulcan's own restores once confirmed, another launcher's goes to the import review, as when picked here.
 */
private fun SettingsActivity.openBackup(name: String, fileName: String) {
    val file = EntryActivity.opened(this, fileName) ?: return
    val app = applicationContext
    Thread {
        val exists = file.isFile
        val head =
            if (exists)
                runCatching { file.inputStream().use { ByteArray(64).let { b -> b.copyOf(maxOf(0, it.read(b))) } } }
                    .getOrNull()
            else null
        runOnUiThread {
            if (isFinishing || isDestroyed || !exists) {
                if (!isChangingConfigurations) EntryActivity.deleteAsync(app, fileName)
                return@runOnUiThread
            }
            val uri = android.net.Uri.fromFile(file)
            if (head?.let(::isJsonText) == true) {
                pendingBackup = name to fileName
                var restoring = false
                dialog()
                    .setTitle(R.string.restore_from_file)
                    .setMessage(name)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.restore) { _, _ ->
                        restoring = true
                        pendingBackup = null
                        restoreBackup(uri, ::restartHome, onDone = { EntryActivity.deleteAsync(app, fileName) })
                    }
                    .setOnDismissListener {
                        if (!isChangingConfigurations) {
                            if (pendingBackup?.second == fileName) pendingBackup = null
                            if (!restoring) EntryActivity.deleteAsync(app, fileName)
                        }
                    }
                    .show()
            } else {
                beginIo()
                home.readForReviewAsync(uri) { picked ->
                    endIo()
                    if (picked != null && !isFinishing && !isDestroyed) {
                        home.showImport(picked)
                        finish()
                    }
                    EntryActivity.deleteAsync(app, fileName)
                }
            }
        }
    }
        .start()
}

/** Restores a backup or applies an older style file off the UI thread, then [restart] rebuilds home. */
fun VulcanActivity.restoreBackup(uri: android.net.Uri, restart: () -> Unit) =
    restoreBackup(uri, restart, onDone = {})

private fun VulcanActivity.restoreBackup(uri: android.net.Uri, restart: () -> Unit, onDone: () -> Unit) {
    val app = applicationContext
    val tooLarge = getString(R.string.backup_too_large)
    val s = store
    val h = home
    val settings = this as? SettingsActivity
    settings?.beginIo()
    backupIoWorker.execute {
        val result =
            try {
                runCatching {
                    val stream = app.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Could not open file")
                    s.import(stream.use { it.readAtMost(MAX_BACKUP_BYTES, tooLarge) }.decodeToString(), h.repo::mainActivity)
                }
            } finally {
                // A file opened from another app is ours until the worker has finished reading it.
                onDone()
            }
        runOnUiThread {
            settings?.endIo()
            val live = !isFinishing && !isDestroyed
            result
                .onSuccess { res ->
                    val current = MainActivity.running?.get()?.takeUnless { it.isDestroyed || it.isFinishing }
                    // Widget IDs this install doesn't own became spots in the restore itself (Store.import).
                    if (live && current != null) toastRestored(res)
                    // Android opens a shortcut only for the launcher that pinned it: after a fresh install, none are.
                    current?.repinShortcuts()
                    if (live) restart()
                    else current?.let {
                        it.stale = true
                        it.recreate()
                    }
                }
                .onFailure { if (live) toast(R.string.restore_failed, it.message) }
        }
    }
}

/** One line of the review: a name and what it holds. [signal] marks the one that needs a step from the user later. */
class ReviewRow(val label: String, val value: String, val signal: Boolean = false)

/**
 * The review's text: an optional warning, what comes over, what stays behind (often nothing), and what Vulcan keeps.
 */
class ImportNote(val warning: String?, val comes: List<ReviewRow>, val stays: List<ReviewRow>, val kept: String)

fun VulcanActivity.importNote(backup: ImportedBackup): ImportNote {
    val layout = backup.layout
    val s = backup.settings
    val name = getString(backup.name)
    fun count(id: Int, n: Int, vararg args: Any) = resources.getQuantityString(id, n, *args)
    val (dock, home) = layout.items.filter { !it.isWidgetSlot }.partition { isDock(it.page) }
    val dockPages = dock.map { it.page }.distinct().size
    // A page holding only a widget is a page too.
    val pages = (layout.items.filter { !isDock(it.page) }.maxOfOrNull { it.page } ?: 0) + 1
    val held =
        listOfNotNull(
            home.count { !it.folder }.takeIf { it > 0 }?.let { count(R.plurals.review_apps, it, it) },
            home.count { it.folder }.takeIf { it > 0 }?.let { count(R.plurals.review_folders, it, it) },
            pages.takeIf { it > 1 && home.isNotEmpty() }?.let { count(R.plurals.review_pages, it, it) },
        )
    val cols = s["cols"]?.toIntOrNull()
    val rows = s["rows"]?.toIntOrNull()
    val drawer = backup.drawer
    val drawerParts =
        listOfNotNull(
            s["drawerCols"]?.toIntOrNull()?.let { n -> count(R.plurals.review_columns, n, n) },
            drawer.groups
                .count { it.type == GroupType.TAB }
                .takeIf { it > 0 }
                ?.let { n -> count(R.plurals.review_tabs, n, n) },
            drawer.groups
                .count { it.type == GroupType.FOLDER }
                .takeIf { it > 0 }
                ?.let { n -> count(R.plurals.review_folders, n, n) },
        )
    val gestures = s.keys.count { it in GESTURE_KEYS || it == "homeButton" }
    // The Settings sections whose values the import changes (T3-18); gestures have their own row.
    val changed =
        s.filter { (k, v) -> k !in PAGE_KEYS && k in LOOKS_BY_KEY && looks.str(k) != v }
            .keys
            .map { LOOKS_BY_KEY.getValue(it).group }
            .toSet()
    val changedSections = GROUP_TITLES.filterKeys { it in changed && it != GESTURES }.values.map(::getString).distinct()
    fun onOffName(v: String) = getString(if (v == "on") R.string.on else R.string.off)
    val dockOff = s["dock"] == "off"
    val comes =
        listOfNotNull(
            held
                .takeIf { it.isNotEmpty() }
                ?.let {
                    ReviewRow(
                        getString(R.string.review_row_home),
                        getString(R.string.review_where, it.joinToString(", ")) +
                            (s["defaultPage"]
                                ?.toIntOrNull()
                                ?.takeIf { it > 0 }
                                ?.let { getString(R.string.review_grid_start, it + 1) } ?: ""),
                    )
                },
            if (dockOff) ReviewRow(getString(R.string.review_row_dock), getString(R.string.off))
            else
                dock.size
                    .takeIf { it > 0 }
                    ?.let { n ->
                        ReviewRow(
                            getString(R.string.review_row_dock),
                            if (dockPages > 1) count(R.plurals.review_icons_pages, n, n, dockPages)
                            else count(R.plurals.review_icons, n, n),
                        )
                    },
            layout.widgets
                .takeIf { it > 0 }
                ?.let { n ->
                    ReviewRow(
                        getString(R.string.review_row_widgets),
                        getString(R.string.review_widgets_later, n),
                        signal = true,
                    )
                },
            if (cols == null || rows == null) null
            else
                ReviewRow(
                    getString(R.string.review_row_grid),
                    getString(R.string.review_grid, cols, rows) +
                        (if (layout.subgrid) getString(R.string.review_grid_half) else ""),
                ),
            drawerParts
                .takeIf { it.isNotEmpty() }
                ?.let { ReviewRow(getString(R.string.review_row_drawer), it.joinToString(", ")) },
            drawer.hidden.size
                .takeIf { it > 0 }
                ?.let { n -> ReviewRow(getString(R.string.hidden_apps), count(R.plurals.review_apps, n, n)) },
            drawer.labels.size
                .takeIf { it > 0 }
                ?.let { n -> ReviewRow(getString(R.string.review_row_renamed), count(R.plurals.review_apps, n, n)) },
            drawer.icons.size
                .takeIf { it > 0 }
                ?.let { n -> ReviewRow(getString(R.string.review_row_icons), count(R.plurals.review_apps, n, n)) },
            listOfNotNull(
                    s["labels"]?.let { getString(R.string.review_labels_home, onOffName(it)) },
                    s["dockLabels"]?.let {
                        getString(R.string.review_labels_dock, onOffName(if (it == "off") it else "on"))
                    },
                )
                .takeIf { it.isNotEmpty() }
                ?.let { ReviewRow(getString(R.string.set_labels), it.joinToString(", ")) },
            s["folderCols"]?.toIntOrNull()?.let { n ->
                ReviewRow(getString(R.string.group_folders), count(R.plurals.review_columns, n, n))
            },
            gestures
                .takeIf { it > 0 }
                ?.let { n -> ReviewRow(getString(R.string.sec_gestures), count(R.plurals.review_gestures, n, n)) },
            changedSections
                .takeIf { it.isNotEmpty() }
                ?.let { ReviewRow(getString(R.string.review_row_settings), it.joinToString(", ")) },
            s["iconPack"]?.let { pkg ->
                ReviewRow(
                    getString(R.string.set_iconPack),
                    iconPacks(this).firstOrNull { it.first == pkg }?.second ?: pkg,
                )
            },
            s["shape"]
                ?.let { v ->
                    SHAPES.indexOf(v).takeIf { it >= 0 }?.let { getString(SHAPE_NAMES[it]) }
                        ?: getString(R.string.shape_custom).takeIf { customCorners(v) != null }
                }
                ?.let { ReviewRow(getString(R.string.set_shape), it) },
            NIGHT_MODES.indexOf(s["nightMode"])
                .takeIf { it >= 0 }
                ?.let { ReviewRow(getString(R.string.set_nightMode), getString(NIGHT_MODE_NAMES[it])) },
        )
    val stays =
        listOfNotNull(
            layout.skipped
                .takeIf { it > 0 }
                ?.let { n ->
                    ReviewRow(count(R.plurals.review_items_count, n, n), getString(R.string.review_only_in, name))
                },
            layout.missing
                .takeIf { it > 0 }
                ?.let { n -> ReviewRow(count(R.plurals.review_apps, n, n), getString(R.string.review_not_installed)) },
            layout.missingWidgets
                .takeIf { it > 0 }
                ?.let { n ->
                    ReviewRow(count(R.plurals.review_widgets, n, n), getString(R.string.review_widget_unavailable))
                },
            layout.shortcuts
                .takeIf { it > 0 }
                ?.let { n ->
                    ReviewRow(count(R.plurals.review_shortcuts, n, n), getString(R.string.review_shortcut_kind))
                },
            backup.gesturesLeft
                .takeIf { it > 0 }
                ?.let { n ->
                    ReviewRow(count(R.plurals.review_gestures, n, n), getString(R.string.review_only_in, name))
                },
            layout.noRoom
                .takeIf { it > 0 }
                ?.let { n -> ReviewRow(count(R.plurals.review_items_count, n, n), getString(R.string.review_no_room)) },
            if (backup.wallpaper) ReviewRow(getString(R.string.wallpaper), getString(R.string.review_wallpaper))
            else null,
            if (backup.settingsLeft)
                ReviewRow(getString(R.string.review_row_settings_left), getString(R.string.review_only_in, name))
            else null,
        )
    return ImportNote(
        when {
            backup.damaged -> getString(R.string.review_damaged)
            backup.newer -> getString(R.string.review_newer, name)
            else -> null
        },
        comes,
        stays,
        getString(
            if (changed.isNotEmpty() || "iconPack" in s || "nightMode" in s) R.string.review_kept_rest
            else R.string.review_kept,
        ),
    )
}

/**
 * Stores an imported layout and its settings in place of the current ones, and adds its drawer to this one (tabs and
 * folders by name, hidden apps, app names), in one edit; home is rebuilt after (restart). False, with a message and
 * nothing changed, when it can't be saved.
 */
fun VulcanActivity.applyImport(backup: ImportedBackup): Boolean {
    val (layout, settings) = backup.layout to backup.settings
    val drawer = backup.drawer
    // A Nova drawer-only custom icon writes into Vulcan's app-wide `custom` map; pin imported home/dock items that had
    // no home custom icon to their app's own icon so they don't inherit the drawer icon.
    fun keepOwnIcon(item: Item): Item {
        val children = if (item.children.isNotEmpty()) item.children.map(::keepOwnIcon) else item.children
        val icon =
            if (item.isApp && item.icon.isEmpty() && item.appKey in drawer.icons) "app:${item.pkg}/${item.cls}"
            else item.icon
        return if (icon == item.icon && children === item.children) item
        else item.copy(icon = icon, children = children)
    }
    val importedItems = if (drawer.icons.isEmpty()) layout.items else layout.items.map(::keepOwnIcon)
    val sub = if (layout.subgrid) 2 else 1
    val oldIds = home.items.flatMap { it.widgetIds }
    val saved = runCatching {
        // The home this replaces stays restorable from Settings; like Store.import, nothing is replaced if that
        // can't be saved.
        store.replace {
            // The page count goes with the items, below.
            settings.forEach { (k, v) -> if (k !in PAGE_KEYS) looks.putString(k, v) }
            looks.putString("subgrid", if (layout.subgrid) "on" else "off")
            val imported =
                importedLayout(
                    importedItems,
                    settings["pages"]?.toIntOrNull(),
                    settings["defaultPage"]?.toIntOrNull() ?: store.load(sub).defaultPage,
                )
            saveLayout(imported.checked(), sub)
            if (drawer.groups.isNotEmpty())
                data.putString(
                    "groups",
                    groupsToJson(mergedGroups(groupsFromJson(store.data.getString("groups", "[]")!!), drawer.groups)),
                )
            data.remove(SKIPPED_WIDGETS)
            if (layout.widgets > 0) data.putBoolean(RESTORING_WIDGETS, true)
            if (drawer.hidden.isNotEmpty())
                data.putString("hidden", JSONArray((store.strings("hidden") + drawer.hidden).toList()).toString())
            if (drawer.labels.isNotEmpty() || drawer.icons.isNotEmpty())
                data.putString(
                    "custom",
                    store
                        .obj("custom")
                        .apply {
                            drawer.labels.forEach { (key, label) ->
                                put(key, (optJSONObject(key) ?: JSONObject().put("icon", "")).put("label", label))
                            }
                            drawer.icons.forEach { (key, icon) ->
                                put(key, (optJSONObject(key) ?: JSONObject().put("label", "")).put("icon", icon))
                            }
                        }
                        .toString(),
                )
        }
    }
    saved.exceptionOrNull()?.let {
        toast(
            R.string.import_failed,
            (it as? NotSavedException)?.let { getString(R.string.restore_not_saved) } ?: it.message,
        )
        return false
    }
    // Only now that the imported home is stored: the widgets of the one it replaced go.
    (oldIds - store.load(sub).items.flatMap { it.widgetIds }.toSet()).forEach(home.widgetFlow::dropWidget)
    // The same pins as these, from what was just stored; it waits for onResume when Vulcan isn't the default home app
    // yet.
    home.repinShortcuts()
    return true
}

/** What Vulcan may reach outside itself, each with its state; a row opens the Android page that changes it. */
private fun SettingsActivity.permissionsPage(list: LinearLayout) {
    val badgeCn = ComponentName(this, BadgeService::class.java)
    val badgeGranted =
        if (android.os.Build.VERSION.SDK_INT >= 27)
            runCatching {
                    getSystemService(android.app.NotificationManager::class.java)
                        .isNotificationListenerAccessGranted(badgeCn)
                }
                .getOrDefault(false)
        else {
            val listeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
            badgeCn.flattenToString() in listeners || badgeCn.flattenToShortString() in listeners
        }
    val isHome = runCatching { home.launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
    data class Perm(
        val icon: String,
        val title: Int,
        val info: Int,
        val on: Boolean,
        val action: String,
        val onText: Int = R.string.perm_allowed,
        val offText: Int = R.string.perm_allow,
    )
    val perms =
        listOf(
            Perm(
                "notifications",
                R.string.perm_notifications,
                R.string.perm_notifications_info,
                badgeGranted,
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
            ),
            Perm(
                "lock",
                R.string.perm_accessibility,
                R.string.perm_accessibility_info,
                ActionService.instance != null,
                Settings.ACTION_ACCESSIBILITY_SETTINGS,
            ),
            Perm(
                "home",
                R.string.perm_default,
                R.string.perm_default_info,
                isHome,
                Settings.ACTION_HOME_SETTINGS,
                R.string.perm_is_default,
                R.string.perm_set_default,
            ),
        )
    list.addView(
        text(getString(R.string.perm_intro), 14f, m3.onSurfaceVariant).apply {
            setPadding((32 * dp).toInt(), (8 * dp).toInt(), (32 * dp).toInt(), 0)
        },
    )
    panel(
        list,
        getString(R.string.perm_count, perms.count { it.on }, perms.size),
        perms.map { p ->
            val open: () -> Unit = {
                if (p.action == Settings.ACTION_ACCESSIBILITY_SETTINGS && !p.on) requestActionAccess()
                else {
                    runCatching { startActivity(Intent(p.action)) }.onFailure { toast(R.string.no_app_handles) }
                }
            }
            // Granted: a quiet check and a word. Not granted: the one button on the row.
            val state =
                if (p.on)
                    LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        addView(
                            ImageView(context).apply { setImageDrawable(symbol("check", m3.onSurfaceVariant, 18f)) },
                        )
                        addView(
                            text(getString(p.onText), 14f, m3.onSurfaceVariant).apply {
                                setPaddingRelative((4 * dp).toInt(), 0, 0, 0)
                            },
                        )
                    }
                else tonalButton(getString(p.offText), onClick = open)
            listItem(
                symbol(p.icon, m3.onPrimaryContainer),
                getString(p.title),
                getString(p.info),
                trailing = state,
                tonalIcon = true,
            ) {
                open()
            }
        },
    )
}
