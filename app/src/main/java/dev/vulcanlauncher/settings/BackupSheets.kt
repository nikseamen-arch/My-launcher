package dev.vulcanlauncher.settings

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.text.InputType
import android.text.TextUtils
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.vulcanlauncher.BackupProvider
import dev.vulcanlauncher.EntryActivity
import dev.vulcanlauncher.MainActivity
import dev.vulcanlauncher.R
import dev.vulcanlauncher.SettingsActivity
import dev.vulcanlauncher.home.REQ_BACKUP
import dev.vulcanlauncher.home.REQ_BACKUP_FOLDER
import dev.vulcanlauncher.home.REQ_DOC
import dev.vulcanlauncher.home.REQ_RESTORE
import dev.vulcanlauncher.home.backupIoWorker
import dev.vulcanlauncher.home.launch
import dev.vulcanlauncher.importer.importLaunchers
import dev.vulcanlauncher.model.BackupEvery
import dev.vulcanlauncher.model.BackupHolds
import dev.vulcanlauncher.model.BackupMade
import dev.vulcanlauncher.model.FolderBackup
import dev.vulcanlauncher.model.Store
import dev.vulcanlauncher.model.choiceName
import dev.vulcanlauncher.model.choiceOf
import dev.vulcanlauncher.model.isDock
import dev.vulcanlauncher.panel
import dev.vulcanlauncher.restoreBackup
import dev.vulcanlauncher.toastRestored
import dev.vulcanlauncher.ui.CardButton
import dev.vulcanlauncher.ui.cardButton
import dev.vulcanlauncher.ui.field
import dev.vulcanlauncher.ui.housingFace
import dev.vulcanlauncher.ui.pressable
import dev.vulcanlauncher.ui.rounded
import dev.vulcanlauncher.ui.text
import dev.vulcanlauncher.ui.tick
import dev.vulcanlauncher.ui.well
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Backup & restore page and its zero-scroll visual bottom sheets (following docs/SETTINGS-PATTERNS.md and the Look
 * & feel visual language).
 *
 * - 4 sections · 8 scannable [thumbRow] entries with live [android.graphics.Canvas] thumbnails:
 *     1. Automatic backups, a switch with how often and a copy by hand, and two cards: inside the launcher (3-slot ring sheet), own folder
 *     2. Manual backup: Save a backup (setup snapshot + 2-up File / Send cards) + Restore from a file (confirmed)
 *     3. Style & migration: Style links (2-tab fixed-height [sheetTabDeck] for Share / Import) + Import from another
 *        launcher (1-tap to picker -> existing Import review)
 *     4. Start over: Quick start + Reset to defaults (centered confirm dialog)
 */
private enum class FolderState {
    OFF,
    PENDING,
    SYNCED,
    ERROR,
}

private fun SettingsActivity.folderState(): Triple<FolderState, String?, Long> {
    val name = store.backupFolder?.let { store.backupFolderName ?: "" }
    val saved = store.backupFolderSaved
    val state =
        when {
            name == null -> FolderState.OFF
            saved < 0 -> FolderState.ERROR
            saved == 0L -> FolderState.PENDING
            else -> FolderState.SYNCED
        }
    return Triple(state, name, saved)
}

private fun formatBackupDate(ms: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ms))

private fun formatShortDay(ms: Long): String = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ms))

private fun formatShortTime(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

private fun SettingsActivity.pickFile(req: Int) =
    handOffs.launch(this, req, Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"))

private fun SettingsActivity.pickFolder() =
    handOffs.launch(this, REQ_BACKUP_FOLDER, Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))

private fun SettingsActivity.createBackupFile() =
    handOffs.launch(
        this,
        REQ_BACKUP,
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")
            .putExtra(
                Intent.EXTRA_TITLE,
                "vulcan-backup-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.json",
            ),
    )

/** The backup "Send to an app" writes, handed to another app through Android's share sheet (BackupProvider). */
internal fun SettingsActivity.sendBackup() {
    val name = "vulcan-backup-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())}.json"
    runCatching { BackupProvider.save(this, name, store.export(home.repo.apps.values.toList()).toByteArray()) }
        .onSuccess { uri ->
            val send =
                Intent(Intent.ACTION_SEND)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .apply { clipData = ClipData.newUri(contentResolver, name, uri) }
            // Not Vulcan's own "Restore in Vulcan": it refuses Vulcan's providers, this one included.
            val chooser =
                Intent.createChooser(send, getString(R.string.backup_send))
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, EntryActivity::class.java)))
            runCatching { startActivity(chooser) }.onFailure { toast(R.string.no_app_handles) }
        }
        .onFailure { toast(R.string.backup_failed, it.message) }
}

/** Asks before replacing the current setup with a backup file chosen from Android's picker. */
internal fun SettingsActivity.confirmRestoreFile(uri: Uri) {
    val name = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }
        .getOrNull()
    val msg =
        if (name != null) getString(R.string.restore_file_confirm_named, name)
        else getString(R.string.restore_file_confirm)
    dialog()
        .setTitle(R.string.restore_from_file)
        .setMessage(msg)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(R.string.restore) { _, _ -> restoreBackup(uri, ::restartHome) }
        .show()
}

// ---- Parent page: 4 panels · 8 live-thumbnail rows ----

internal fun SettingsActivity.backupPage(list: LinearLayout) {
    val autos = store.autoBackups.filter { it.exists() }
    val changedStyleCount = shareableStyleCount { looks[it] }

    // Two places side by side, so it is clear there are two copies and which one outlives the launcher.
    val auto = store.autoBackupsOn
    panel(list, getString(R.string.backup_panel_auto), copiesRows(auto, autos.firstOrNull()?.lastModified()))
    if (auto || autos.isNotEmpty()) panel(list, null, listOf(insideCard(autos, auto)))
    panel(list, null, listOf(folderCard()))

    panel(
        list,
        getString(R.string.backup_panel_manual),
        listOf(
            thumbRow(getString(R.string.backup_to_file), getString(R.string.backup_save_summary), saveThumbDrawable()) {
                showSaveBackupSheet()
            },
            thumbRow(
                getString(R.string.restore_from_file),
                getString(R.string.backup_restore_file_summary),
                restoreThumbDrawable(),
            ) {
                pickFile(REQ_RESTORE)
            },
        ),
    )

    val styleSummary =
        if (changedStyleCount > 0)
            resources.getQuantityString(R.plurals.backup_style_summary, changedStyleCount, changedStyleCount)
        else getString(R.string.backup_style_default_summary)

    panel(
        list,
        getString(R.string.backup_panel_style_migration),
        listOf(
            thumbRow(getString(R.string.backup_style_links), styleSummary, styleLinksThumbDrawable()) {
                showStyleLinksSheet()
            },
            thumbRow(getString(R.string.import_launcher_backup), importLaunchers(), importLauncherThumbDrawable()) {
                pickFile(REQ_DOC)
            },
        ),
    )

    panel(
        list,
        getString(R.string.backup_panel_reset),
        listOf(
            thumbRow(
                getString(R.string.reset_defaults),
                getString(R.string.backup_reset_summary),
                resetThumbDrawable(),
            ) {
                confirmReset()
            },
        ),
    )
}

/** A backup being made by hand ([busy]), and how the last one went, shown until something about the copies changes. */
internal class CopyNow {
    var busy = false
    var result: BackupMade? = null
}

