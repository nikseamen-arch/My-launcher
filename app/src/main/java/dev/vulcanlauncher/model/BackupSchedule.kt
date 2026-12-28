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

/** One of the launcher's backups found in a folder: its [text] and when the file was written (ms, 0 unknown). */
class FolderBackup(val text: String, val at: Long)

/** Whether [text] is one of this launcher's backups; anything else in a file of that name is nothing to keep. */
fun isBackup(text: String) = runCatching { JSONObject(text).optString("format").startsWith("vulcan-backup") }
    .getOrDefault(false)

/** The backups in [there] that hold a setup none of [inside] does: writing over them would lose it. */
fun foreignBackups(there: List<FolderBackup>, inside: List<String>): List<FolderBackup> {
    val known = inside.map(::backupIdentity).toSet()
    return there.filter { isBackup(it.text) && backupIdentity(it.text) !in known }
}
