package dev.vulcanlauncher.model

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupScheduleTest {
    private val zone = ZoneId.of("Asia/Riyadh")

    private fun at(year: Int, month: Int, day: Int) =
        ZonedDateTime.of(year, month, day, 13, 10, 0, 0, zone).toInstant().toEpochMilli()

    private fun backup(page: Int, launches: Int = 0) =
        """{"format":"vulcan-backup-2","home":{"items":[{"page":$page}]},"data":{"launches":{"a/b/0":$launches}}}"""

    @Test
    fun theNextBackupIsADayAWeekOrAMonthLater() {
        val last = at(2026, 12, 28)
        assertEquals(at(2026, 12, 29), BackupEvery.DAY.after(last, zone))
        assertEquals(at(2027, 1, 4), BackupEvery.WEEK.after(last, zone))
        assertEquals(at(2027, 1, 28), BackupEvery.MONTH.after(last, zone))
        // A month with no such day ends sooner, it doesn't run into the next one.
        assertEquals(at(2027, 2, 28), BackupEvery.MONTH.after(at(2027, 1, 31), zone))
    }

    @Test
    fun anUnknownIntervalIsEveryDay() {
        assertEquals(BackupEvery.DAY, BackupEvery.of(null))
        assertEquals(BackupEvery.DAY, BackupEvery.of("hour"))
        for (every in BackupEvery.entries) assertEquals(every, BackupEvery.of(every.key))
    }

    @Test
    fun aCopyByHandReachesTheFolderWithTheScheduleOff() {
        assertTrue(copiesToFolder(byHand = true, on = false))
        assertTrue(copiesToFolder(byHand = false, on = true))
        assertFalse(copiesToFolder(byHand = false, on = false))
    }

    @Test
    fun onlyCopiesTheLauncherLacksAreForeign() {
        val there = listOf(backup(1, launches = 5), backup(2), "cut sho", "{}").map { FolderBackup(it, 0) }
        // Its own copy, though apps were opened since, and files that are no backup: nothing to ask about.
        assertEquals(listOf(backup(2)), foreignBackups(there, listOf(backup(1))).map { it.text })
        assertTrue(foreignBackups(there, listOf(backup(2), backup(1))).isEmpty())
        // After a new install, all of them.
        assertEquals(2, foreignBackups(there, emptyList()).size)
    }
}