private val EVERY_NAMES = listOf(R.string.backup_every_day, R.string.backup_every_week, R.string.backup_every_month)
private val EVERY_POLICY = listOf(R.string.backup_on_day, R.string.backup_on_week, R.string.backup_on_month)

/** Copies by themselves for both places: on or off, how often, and one made right now, which works with them off too. */
private fun SettingsActivity.copiesRows(auto: Boolean, last: Long?): List<View> {
    val every = store.backupEvery
    val switch =
        sheetToggle(
            getString(R.string.backup_switch),
            getString(if (auto) EVERY_POLICY[every.ordinal] else R.string.backup_switch_off),
            auto,
        ) { on ->
            if (on) {
                store.autoBackupsOn = true
                copyIfDue()
            } else confirmCopiesOff()
        }
    fun column(vararg views: View) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            views.forEach { addView(it, LinearLayout.LayoutParams(-1, -2)) }
        }
    if (!auto) return listOf(column(switch, copyNowBlock()))
    val often =
        segmentedRow(
            getString(R.string.backup_how_often),
            EVERY_NAMES.map { getString(it) },
            every.ordinal,
            summary = nextCopy(every, last),
        ) { i ->
            store.backupEvery = BackupEvery.entries[i]
            copyIfDue()
        }
    return listOf(switch, column(often, copyNowBlock()))
}

/** When the next copy is due, and what a month between copies costs. */
private fun SettingsActivity.nextCopy(every: BackupEvery, last: Long?): String {
    val next = last?.let(every::after)?.takeIf { it > System.currentTimeMillis() }
    val time = if (every == BackupEvery.DAY) DateUtils.FORMAT_SHOW_TIME else 0
    val line =
        if (next == null) getString(R.string.backup_next_soon)
        else {
            val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR or time
            getString(R.string.backup_next, DateUtils.formatDateTime(this, next, flags))
        }
    return if (every == BackupEvery.MONTH) line + "\n" + getString(R.string.backup_month_note) else line
}

/** After the copies are switched on or made more often: one now, if by the new schedule it is due. */
private fun SettingsActivity.copyIfDue() {
    copyNow.result = null
    refresh()
    val s = store
    backupIoWorker.execute {
        runCatching { s.rotateAutoBackup(ifDue = true) }
            .onFailure { android.util.Log.w("Vulcan", "automatic backup failed", it) }
        s.copyAutoBackupsToFolder()
        runOnUiThread { if (!isFinishing && !isDestroyed) refresh() }
    }
}

private fun SettingsActivity.confirmCopiesOff() {
    dialog()
        .setTitle(R.string.backup_off_title)
        .setMessage(R.string.backup_off_message)
        .setNegativeButton(R.string.backup_off_yes) { _, _ ->
            store.autoBackupsOn = false
            copyNow.result = null
            refresh()
        }
        .setPositiveButton(R.string.backup_off_keep) { _, _ -> refresh() }
        .setOnCancelListener { refresh() }
        .show()
}

/** The button that makes a copy in both places at once, and how the last press went. */
private fun SettingsActivity.copyNowBlock(): View =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding((16 * dp).toInt(), 0, (16 * dp).toInt(), (12 * dp).toInt())
        copyNow.result?.let { made ->
            val good = made == BackupMade.BOTH || made == BackupMade.INSIDE
            val words =
                getString(
                    when (made) {
                        BackupMade.BOTH -> R.string.backup_made_both
                        BackupMade.INSIDE -> R.string.backup_made_inside
                        BackupMade.NOT_IN_FOLDER -> R.string.backup_made_no_folder
                        BackupMade.FAILED -> R.string.auto_backup_not_saved
                    },
                )
            addView(
                text(if (good) "✓ $words" else words, 14f, if (good) m3.on else m3.error).apply {
                    setPadding(0, 0, 0, (10 * dp).toInt())
                },
            )
        }
        val busy = copyNow.busy
        val label = getString(if (busy) R.string.backup_now_busy else R.string.backup_now)
        addView(
            cardButton(CardButton(label) { makeCopyNow() }, false, null, m3).apply {
                isEnabled = !busy
                if (busy) alpha = 0.55f
            },
            LinearLayout.LayoutParams(-1, -2),
        )
    }

private fun SettingsActivity.makeCopyNow() {
    val state = copyNow
    if (state.busy) return
    state.busy = true
    state.result = null
    refresh()
    val s = store
    backupIoWorker.execute {
        val made = runCatching { s.backupNow() }.getOrDefault(BackupMade.FAILED)
        runOnUiThread {
            state.busy = false
            state.result = made
            if (!isFinishing && !isDestroyed) refresh()
        }
    }
}

// ---- The folder picked for the copies ----

/**
 * Takes the folder just picked, unless it holds copies this launcher doesn't have (from before it was installed again,
 * or another phone's): writing there would replace them, so it asks first and changes nothing until then.
 */
internal fun SettingsActivity.folderPicked(uri: Uri) {
    val s = store
    backupIoWorker.execute {
        val found = runCatching { s.foreignBackupsIn(uri).onEach { it.holds } } // read here, not on the main thread
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            found
                .onSuccess { if (it.isEmpty()) useFolder(uri) else askAboutFolder(uri, it) }
                .onFailure {
                    android.util.Log.w("Vulcan", "backup folder: not read", it)
                    toast(R.string.backup_folder_failed)
                }
        }
    }
}

private fun SettingsActivity.useFolder(uri: Uri) {
    copyNow.result = null
    val s = store
    backupIoWorker.execute {
        // Asks the folder's app, which may be slow to answer.
        val taken = runCatching { s.setBackupFolder(uri) }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (taken.isFailure) toast(R.string.backup_folder_failed)
            refresh()
        }
        if (taken.isFailure || !s.autoBackupsOn) return@execute // off: it waits for a copy by hand
        // The copies go there now, so a folder that can't be written says so while the user is here.
        runCatching { if (!s.autoBackups[0].exists()) s.rotateAutoBackup() }
        val copied = s.copyAutoBackupsToFolder()
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            // "Saved" only for copies really written; none means there was no backup to copy.
            toast(
                when (copied) {
                    null -> R.string.backup_folder_failed
                    0 -> R.string.auto_backup_not_saved
                    else -> R.string.backup_folder_saved
                },
            )
            refresh()
        }
    }
}

/** What to do with the copies [found] in a folder: restore the one chosen, or keep the current home. */
private fun SettingsActivity.askAboutFolder(uri: Uri, found: List<FolderBackup>) {
    var dlg: AlertDialog? = null
    fun button(label: Int, bright: Boolean = false, run: () -> Unit) =
        cardButton(
            CardButton(getString(label)) {
                dlg?.dismiss()
                run()
            },
            bright,
            null,
            m3,
        )
    val gap = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (8 * dp).toInt() }
    var chosen = found.indexOfFirst { it.holds != null }
    val whole = chosen >= 0
    val copies = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun fill() {
        copies.removeAllViews()
        found.forEachIndexed { i, copy ->
            copies.addView(
                foundCopy(copy, i == chosen) {
                    chosen = i
                    fill()
                },
                LinearLayout.LayoutParams(gap),
            )
        }
    }
    fill()
    val body =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (4 * dp).toInt(), (24 * dp).toInt(), (20 * dp).toInt())
            addView(copies)
            if (whole)
                addView(
                    button(R.string.backup_found_restore, bright = true) {
                        // The chosen copy first: of what is kept behind the new one, it matters most.
                        restoreFromFolder(uri, listOf(found[chosen]) + (found - found[chosen]))
                    },
                    LinearLayout.LayoutParams(gap),
                )
            addView(
                button(R.string.backup_found_keep) { keepWithFolder(uri, found) },
                LinearLayout.LayoutParams(gap),
            )
            if (whole)
                addView(
                    text(getString(R.string.backup_found_keep_info), 13f, m3.onSurfaceVariant).apply {
                        gravity = Gravity.CENTER
                        setPadding(0, (4 * dp).toInt(), 0, (4 * dp).toInt())
                    },
                )
            addView(button(R.string.backup_found_other) { pickFolder() }, LinearLayout.LayoutParams(gap))
        }
    dlg =
        dialog()
            .setTitle(R.string.backup_found_title)
            .setMessage(if (whole) R.string.backup_found_message else R.string.backup_found_message_bad)
            .setView(android.widget.ScrollView(this).apply { addView(body) })
            .show()
}

