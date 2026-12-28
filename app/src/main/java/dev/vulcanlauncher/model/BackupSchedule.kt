package dev.vulcanlauncher.model

import java.time.Instant
import java.time.ZoneId
import org.json.JSONObject

/** How often a backup is made by itself, as stored under [BACKUP_EVERY]. */
enum class BackupEvery(val key: String) {
    DAY("day"),
    WEEK("week"),
    MONTH("month");

    /** When the backup after one made at [last] (ms) is due: the same time a day, a week or a calendar month later. */
    fun after(last: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val at = Instant.ofEpochMilli(last).atZone(zone)
        return when (this) {
            DAY -> at.plusDays(1)
            WEEK -> at.plusWeeks(1)
            MONTH -> at.plusMonths(1)
        }.toInstant().toEpochMilli()
    }

    companion object {
        /** Anything but a known interval is every day, as it was before there was a choice. */
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: DAY
    }
}

/** What [Store.backupNow] managed: nothing, the copy inside, both copies, or the one inside but not the folder's. */
enum class BackupMade {
    FAILED,
    INSIDE,
    BOTH,
    NOT_IN_FOLDER,
}

/** Whether a copy goes to the folder too: one made [byHand] always does, one by the schedule only with it [on]. */
fun copiesToFolder(byHand: Boolean, on: Boolean) = byHand || on

/**
 * One of the launcher's files found in a folder: its [text], when it was written (ms, 0 unknown) and its place among
 * the copies ([slot], 0 the newest).
 */
class FolderBackup(val text: String, val at: Long, val slot: Int = 0) {
    /** What is in it, or null when home can't be restored from it: the file is damaged. */
    val holds: BackupHolds? by lazy { backupHolds(text) }
}

/** The folded home a backup holds: enough to tell one copy from another. [first]: the page that opens, and the dock. */
class BackupHolds(
    val pages: Int,
    val icons: Int,
    val widgets: Int,
    val cols: Int,
    val rows: Int,
    val first: List<Item>,
)

/** What backup [text] holds, or null when it has no home that can be restored. */
fun backupHolds(text: String): BackupHolds? = runCatching {
    val files = decodeBackup(text).value?.first ?: return null
    val layout = files["layout"] ?: return null
    val items = itemsFromJson(layout.getValue("items"))
    val sub = layout["sub"]?.toIntOrNull() ?: 1
    fun size(key: String) = choiceOf(key)!!.intOf(files["looks"]?.get(key)) * sub
    val page = layout["defaultPage"]?.toIntOrNull() ?: 0
    val (widgets, icons) = items.partition { it.isWidget || it.isWidgetSlot || it.isClock }
    BackupHolds(
        layout["pages"]?.toIntOrNull() ?: 1,
        icons.size,
        widgets.size,
        size("cols"),
        size("rows"),
        items.filter { it.page == page || isDock(it.page) },
    )
}
    .getOrNull()

/** Whether [text] is one of this launcher's backups; anything else in a file of that name is nothing to keep. */
fun isBackup(text: String) = runCatching { JSONObject(text).optString("format").startsWith("vulcan-backup") }
    .getOrDefault(false)

/**
 * What in [there] must not be written over unasked: backups of a setup none of [inside] holds, and files that hold
 * something but no longer read as a backup.
 */
fun foreignBackups(there: List<FolderBackup>, inside: List<String>): List<FolderBackup> {
    val known = inside.map(::backupIdentity).toSet()
    return there.filter { it.text.isNotBlank() && (!isBackup(it.text) || backupIdentity(it.text) !in known) }
}

/** Those of [found] that home can be restored from; any other would only push out one that is good. */
fun restorable(found: List<FolderBackup>) = found.filter { it.holds != null }

/**
 * The copies kept once [found] of a folder are taken in: the newest of [inside], then the found ones, then the older
 * ones inside while there is room. Both newest first.
 */
fun adoptedBackups(inside: List<String>, found: List<String>, slots: Int): List<String> =
    (inside.take(1) + found + inside.drop(1)).distinctBy(::backupIdentity).take(slots)
