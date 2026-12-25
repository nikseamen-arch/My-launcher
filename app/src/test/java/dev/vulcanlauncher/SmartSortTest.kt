package dev.vulcanlauncher

import dev.vulcanlauncher.model.Group
import dev.vulcanlauncher.model.GroupType
import dev.vulcanlauncher.model.SMART_SKIP
import dev.vulcanlauncher.model.SmartCat
import dev.vulcanlauncher.model.releaseApps
import dev.vulcanlauncher.model.smartCat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartSortTest {
    @Test
    fun manualThenKnownThenGuess() {
        assertEquals(SmartCat.FINANCE, smartCat("finance", "com.openai.chatgpt", null))
        assertNull(smartCat(SMART_SKIP, "com.openai.chatgpt", null))
        assertEquals(SmartCat.AI, smartCat(null, "com.openai.chatgpt", 7))
        assertEquals(SmartCat.PRODUCTIVITY, smartCat(null, "com.microsoft.office.word", null))
        assertEquals(SmartCat.MEDIA, smartCat(null, "x.y", 1))
        assertNull(smartCat(null, "x.y", null))
    }

    @Test
    fun releasedAppsLeaveTheirFolders() {
        val folders =
            listOf(Group("A", GroupType.FOLDER, listOf("1")), Group("B", GroupType.FOLDER, listOf("2", "3")))
        assertEquals(listOf(Group("B", GroupType.FOLDER, listOf("3"))), releaseApps(folders, setOf("1", "2")))
    }
}