private val FOUND_NAMES =
    listOf(R.string.backup_found_newest, R.string.backup_found_previous, R.string.backup_found_oldest)

/** One copy found in a folder: its home in small, its date and what is on it; a damaged one says so. */
private fun SettingsActivity.foundCopy(copy: FolderBackup, chosen: Boolean, choose: () -> Unit): View {
    val holds = copy.holds
    val radius = 18 * dp
    return LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        val face =
            if (chosen) rounded(withAlpha(m3.primary, 0x24), radius, m3.primary, 1.5f * dp)
            else rounded(m3.surfaceContainer, radius, m3.outlineVariant, dp)
        setPadding((10 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (10 * dp).toInt())
        addView(
            ImageView(context).apply { setImageDrawable(smallHome(holds)) },
            LinearLayout.LayoutParams((50 * dp).toInt(), (70 * dp).toInt()),
        )
        addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((12 * dp).toInt(), 0, (8 * dp).toInt(), 0)
                addView(text(getString(FOUND_NAMES[copy.slot.coerceIn(0, 2)]), 16f, m3.onSurface, medium = true))
                if (copy.at > 0) addView(text(whenSaved(copy.at), 13f, m3.onSurfaceVariant))
                val r = resources
                val words =
                    if (holds == null) getString(R.string.backup_found_damaged)
                    else
                        listOf(
                                r.getQuantityString(R.plurals.review_pages, holds.pages, holds.pages),
                                r.getQuantityString(R.plurals.review_icons, holds.icons, holds.icons),
                                r.getQuantityString(R.plurals.review_widgets, holds.widgets, holds.widgets),
                            )
                            .joinToString(" · ")
                addView(text(words, 13f, if (holds == null) m3.error else m3.onSurfaceVariant))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        if (holds == null) {
            background = face
            return@apply
        }
        addView(
            View(context).apply {
                background =
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setStroke(((if (chosen) 6 else 2) * dp).toInt(), if (chosen) m3.primary else m3.outline)
                    }
            },
            LinearLayout.LayoutParams((20 * dp).toInt(), (20 * dp).toInt()),
        )
        background = pressable(face, radius, m3.onSurface)
        isSelected = chosen
        setOnClickListener { choose() }
    }
}

/** The page [holds] opens on, drawn small: widgets as panes, icons as dots. Null: a damaged copy. */
private fun SettingsActivity.smallHome(holds: BackupHolds?): Drawable =
    canvasDrawable(50f, 70f) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = if (holds == null) withAlpha(m3.error, 0x2E) else m3.well
        c.drawRoundRect(RectF(0f, 0f, w, h), 9 * dp, 9 * dp, p)
        if (holds == null) {
            p.color = m3.error
            p.textSize = 24 * dp
            p.textAlign = Paint.Align.CENTER
            c.drawText("!", w / 2, h / 2 + 9 * dp, p)
            return@canvasDrawable
        }
        val pad = 4 * dp
        val dock = 11 * dp
        val cell = (w - 2 * pad) / holds.cols
        val tall = (h - 2 * pad - dock) / holds.rows
        val docked = holds.first.filter { it.page == -1 }
        for (i in holds.first) if (!isDock(i.page)) {
            val left = pad + i.x * cell
            val top = pad + i.y * tall
            if (i.isWidget || i.isWidgetSlot || i.isClock) {
                p.color = withAlpha(m3.onSurface, 0x38)
                val gap = 0.8f * dp
                c.drawRoundRect(
                    RectF(left + gap, top + gap, left + i.w * cell - gap, top + i.h * tall - gap),
                    3 * dp,
                    3 * dp,
                    p,
                )
            } else {
                p.color = m3.primary
                val r = minOf(i.w * cell, i.h * tall) * 0.32f
                c.drawCircle(left + i.w * cell / 2, top + i.h * tall / 2, r, p)
            }
        }
        if (docked.isNotEmpty()) {
            p.color = withAlpha(m3.onSurface, 0x24)
            c.drawRoundRect(RectF(pad, h - pad - dock, w - pad, h - pad), 4 * dp, 4 * dp, p)
            p.color = m3.primary
            val step = (w - 2 * pad) / docked.size
            docked.indices.forEach {
                c.drawCircle(pad + step * (it + 0.5f), h - pad - dock / 2, minOf(step * 0.32f, dock * 0.28f), p)
            }
        }
    }

/** Makes [uri] the copies' folder with [found] kept behind the newest copy. False when it couldn't be written. */
private fun takeFolder(s: Store, uri: Uri, found: List<FolderBackup>): Boolean =
    runCatching {
            s.adoptBackups(found) // first: from here on the folder may be written over
            s.setBackupFolder(uri)
            s.copyAutoBackupsToFolder(byHand = true) != null
        }
        .onFailure { android.util.Log.w("Vulcan", "backup folder: not taken", it) }
        .getOrDefault(false)

private fun SettingsActivity.keepWithFolder(uri: Uri, found: List<FolderBackup>) {
    copyNow.result = null
    val s = store
    backupIoWorker.execute {
        // The setup as it is now goes first; without it saved, nothing is touched.
        val saved = runCatching { s.rotateAutoBackup() }.getOrDefault(false)
        val said =
            when {
                !saved -> R.string.auto_backup_not_saved
                takeFolder(s, uri, found) -> R.string.backup_folder_saved
                else -> R.string.backup_folder_failed
            }
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            toast(said)
            refresh()
        }
    }
}

/** Restores the first of [found]. */
private fun SettingsActivity.restoreFromFolder(uri: Uri, found: List<FolderBackup>) {
    val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed } ?: return finish()
    val s = store
    backupIoWorker.execute {
        // The restore itself saves the setup it replaces as the newest copy; the folder's go behind it.
        val res = runCatching { s.import(found[0].text, h.repo::mainActivity) }
        val taken = res.isSuccess && takeFolder(s, uri, found)
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            res.onSuccess {
                    toastRestored(it)
                    if (!taken) toast(R.string.backup_folder_failed)
                    h.repinShortcuts()
                    restartHome()
                }
                .onFailure { toast(getString(R.string.restore_failed, it.message)) }
        }
    }
}

private fun SettingsActivity.confirmDeleteCopies() {
    dialog()
        .setTitle(R.string.backup_delete_title)
        .setMessage(R.string.backup_delete_message)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(R.string.delete) { _, _ ->
            store.deleteAutoBackups()
            copyNow.result = null
            refresh()
        }
        .show()
}

