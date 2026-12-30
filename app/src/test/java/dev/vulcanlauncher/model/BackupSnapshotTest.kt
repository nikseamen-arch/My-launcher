package dev.vulcanlauncher.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSnapshotTest {
    private fun snapshot(first: String = "current", second: String = "older") =
        backupSnapshotDigest(listOf("auto-backup.json" to first.toByteArray(), "auto-backup-1.json" to second.toByteArray()))

    @Test
    fun sameTimestampDifferentBytesStillCopies() {
        val before = snapshot()
        assertTrue(sameBackupSnapshot(1000, before, 1000, snapshot()))
        assertFalse(sameBackupSnapshot(1000, before, 1000, snapshot(first = "changed")))
        assertFalse(sameBackupSnapshot(1000, before, 1000, snapshot(second = "adopted")))
        assertFalse(sameBackupSnapshot(1000, before, 1000, backupSnapshotDigest(listOf("auto-backup.json" to "current".toByteArray()))))
    }

    @Test
    fun failedOldOrMissingMarkerRetries() {
        val digest = snapshot()
        assertFalse(sameBackupSnapshot(-1, digest, 0, digest))
        assertFalse(sameBackupSnapshot(1000, null, 1000, digest))
        assertFalse(sameBackupSnapshot(1000, digest, 1001, digest))
        assertTrue(BACKUP_FOLDER_DIGEST in PASSING_STATE)
        assertFalse(restoredKey("data", BACKUP_FOLDER_DIGEST))
        assertTrue(BACKUP_FOLDER_DIGEST in KEPT_ON_RESTORE.getValue("data"))
    }
}
