package dev.vulcanlauncher

import dev.vulcanlauncher.model.Group
import dev.vulcanlauncher.model.GroupType
import dev.vulcanlauncher.model.SMART_SKIP
import dev.vulcanlauncher.model.SmartCat
import dev.vulcanlauncher.model.SmartOffer
import dev.vulcanlauncher.model.mergedCat
import dev.vulcanlauncher.model.releaseApps
import dev.vulcanlauncher.model.smartCat
import dev.vulcanlauncher.model.smartOffer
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

    @Test
    fun newAppOffers() {
        val mine = listOf(Group("Банки", GroupType.FOLDER, listOf("1", "2", "9")))
        assertEquals(SmartOffer("Банки", true), smartOffer("Финансы", setOf("1", "2"), mine))
        assertEquals(SmartOffer("Финансы", false, listOf("3")), smartOffer("Финансы", setOf("1", "3"), mine))
        assertNull(smartOffer("Финансы", emptySet(), mine))
    }

    @Test
    fun mergesAreFollowed() {
        assertEquals("c", mergedCat("a", mapOf("a" to "b", "b" to "c")))
        assertEquals("a", mergedCat("a", emptyMap()))
        assertEquals("b", mergedCat("a", mapOf("a" to "b", "b" to "a")))
    }
}