/** The copies inside the launcher, there to show and restore; with [auto] off they can also be deleted. */
private fun SettingsActivity.insideCard(autos: List<File>, auto: Boolean): View {
    val show = CardButton(getString(R.string.backup_inside_show)) { showDailyBackupsSheet() } to false
    val delete = CardButton(getString(R.string.backup_inside_delete)) { confirmDeleteCopies() } to false
    return placeCard(
        getString(R.string.backup_inside_title),
        if (autos.isEmpty()) getString(R.string.backup_inside_none)
        else getString(R.string.backup_inside_on, whenSaved(autos[0].lastModified())),
        m3.on,
        getString(R.string.backup_inside_note),
        dailyThumbDrawable(autos.size),
        *(if (auto) arrayOf(show) else arrayOf(delete, show)),
    )
}

/** The same copies in a folder of the user's: chosen, changed, turned off, or why it couldn't be written. */
private fun SettingsActivity.folderCard(): View {
    val (state, name, saved) = folderState()
    val folder = folderPath() ?: name.orEmpty()
    val last = store.backupFolderLast
    val status =
        when (state) {
            FolderState.OFF -> getString(R.string.backup_folder_none)
            FolderState.PENDING -> folder
            FolderState.SYNCED -> getString(R.string.backup_folder_on_summary, folder, whenSaved(saved))
            FolderState.ERROR -> getString(R.string.backup_folder_err_summary, folder)
        }
    val stays = getString(R.string.backup_folder_on_note)
    val note =
        when {
            state == FolderState.OFF -> getString(R.string.backup_folder_off_note)
            state != FolderState.ERROR ->
                if (store.autoBackupsOn) stays else getString(R.string.backup_folder_by_hand) + " " + stays
            last > 0 -> getString(R.string.backup_folder_err_note_last, whenSaved(last))
            else -> getString(R.string.backup_folder_err_note)
        }
    val color =
        when (state) {
            FolderState.SYNCED -> m3.on
            FolderState.ERROR -> m3.error
            else -> m3.onSurfaceVariant
        }
    val off =
        CardButton(getString(R.string.backup_folder_turn_off)) {
            store.setBackupFolder(null)
            copyNow.result = null
            toast(R.string.backup_folder_stop_info, folder)
            refresh()
        }
    val pick =
        when (state) {
            FolderState.OFF -> R.string.backup_folder_choose
            FolderState.ERROR -> R.string.backup_folder_again
            else -> R.string.backup_action_change
        }
    val picks = CardButton(getString(pick)) { pickFolder() } to (state == FolderState.OFF || state == FolderState.ERROR)
    val buttons = if (state == FolderState.OFF) arrayOf(picks) else arrayOf(off to false, picks)
    return placeCard(getString(R.string.backup_folder_mine), status, color, note, folderThumbDrawable(state), *buttons)
}

/** One place the automatic copies are kept in: what it is, how it stands, and its [buttons] (chosen or not). */
private fun SettingsActivity.placeCard(
    title: String,
    status: String,
    color: Int,
    note: String,
    thumb: Drawable,
    vararg buttons: Pair<CardButton, Boolean>,
): View =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding((16 * dp).toInt(), (10 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
        val words =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(text(title, 16f, m3.onSurface, medium = true))
                addView(text(status, 14f, color))
            }
        val picture =
            ImageView(context).apply {
                setImageDrawable(thumb)
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = if (m3.housing) well(10 * dp) else rounded(m3.well, 10 * dp)
                val pad = (2 * dp).roundToInt()
                setPadding(pad, pad, pad, pad)
            }
        addView(
            LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(words, LinearLayout.LayoutParams(0, -2, 1f))
                addView(
                    picture,
                    LinearLayout.LayoutParams((48 * dp).roundToInt(), (36 * dp).roundToInt()).apply {
                        marginStart = (12 * dp).toInt()
                    },
                )
            },
        )
        addView(
            text(note, 14f, m3.onSurfaceVariant),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = (8 * dp).toInt() },
        )
        addView(
            LinearLayout(context).apply {
                isBaselineAligned = false
                buttons.forEachIndexed { i, (button, chosen) ->
                    addView(
                        cardButton(button, chosen, null, m3),
                        LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = (8 * dp).toInt() },
                    )
                }
            },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = (12 * dp).toInt() },
        )
    }

/** The backup folder's path on the phone's own storage ("Documents/My Launcher"); null for another app's folder. */
private fun SettingsActivity.folderPath(): String? {
    val tree = Uri.parse(store.backupFolder ?: return null)
    if (tree.authority != "com.android.externalstorage.documents") return null
    // fallback: a folder whose path can't be read goes by its name
    val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return null
    return id.substringAfter(':', "").ifEmpty { null }
}

private fun SettingsActivity.whenSaved(ms: Long): String =
    if (DateUtils.isToday(ms)) getString(R.string.backup_today, formatShortTime(ms)) else formatBackupDate(ms)

