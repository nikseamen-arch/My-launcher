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
        // Its own copy, though apps were opened since, is nothing to ask about; a damaged file is, and says so.
        assertEquals(listOf(backup(2), "cut sho", "{}"), foreignBackups(there, listOf(backup(1))).map { it.text })
        assertEquals(listOf(null, null), foreignBackups(there, listOf(backup(2), backup(1))).map { it.holds })
        // After a new install, all of them.
        assertEquals(4, foreignBackups(there, emptyList()).size)
        assertTrue(foreignBackups(listOf(FolderBackup(" ", 0)), emptyList()).isEmpty())
    }

    @Test
    fun foundCopiesTakeTheirPlaceWithoutPushingOutTheRest() {
        val (a, b, c, d) = listOf(1, 2, 3, 4).map { backup(it) }
        // Room for one more: the newest inside, the found one, and the newer of the older ones.
        assertEquals(listOf(a, d, b), adoptedBackups(listOf(a, b, c), listOf(d), 3))
        assertEquals(listOf(a, d), adoptedBackups(listOf(a), listOf(d), 3))
        assertEquals(listOf(a, b, c), adoptedBackups(listOf(a), listOf(b, c, d), 3))
        assertEquals(listOf(b, c, d), adoptedBackups(emptyList(), listOf(b, c, d), 3))
        // The same setup, launches aside, takes one place.
        assertEquals(listOf(a, d, b), adoptedBackups(listOf(a, b), listOf(backup(1, launches = 3), d), 3))
    }

    @Test
    fun aCopyTellsWhatIsInIt() {
        val items =
            listOf(
                Item(0, 0, 0, 4, 2, pkg = "p", cls = "W", widgetId = 5),
                Item(1, 0, 0, pkg = "a", cls = "A"),
                Item(-1, 0, 0, pkg = "b", cls = "B"),
            )
        val text = readableBackup(mapOf("cols" to "6"), items, 1, emptyMap(), emptyList(), 3, 1) { "" }.toString()
        val holds = backupHolds(text)!!
        assertEquals(listOf(3, 2, 1, 6), listOf(holds.pages, holds.icons, holds.widgets, holds.cols))
        assertEquals(listOf("a", "b"), holds.first.map { it.pkg })
        assertEquals(null, backupHolds(text.dropLast(40)))
        assertEquals(null, backupHolds(""))
        // With the format's name but no home in it, there is nothing to restore: it takes no place among the copies.
        val empty = FolderBackup("""{"format":"vulcan-backup-2"}""", 0)
        assertTrue(isBackup(empty.text))
        assertEquals(listOf(text), restorable(listOf(empty, FolderBackup(text, 0))).map { it.text })
    }
}
