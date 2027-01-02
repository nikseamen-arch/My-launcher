package dev.vulcanlauncher.home

import dev.vulcanlauncher.model.Group
import dev.vulcanlauncher.model.GroupType
import dev.vulcanlauncher.model.Item
import dev.vulcanlauncher.model.appsInFoldersOnly
import dev.vulcanlauncher.model.choiceOf
import dev.vulcanlauncher.model.filledFolder
import dev.vulcanlauncher.model.labelOrder
import dev.vulcanlauncher.model.withoutApp
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderToolsTest {
    @Test
    fun appsArePutInOrderOnceAndBack() {
        val own = listOf("Zoom", "Почта", "Банк", "Alpha")
        val used = mapOf("Alpha" to 9, "Банк" to 2, "Zoom" to 2)
        fun put(now: List<String>, by: FolderOrder) =
            folderArranged(now, own, by, { it }, { used[it] ?: 0 }, labelOrder(Locale("ru")))
        val az = put(own, FolderOrder.AZ)
        assertEquals(listOf("Банк", "Почта", "Alpha", "Zoom"), az)
        // The most launched first, equal ones by name, never launched ones last.
        assertEquals(listOf("Alpha", "Банк", "Zoom", "Почта"), put(az, FolderOrder.USED))
        assertEquals(own, put(az, FolderOrder.OWN))
        // One added meanwhile stays, one gone meanwhile stays gone.
        assertEquals(listOf("Zoom", "Банк", "New"), put(listOf("New", "Банк", "Zoom"), FolderOrder.OWN))
    }

    private fun app(name: String, page: Int = 0, x: Int = 0, y: Int = 0) = Item(page, x, y, pkg = name, cls = "M")

    private fun folder(name: String, x: Int, vararg apps: String) =
        Item(0, x, 0, folder = true, label = name, children = apps.map { app(it) })

    @Test
    fun moreColumnsTakeSmallerIcons() {
        // 64 dp icons in 296: four fit, five and six at the size that lets them.
        assertEquals(64, fitFolderIcon(64, 296, 4, 8, 36))
        assertEquals(51, fitFolderIcon(64, 296, 5, 8, 36))
        assertEquals(41, fitFolderIcon(64, 296, 6, 8, 36))
        // Never so small that they can't be hit, and never larger than asked for.
        assertEquals(36, fitFolderIcon(64, 100, 6, 8, 36))
        assertEquals(32, fitFolderIcon(32, 100, 6, 8, 36))
        for (n in listOf(4, 5, 6)) {
            val icon = fitFolderIcon(64, 296, n, 8, 36)
            assertEquals(n, folderGrid(20, icon + 36, icon + 8, 296, n).first)
        }
    }

    @Test
    fun offeredGridsAreValuesOfTheSettings() {
        for ((c, r) in folderGrids(wide = true)) {
            assertTrue("$c", c.toString() in choiceOf("folderCols")!!.values)
            assertTrue("$r", r.toString() in choiceOf("folderRows")!!.values)
        }
        assertTrue(folderGrids(wide = false).all { it.first <= 5 })
    }

    @Test
    fun anAppPutIntoAFolderLeavesItsOldPlace() {
        val dock = app("maps", page = -1)
        val items = listOf(folder("Navi", 0, "a", "b"), app("maps", x = 1), folder("Mine", 2, "maps", "c", "d"), dock)
        val out = movedIntoFolder(items, 0, items[0].children + app("maps")) { it.pkg == "maps" }
        // From the page and from the other folder; the dock keeps its icon.
        assertEquals(listOf("Navi", "Mine", ""), out.map { it.label })
        assertEquals(listOf("a", "b", "maps"), out[0].children.map { it.pkg })
        assertEquals(listOf("c", "d"), out[1].children.map { it.pkg })
        assertEquals(dock, out[2])
    }

    @Test
    fun aFolderLeftWithOneAppIsThatApp() {
        val items = listOf(folder("Navi", 0, "a", "b"), folder("Mine", 2, "maps", "c"), folder("One", 4, "maps"))
        val out = movedIntoFolder(items, 0, items[0].children + app("maps")) { it.pkg == "maps" }
        assertEquals(2, out.size)
        assertFalse(out[1].folder)
        assertEquals("c" to 2, out[1].pkg to out[1].x)
        // The picked folder itself, emptied, goes too.
        assertEquals(2, movedIntoFolder(items, 0, emptyList()) { false }.size)
    }

    @Test
    fun aDrawerFolderTakesAppsFromTheOthers() {
        val groups =
            listOf(
                Group("Navi", GroupType.FOLDER, listOf("a")),
                Group("Mine", GroupType.FOLDER, listOf("b", "c")),
                Group("Work apps", GroupType.TAB, listOf("b")),
            )
        val out = filledFolder(groups, "Navi", listOf("a", "b"))
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("b")), out.map { it.apps })
        // Its apps stand in the folder only.
        assertFalse(out[0].keepInDrawer)
        // An app taken out goes nowhere else.
        assertEquals(listOf("b", "c"), filledFolder(groups, "Navi", emptyList())[1].apps)
        assertEquals(groups, filledFolder(groups, "Gone", listOf("a")))
        assertEquals(listOf(false, false, true), appsInFoldersOnly(groups).map { it.keepInDrawer })
    }

    @Test
    fun aDrawerFolderLeftEmptyStays() {
        val groups = listOf(Group("Games", GroupType.FOLDER, listOf("a")), Group("Tab", GroupType.TAB, listOf("a")))
        val out = withoutApp(groups, "Games", "a")
        assertEquals(listOf("Games", "Tab"), out.map { it.name })
        assertEquals(listOf(emptyList(), listOf("a")), out.map { it.apps })
        assertEquals(listOf("Games"), withoutApp(groups, "Tab", "a").map { it.name })
    }
}