private fun SettingsActivity.confirmReset() {
    dialog()
        .setTitle(R.string.reset_defaults)
        .setMessage(R.string.reset_confirm)
        .setPositiveButton(R.string.reset) { _, _ ->
            val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed }
            if (h == null) {
                finish()
                return@setPositiveButton
            }
            val widgetIds = h.widgetFlow.heldWidgetIds()
            // First: its automatic backup notes each widget's provider, which goes with the ID.
            val notBackedUp = runCatching {
                store.reset()
            }
                .getOrElse {
                    toast(getString(R.string.reset_not_saved))
                    return@setPositiveButton
                }
            if (notBackedUp != null) toast(getString(R.string.auto_backup_not_saved))
            widgetIds.forEach(h.widgetFlow::dropWidget)
            restartHome()
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

// ---- Sheet 1: Daily backups ----

private fun SettingsActivity.showDailyBackupsSheet() {
    val autos = store.autoBackups.filter { it.exists() }
    val (fState, fName, _) = folderState()
    var sheetDlg: AlertDialog? = null

    val slotsRow =
        LinearLayout(this).apply {
            isBaselineAligned = false
            val gap = (6 * dp).roundToInt()
            for (i in 0 until 3) {
                val file = autos.getOrNull(i)
                val latest = i == 0 && file != null
                val cardBg =
                    when {
                        latest -> rounded(m3.raised, 11 * dp, m3.on, 1.5f * dp)
                        file != null -> rounded(m3.raised, 11 * dp, m3.outlineVariant, dp)
                        else -> dashedCardDrawable(11 * dp, m3.outline)
                    }
                val slotLabel =
                    when {
                        latest -> getString(R.string.backup_slot_latest)
                        else -> getString(R.string.backup_slot_num, i + 1)
                    }
                val card =
                    LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        background = cardBg
                        val p = (8 * dp).roundToInt()
                        setPadding(p, (7 * dp).roundToInt(), p, (7 * dp).roundToInt())
                        addView(
                            LinearLayout(context).apply {
                                gravity = Gravity.CENTER_VERTICAL
                                addView(
                                    text(slotLabel.uppercase(Locale.getDefault()), 9.5f, m3.onSurfaceVariant, true),
                                    LinearLayout.LayoutParams(0, -2, 1f),
                                )
                                if (latest) {
                                    addView(
                                        View(context).apply {
                                            background =
                                                GradientDrawable().apply {
                                                    shape = GradientDrawable.OVAL
                                                    setColor(m3.on)
                                                }
                                        },
                                        LinearLayout.LayoutParams((6 * dp).roundToInt(), (6 * dp).roundToInt()),
                                    )
                                }
                            },
                        )
                        addView(
                            text(
                                    if (file != null) formatShortDay(file.lastModified())
                                    else if (i == 0) getString(R.string.backup_slot_waiting) else "—",
                                    12f,
                                    if (file != null) m3.onSurface else m3.onSurfaceVariant,
                                    medium = file != null,
                                )
                                .apply { setPadding(0, (3 * dp).roundToInt(), 0, 0) },
                        )
                        addView(
                            text(
                                if (file != null) formatShortTime(file.lastModified())
                                else getString(R.string.backup_slot_empty),
                                10.5f,
                                m3.onSurfaceVariant,
                            ),
                        )
                    }
                addView(
                    card,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (i > 0) marginStart = gap
                    },
                )
            }
        }

    val policy = if (store.autoBackupsOn) EVERY_POLICY[store.backupEvery.ordinal] else R.string.backup_switch_off
    val folderNote =
        when (fState) {
            FolderState.SYNCED,
            FolderState.PENDING -> getString(R.string.backup_daily_mirrored, fName)
            FolderState.ERROR -> getString(R.string.backup_daily_folder_err)
            FolderState.OFF -> getString(R.string.backup_daily_phone_only)
        }
    val stageContent =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(slotsRow)
            addView(
                LinearLayout(context).apply {
                    setPadding(0, (8 * dp).roundToInt(), 0, 0)
                    addView(
                        text(getString(policy), 11f, m3.onSurfaceVariant),
                        LinearLayout.LayoutParams(0, -2, 1f),
                    )
                    addView(
                        text(folderNote, 11f, if (fState == FolderState.ERROR) m3.error else m3.onSurfaceVariant)
                            .apply {
                                maxLines = 1
                                ellipsize = TextUtils.TruncateAt.END
                            },
                        LinearLayout.LayoutParams(-2, -2).apply { marginStart = (8 * dp).roundToInt() },
                    )
                },
            )
        }

    val listRows: List<View> =
        if (autos.isEmpty()) {
            listOf(
                actionPillRow(
                    title = getString(R.string.restore_auto_none),
                    summary = getString(R.string.restore_auto_none_info),
                    pill = null,
                    onClick = null,
                ),
            )
        } else {
            autos.mapIndexed { idx, file ->
                val saved = formatBackupDate(file.lastModified())
                val sub =
                    when (idx) {
                        0 -> getString(R.string.backup_copy_latest)
                        1 -> getString(R.string.backup_copy_previous)
                        else -> getString(R.string.backup_copy_oldest)
                    }
                actionPillRow(
                    title = saved,
                    summary = sub,
                    pill = getString(R.string.restore),
                    accentPill = idx == 0,
                ) {
                    confirmRestoreAuto(file, saved) { sheetDlg?.dismiss() }
                }
            }
        }

    val root =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(sheetPreviewStage(stageContent, wallpaper = false))
            addView(
                sheetPanel(listRows),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * dp).roundToInt() },
            )
        }
    sheetDlg = compositeSheet(R.string.backup_panel_auto, root, staged = false)
}

private fun SettingsActivity.confirmRestoreAuto(file: File, saved: String, onRestored: () -> Unit) {
    dialog()
        .setTitle(R.string.backup_daily_restore_title)
        .setMessage(getString(R.string.restore_auto_confirm, saved))
        .setPositiveButton(R.string.restore) { _, _ ->
            val h = MainActivity.running?.get()?.takeUnless { it.isDestroyed }
            if (h == null) {
                finish()
                return@setPositiveButton
            }
            val s = store
            backupIoWorker.execute {
                val res = runCatching { s.import(file.readText(), h.repo::mainActivity) }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    res.onSuccess {
                            onRestored()
                            toastRestored(it)
                            h.repinShortcuts()
                            restartHome()
                        }
                        .onFailure { toast(getString(R.string.restore_failed, it.message)) }
                }
            }
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

// ---- Sheet 2: Save a backup ----

private fun SettingsActivity.showSaveBackupSheet() {
    val layout = store.load(looks.sub)
    val changedCount = shareableStyleCount { looks[it] }
    var sheetDlg: AlertDialog? = null

    val stageContent =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(getString(R.string.backup_save_stage_title), 14f, 0xFFFAF9F5.toInt(), medium = true))
            addView(
                text(getString(R.string.backup_save_stage_sub), 12f, withAlpha(0xFFF3F2EE.toInt(), 0xBF)).apply {
                    setPadding(0, (2 * dp).roundToInt(), 0, 0)
                },
            )
            addView(
                HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    addView(
                        LinearLayout(context).apply {
                            setPadding(0, (8 * dp).roundToInt(), 0, 0)
                            val chips =
                                listOf(
                                    resources.getQuantityString(
                                        R.plurals.backup_chip_pages,
                                        layout.pages,
                                        layout.pages,
                                    ),
                                    resources.getQuantityString(
                                        R.plurals.backup_chip_items,
                                        layout.items.size,
                                        layout.items.size,
                                    ),
                                    resources.getQuantityString(
                                        R.plurals.backup_chip_settings,
                                        changedCount,
                                        changedCount,
                                    ),
                                )
                            chips.forEachIndexed { idx, label ->
                                addView(
                                    text(label, 11f, 0xFFF3F2EE.toInt(), medium = true).apply {
                                        background = rounded(withAlpha(Color.WHITE, 0x24), 99 * dp)
                                        setPaddingRelative(
                                            (8 * dp).roundToInt(),
                                            (3 * dp).roundToInt(),
                                            (8 * dp).roundToInt(),
                                            (3 * dp).roundToInt(),
                                        )
                                    },
                                    LinearLayout.LayoutParams(-2, -2).apply {
                                        if (idx > 0) marginStart = (6 * dp).roundToInt()
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }

    val cards =
        twoUpActionCards(
            left =
                ActionCardSpec(
                    title = getString(R.string.backup_save_file_card),
                    summary = getString(R.string.backup_save_file_card_info),
                    graphic = saveCardGraphic(send = false),
                ) {
                    sheetDlg?.dismiss()
                    createBackupFile()
                },
            right =
                ActionCardSpec(
                    title = getString(R.string.backup_send_card),
                    summary = getString(R.string.backup_send_card_info),
                    graphic = saveCardGraphic(send = true),
                ) {
                    sheetDlg?.dismiss()
                    sendBackup()
                },
        )

    val root =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(sheetPreviewStage(stageContent, wallpaper = true))
            addView(cards, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * dp).roundToInt() })
        }
    sheetDlg = compositeSheet(R.string.backup_to_file, root, staged = false)
}

// ---- Sheet 3: Style links (2-tab fixed-height sheetTabDeck) ----

private fun SettingsActivity.showStyleLinksSheet() {
    val url = styleLink { looks[it] }
    val changedCount = shareableStyleCount { looks[it] }
    var activeTab = 0
    var sheetDlg: AlertDialog? = null

    val themeChoice = choiceOf("accent")
    val shapeChoice = choiceOf("shape")
    val themeName =
        themeChoice?.let { c ->
            val idx = c.values.indexOf(looks[c])
            if (idx >= 0) choiceName(c, idx) else looks[c]
        } ?: ""
    val shapeName =
        shapeChoice?.let { c ->
            val idx = c.values.indexOf(looks[c])
            if (idx >= 0) choiceName(c, idx) else looks[c]
        } ?: ""
    val specimenLabel =
        listOf(themeName, "${looks.int("cols")}×${looks.int("rows")}", shapeName)
            .filter { it.isNotBlank() }
            .joinToString(" · ")

    val stageContent =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    val dotSize = (13 * dp).roundToInt()
                    val dotGap = (4 * dp).roundToInt()
                    listOf(m3.signal to false, m3.onSurface to false, m3.raised to true).forEachIndexed { i, (col, ring)
                        ->
                        addView(
                            View(context).apply {
                                background =
                                    GradientDrawable().apply {
                                        shape = GradientDrawable.OVAL
                                        setColor(col)
                                        if (ring) setStroke(dp.roundToInt(), m3.outline)
                                    }
                            },
                            LinearLayout.LayoutParams(dotSize, dotSize).apply { if (i > 0) marginStart = dotGap },
                        )
                    }
                    addView(
                        text(specimenLabel, 12.5f, m3.onSurface, medium = true).apply {
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setPaddingRelative((8 * dp).roundToInt(), 0, (6 * dp).roundToInt(), 0)
                        },
                        LinearLayout.LayoutParams(0, -2, 1f),
                    )
                    addView(
                        statusPill(
                            if (changedCount > 0)
                                resources.getQuantityString(R.plurals.backup_chip_settings, changedCount, changedCount)
                            else getString(R.string.backup_style_default_pill),
                            null,
                        ),
                    )
                },
            )
            addView(
                LinearLayout(context).apply {
                    setPadding(0, (7 * dp).roundToInt(), 0, 0)
                    addView(
                        text(getString(R.string.backup_style_stage_note), 11f, m3.onSurfaceVariant),
                        LinearLayout.LayoutParams(0, -2, 1f),
                    )
                    addView(text(getString(R.string.backup_style_offline), 11f, m3.onSurfaceVariant))
                },
            )
        }

    val sharePage =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                text(url, 11.5f, m3.onSurfaceVariant).apply {
                    typeface = Typeface.MONOSPACE
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    background = if (m3.housing) well(10 * dp) else rounded(m3.well, 10 * dp)
                    val h = (11 * dp).roundToInt()
                    val v = (10 * dp).roundToInt()
                    setPaddingRelative(h, v, h, v)
                },
                LinearLayout.LayoutParams(-1, -2),
            )
            addView(
                twoUpActionCards(
                    left =
                        ActionCardSpec(
                            title = getString(R.string.share_style_copy),
                            summary = getString(R.string.backup_style_copy_info),
                        ) {
                            copyStyleLink(url)
                            sheetDlg?.dismiss()
                        },
                    right =
                        ActionCardSpec(
                            title = getString(R.string.share_style_send),
                            summary = getString(R.string.backup_style_send_info),
                        ) {
                            sheetDlg?.dismiss()
                            sendStyleLink(url)
                        },
                ),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = (9 * dp).roundToInt() },
            )
        }

    val input =
        field("", getString(R.string.apply_style_hint)).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
    val importPage =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(input, LinearLayout.LayoutParams(-1, -2))
            addView(
                twoUpActionCards(
                    left =
                        ActionCardSpec(
                            title = getString(R.string.apply_style_paste),
                            summary = getString(R.string.backup_style_paste_info),
                        ) {
                            val clip = getSystemService(ClipboardManager::class.java).primaryClip
                            val pasted =
                                clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this@showStyleLinksSheet)
                            if (pasted.isNullOrBlank()) input.error = getString(R.string.apply_style_empty_clipboard)
                            else {
                                input.error = null
                                input.setText(pasted)
                                input.setSelection(input.length())
                            }
                        },
                    right =
                        ActionCardSpec(
                            title = getString(R.string.backup_style_review_btn),
                            summary = getString(R.string.backup_style_review_info),
                            accentBorder = true,
                        ) {
                            reviewStyleLink(
                                raw = input.text.toString(),
                                onInvalid = { input.error = it },
                                onProceed = { sheetDlg?.dismiss() },
                            )
                        },
                ),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = (9 * dp).roundToInt() },
            )
        }

    val pages = listOf(sharePage, importPage)
    val tabHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val deck = sheetTabDeck(pages, activeTab)

    fun rebuildTabs() {
        tabHost.removeAllViews()
        tabHost.addView(
            sheetTabs(
                listOf(getString(R.string.backup_style_tab_share), getString(R.string.backup_style_tab_import)),
                activeTab,
            ) { idx ->
                activeTab = idx
                pages.forEachIndexed { i, p ->
                    val shown = i == activeTab
                    p.visibility = if (shown) View.VISIBLE else View.INVISIBLE
                    p.importantForAccessibility =
                        if (shown) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                        else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
                rebuildTabs()
            },
        )
    }
    rebuildTabs()

    val root =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(sheetPreviewStage(stageContent, wallpaper = false))
            addView(tabHost, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * dp).roundToInt() })
            addView(deck, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * dp).roundToInt() })
        }
    sheetDlg =
        compositeSheet(R.string.backup_style_links, root, staged = false).also { dlg ->
            // Import URL's EditText starts invisible on tab 0; keep IME input enabled once the user switches to tab 1.
            dlg.window?.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
            )
        }
}

// ---- Reusable sheet row & card builders ----

private data class ActionCardSpec(
    val title: String,
    val summary: String,
    val graphic: Drawable? = null,
    val accentBorder: Boolean = false,
    val onClick: () -> Unit,
)

private fun SettingsActivity.twoUpActionCards(left: ActionCardSpec, right: ActionCardSpec): View {
    val gap = (8 * dp).roundToInt()
    return LinearLayout(this).apply {
        isBaselineAligned = false
        listOf(left, right).forEachIndexed { idx, spec ->
            val bg =
                if (spec.accentBorder) rounded(m3.raised, 14 * dp, m3.on, 1.5f * dp)
                else if (m3.housing) housingFace(m3.raised, 14 * dp)
                else rounded(m3.raised, 14 * dp, m3.outlineVariant, dp)
            val card =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    minimumHeight = (56 * dp).roundToInt()
                    val h = (10 * dp).roundToInt()
                    val v = (11 * dp).roundToInt()
                    setPadding(h, v, h, v)
                    background = pressable(bg, 14 * dp)
                    spec.graphic?.let { g ->
                        addView(
                            ImageView(context).apply {
                                setImageDrawable(g)
                                scaleType = ImageView.ScaleType.FIT_CENTER
                            },
                            LinearLayout.LayoutParams(g.intrinsicWidth, g.intrinsicHeight).apply {
                                bottomMargin = (6 * dp).roundToInt()
                            },
                        )
                    }
                    addView(
                        text(spec.title, 13.5f, m3.onSurface, medium = true).apply {
                            gravity = Gravity.CENTER
                        },
                    )
                    addView(
                        text(spec.summary, 11.5f, m3.onSurfaceVariant).apply {
                            gravity = Gravity.CENTER
                            setPadding(0, (2 * dp).roundToInt(), 0, 0)
                        },
                    )
                    setOnClickListener {
                        tick()
                        spec.onClick()
                    }
                }
            addView(
                card,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (idx > 0) marginStart = gap
                },
            )
        }
    }
}

private fun SettingsActivity.actionPillRow(
    title: CharSequence,
    summary: CharSequence?,
    pill: CharSequence?,
    accentPill: Boolean = false,
    onClick: (() -> Unit)?,
): View =
    LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = (54 * dp).roundToInt()
        setPaddingRelative((14 * dp).roundToInt(), (9 * dp).roundToInt(), (14 * dp).roundToInt(), (9 * dp).roundToInt())
        if (onClick != null) {
            background = pressable(null, 12 * dp)
            setOnClickListener {
                tick()
                onClick()
            }
        }
        addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(text(title, 14.5f, m3.onSurface, medium = true))
                if (!summary.isNullOrEmpty()) addView(text(summary, 12.5f, m3.onSurfaceVariant))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        if (!pill.isNullOrEmpty()) {
            addView(
                statusPill(pill, if (accentPill) m3.on else null),
                LinearLayout.LayoutParams(-2, -2).apply { marginStart = (10 * dp).roundToInt() },
            )
        }
    }

private fun SettingsActivity.statusPill(label: CharSequence, accent: Int?): TextView =
    text(label, 11f, accent ?: m3.onSurface, medium = true).apply {
        background = rounded(if (accent != null) withAlpha(accent, 0x24) else m3.well, 99 * dp)
        setPaddingRelative((9 * dp).roundToInt(), (4 * dp).roundToInt(), (9 * dp).roundToInt(), (4 * dp).roundToInt())
    }

private fun SettingsActivity.dashedCardDrawable(radiusPx: Float, strokeColor: Int): GradientDrawable =
    GradientDrawable().apply {
        cornerRadius = radiusPx
        setColor(Color.TRANSPARENT)
        setStroke((1.3f * dp).roundToInt().coerceAtLeast(1), strokeColor, 4f * dp, 3f * dp)
    }

// ---- Live 44x32 dp Canvas thumbnails (Pattern #13) ----

private fun SettingsActivity.dailyThumbDrawable(count: Int): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val gap = 2.5f * dp
        val padX = 4f * dp
        val slotW = (w - padX * 2 - gap * 2) / 3f
        val dash = DashPathEffect(floatArrayOf(2.2f * dp, 1.8f * dp), 0f)
        for (i in 0 until 3) {
            // Rightmost slot represents newest (slot 0), matching the visual progression left -> right.
            val filled = (2 - i) < count
            val latest = i == 2 && count > 0
            val left = padX + i * (slotW + gap)
            val top = if (latest) 4.5f * dp else 6f * dp
            val bottom = if (latest) h - 4.5f * dp else h - 6f * dp
            val r = 2.6f * dp
            if (filled) {
                p.style = Paint.Style.FILL
                p.pathEffect = null
                p.color = m3.raised
                c.drawRoundRect(left, top, left + slotW, bottom, r, r, p)
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = (if (latest) 1.4f else 1.2f) * dp
            p.pathEffect = if (filled) null else dash
            p.color = if (latest) m3.on else m3.onSurfaceVariant
            c.drawRoundRect(left, top, left + slotW, bottom, r, r, p)
            if (latest) {
                p.style = Paint.Style.FILL
                p.pathEffect = null
                p.color = m3.on
                c.drawCircle(left + slotW / 2f, top + 5f * dp, 2f * dp, p)
                p.color = withAlpha(m3.onSurfaceVariant, 0xB0)
                c.drawRoundRect(
                    left + 2.2f * dp,
                    top + 9.5f * dp,
                    left + slotW - 2.2f * dp,
                    top + 11.1f * dp,
                    dp,
                    dp,
                    p,
                )
                p.color = withAlpha(m3.onSurfaceVariant, 0x70)
                c.drawRoundRect(
                    left + 2.2f * dp,
                    top + 12.8f * dp,
                    left + slotW - 3.5f * dp,
                    top + 14.4f * dp,
                    dp,
                    dp,
                    p,
                )
            }
        }
    }

private fun SettingsActivity.folderThumbDrawable(state: FolderState): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val path =
            Path().apply {
                val l = 6f * dp
                val t = 7f * dp
                val r = w - 8f * dp
                val b = h - 6f * dp
                moveTo(l, t + 2f * dp)
                quadTo(l, t, l + 2f * dp, t)
                lineTo(l + 8f * dp, t)
                lineTo(l + 10.5f * dp, t + 2.5f * dp)
                lineTo(r - 2f * dp, t + 2.5f * dp)
                quadTo(r, t + 2.5f * dp, r, t + 4.5f * dp)
                lineTo(r, b - 2f * dp)
                quadTo(r, b, r - 2f * dp, b)
                lineTo(l + 2f * dp, b)
                quadTo(l, b, l, b - 2f * dp)
                close()
            }
        if (state != FolderState.OFF) {
            p.style = Paint.Style.FILL
            p.color = m3.raised
            c.drawPath(path, p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.35f * dp
        p.strokeJoin = Paint.Join.ROUND
        p.pathEffect = if (state == FolderState.OFF) DashPathEffect(floatArrayOf(2.4f * dp, 1.8f * dp), 0f) else null
        p.color =
            when (state) {
                FolderState.SYNCED,
                FolderState.PENDING -> m3.onSurface
                FolderState.ERROR -> m3.error
                FolderState.OFF -> m3.onSurfaceVariant
            }
        c.drawPath(path, p)
        p.pathEffect = null

        if (state == FolderState.SYNCED || state == FolderState.ERROR) {
            val cx = w - 9.5f * dp
            val cy = h - 8.5f * dp
            val br = 4.8f * dp
            p.style = Paint.Style.FILL
            p.color = if (state == FolderState.SYNCED) m3.on else m3.error
            c.drawCircle(cx, cy, br, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.2f * dp
            p.color = m3.well
            c.drawCircle(cx, cy, br, p)
            p.color = Color.WHITE
            p.strokeWidth = 1.45f * dp
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            if (state == FolderState.SYNCED) {
                val ck =
                    Path().apply {
                        moveTo(cx - 2.1f * dp, cy)
                        lineTo(cx - 0.6f * dp, cy + 1.5f * dp)
                        lineTo(cx + 2.2f * dp, cy - 1.5f * dp)
                    }
                c.drawPath(ck, p)
            } else {
                c.drawLine(cx, cy - 2.1f * dp, cx, cy + 0.5f * dp, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy + 2.1f * dp, 0.85f * dp, p)
            }
        }
    }

private fun SettingsActivity.saveThumbDrawable(): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
        drawDocWithBadge(c, p, w, h) { cx, cy ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.35f * dp
            p.color = m3.onSurface
            c.drawLine(cx, cy - 3.1f * dp, cx, cy + 2.9f * dp, p)
            c.drawLine(cx - 2.4f * dp, cy + 0.6f * dp, cx, cy + 3f * dp, p)
            c.drawLine(cx + 2.4f * dp, cy + 0.6f * dp, cx, cy + 3f * dp, p)
        }
    }

private fun SettingsActivity.restoreThumbDrawable(): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
        drawDocWithBadge(c, p, w, h) { cx, cy ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.3f * dp
            p.color = m3.onSurface
            val r = 2.8f * dp
            c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 35f, 290f, false, p)
            c.drawLine(cx + r - 0.3f * dp, cy - 2.6f * dp, cx + r - 0.3f * dp, cy - 0.3f * dp, p)
            c.drawLine(cx + r - 2.4f * dp, cy - 0.3f * dp, cx + r - 0.3f * dp, cy - 0.3f * dp, p)
        }
    }

private fun SettingsActivity.drawDocWithBadge(
    c: android.graphics.Canvas,
    p: Paint,
    w: Float,
    h: Float,
    drawSymbol: (Float, Float) -> Unit,
) {
    val l = 9f * dp
    val t = 4.2f * dp
    val r = 23f * dp
    val b = h - 4.8f * dp
    p.style = Paint.Style.FILL
    p.color = m3.raised
    c.drawRoundRect(l, t, r, b, 2.5f * dp, 2.5f * dp, p)
    p.style = Paint.Style.STROKE
    p.strokeWidth = 1.3f * dp
    p.color = m3.onSurface
    c.drawRoundRect(l, t, r, b, 2.5f * dp, 2.5f * dp, p)
    p.color = m3.onSurfaceVariant
    c.drawLine(l + 3.5f * dp, t + 4.8f * dp, r - 3.5f * dp, t + 4.8f * dp, p)
    c.drawLine(l + 3.5f * dp, t + 8.3f * dp, r - 5.5f * dp, t + 8.3f * dp, p)

    val cx = w - 12.5f * dp
    val cy = h - 9.5f * dp
    val br = 5.8f * dp
    p.style = Paint.Style.FILL
    p.color = m3.raised
    c.drawCircle(cx, cy, br, p)
    p.style = Paint.Style.STROKE
    p.strokeWidth = 1.3f * dp
    p.color = m3.onSurface
    c.drawCircle(cx, cy, br, p)
    drawSymbol(cx, cy)
}

private fun SettingsActivity.styleLinksThumbDrawable(): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val l = 4f * dp
        val t = 6.5f * dp
        val r = w - 4f * dp
        val b = h - 6.5f * dp
        val rad = (b - t) / 2f
        p.style = Paint.Style.FILL
        p.color = m3.raised
        c.drawRoundRect(l, t, r, b, rad, rad, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * dp
        p.color = m3.onSurfaceVariant
        c.drawRoundRect(l, t, r, b, rad, rad, p)

        p.style = Paint.Style.FILL
        val cy = h / 2f
        val dr = 3.3f * dp
        p.color = m3.signal
        c.drawCircle(w * 0.29f, cy, dr, p)
        p.color = m3.onSurface
        c.drawCircle(w * 0.50f, cy, dr, p)
        p.color = m3.on
        c.drawCircle(w * 0.71f, cy, dr, p)
    }

private fun SettingsActivity.importLauncherThumbDrawable(): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
        p.style = Paint.Style.FILL
        p.color = m3.raised
        c.drawRoundRect(5f * dp, 7f * dp, 14f * dp, h - 7f * dp, 2.2f * dp, 2.2f * dp, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * dp
        p.color = m3.onSurfaceVariant
        c.drawRoundRect(5f * dp, 7f * dp, 14f * dp, h - 7f * dp, 2.2f * dp, 2.2f * dp, p)

        p.style = Paint.Style.FILL
        p.color = m3.raised
        c.drawRoundRect(11f * dp, 5.5f * dp, 21f * dp, h - 5.5f * dp, 2.4f * dp, 2.4f * dp, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f * dp
        p.color = m3.onSurface
        c.drawRoundRect(11f * dp, 5.5f * dp, 21f * dp, h - 5.5f * dp, 2.4f * dp, 2.4f * dp, p)

        p.style = Paint.Style.FILL
        p.color = m3.signal
        c.drawCircle(16f * dp, 11f * dp, 1.7f * dp, p)
        p.color = m3.onSurfaceVariant
        c.drawRoundRect(13.5f * dp, 15f * dp, 18.5f * dp, 16.8f * dp, dp, dp, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * dp
        p.color = m3.onSurface
        val cy = h / 2f
        c.drawLine(25f * dp, cy, w - 5.5f * dp, cy, p)
        c.drawLine(w - 9f * dp, cy - 3.3f * dp, w - 5.5f * dp, cy, p)
        c.drawLine(w - 9f * dp, cy + 3.3f * dp, w - 5.5f * dp, cy, p)
    }

private fun SettingsActivity.resetThumbDrawable(): Drawable =
    canvasDrawable(40f, 28f) { c, w, h ->
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.35f * dp
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = m3.onSurfaceVariant
            }
        val cx = w / 2f
        c.drawLine(cx - 6f * dp, 9f * dp, cx + 6f * dp, 9f * dp, p)
        c.drawRoundRect(cx - 3.5f * dp, 6.2f * dp, cx + 3.5f * dp, 9f * dp, 1.2f * dp, 1.2f * dp, p)
        val body =
            Path().apply {
                moveTo(cx - 4.4f * dp, 9f * dp)
                lineTo(cx - 3.6f * dp, h - 7f * dp)
                quadTo(cx - 3.5f * dp, h - 5.6f * dp, cx - 2.1f * dp, h - 5.6f * dp)
                lineTo(cx + 2.1f * dp, h - 5.6f * dp)
                quadTo(cx + 3.5f * dp, h - 5.6f * dp, cx + 3.6f * dp, h - 7f * dp)
                lineTo(cx + 4.4f * dp, 9f * dp)
            }
        c.drawPath(body, p)
        p.strokeWidth = 1.15f * dp
        c.drawLine(cx - 1.5f * dp, 12.5f * dp, cx - 1.2f * dp, h - 9.5f * dp, p)
        c.drawLine(cx + 1.5f * dp, 12.5f * dp, cx + 1.2f * dp, h - 9.5f * dp, p)
    }

private fun SettingsActivity.saveCardGraphic(send: Boolean): Drawable =
    canvasDrawable(36f, 28f) { c, w, h ->
        val p =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
        val l = 6f * dp
        val t = 3f * dp
        val r = w - 6f * dp
        val b = h - 3f * dp
        p.style = Paint.Style.FILL
        p.color = m3.well
        c.drawRoundRect(l, t, r, b, 3.2f * dp, 3.2f * dp, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.35f * dp
        p.color = m3.onSurface
        c.drawRoundRect(l, t, r, b, 3.2f * dp, 3.2f * dp, p)

        val cx = w / 2f
        p.strokeWidth = 1.5f * dp
        if (!send) {
            p.color = m3.signalInk
            c.drawLine(cx, 8.5f * dp, cx, 16.5f * dp, p)
            c.drawLine(cx - 3.4f * dp, 13.5f * dp, cx, 16.8f * dp, p)
            c.drawLine(cx + 3.4f * dp, 13.5f * dp, cx, 16.8f * dp, p)
            p.color = m3.onSurfaceVariant
            c.drawLine(cx - 5f * dp, 20f * dp, cx + 5f * dp, 20f * dp, p)
        } else {
            p.color = m3.onSurface
            c.drawLine(cx, 17.5f * dp, cx, 9.2f * dp, p)
            c.drawLine(cx - 3.4f * dp, 12.4f * dp, cx, 9f * dp, p)
            c.drawLine(cx + 3.4f * dp, 12.4f * dp, cx, 9f * dp, p)
            p.style = Paint.Style.FILL
            p.color = m3.on
            c.drawCircle(r - 4.5f * dp, b - 5f * dp, 2.3f * dp, p)
        }
    }
