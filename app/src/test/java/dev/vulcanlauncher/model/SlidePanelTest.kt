package dev.vulcanlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidePanelTest {
    @Test
    fun automaticSelectionIsReadOnlyAndExcludesDockAndWidgets() {
        val a = Item(0, 0, 2, pkg = "a", cls = "A")
        val b = Item(0, 1, 1, pkg = "b", cls = "B")
        val items = listOf(a, b, Item(-1, 0, 0, pkg = "dock", cls = "D"), Item(0, 0, 0, widgetId = 4))
        assertEquals(listOf(b.appKey, a.appKey), slideKeys("auto", items))
        assertEquals(listOf(a.appKey), slideKeys(a.appKey, items))
        assertEquals(emptyList<String>(), slideKeys("", items))
        assertEquals(4, items.size)
    }

    @Test
    fun autoFitsCapacityAndSkipsUnavailableButManualSelectionSurvivesResize() {
        val items = (0 until 30).map { Item(0, it, 0, pkg = "app$it", cls = "A") }
        val candidates = items.map { it.appKey }
        val chosen = slideKeys("auto", items, 10) { it != candidates[1] }
        assertEquals(candidates.filterNot { it == candidates[1] }.take(10), chosen)
        assertEquals(27, slideKeys("auto", items, 99).size)
        val saved = candidates.take(20).joinToString(",")
        assertEquals(candidates.take(20), slideKeys(saved, items, 5) { false })
        assertEquals(candidates.take(20), slideKeys(saved, items, 20))
        assertEquals(30, items.size)
    }

    @Test
    fun onlyConfirmedRemovalsFreePickerSlotsAndKeepProfileAndOrder() {
        val keys = listOf("first/A/0", "removed/A/0", "removed/A/10", "paused/A/10", "last/A/0")
        val kept = pruneSlideKeys(keys) { it.pkg == "removed" && it.user == 0L }
        assertEquals(listOf("first/A/0", "removed/A/10", "paused/A/10", "last/A/0"), kept)
        assertEquals(keys, pruneSlideKeys(keys) { false })
        val full = (0 until SLIDE_MAX_APPS).map { "app$it/A/0" }
        val room = pruneSlideKeys(full) { it.pkg == "app7" }
        assertEquals(SLIDE_MAX_APPS - 1, room.size)
        assertEquals(full.filterNot { it == "app7/A/0" }, room)
        assertTrue(slideAppsValid((room + "new/A/0").joinToString(",")))
    }

    @Test
    fun savedIconsRemainVisibleDuringDragAndResizeEvenWithoutZoom() {
        for (enabled in listOf(false, true))
            for (dock in listOf(false, true))
                for (normal in listOf(false, true))
                    for (dragging in listOf(false, true))
                        for (resizing in listOf(false, true)) {
                            assertEquals(
                                enabled && dock && normal && !dragging && !resizing,
                                slideHidesIcons(enabled, dock, normal, dragging, resizing),
                            )
                        }
    }

    @Test
    fun validatesRestoredSelectionAndLimitsGrid() {
        assertTrue(slideAppsValid("auto"))
        assertTrue(slideAppsValid("a/A/0,b/B/0"))
        assertFalse(slideAppsValid("a/A/0,a/A/0"))
        assertFalse(slideAppsValid("bad"))
        assertFalse(slideAppsValid((0..27).joinToString(",") { "a/A$it/0" }))
        assertEquals(10, slideCapacity(2, 5))
        assertEquals(27, slideCapacity(999, 999))
    }

    @Test
    fun everyPanelSettingHasItsOwnFoldProfile() {
        val keys = LOOKS.filter { it.key.startsWith("slide") }.map { it.key }
        assertEquals(9, keys.size)
        for (key in keys) {
            assertEquals(key, screenKey(false, key))
            assertEquals("inner.$key", screenKey(true, key))
        }
    }

    @Test
    fun countsOnlyDistinctNotifiedPanelAppsAndCapsDisplay() {
        val apps = listOf("a/main", "a/alias", "b/main", "a#2/main", "c/main")
        val notices = slideNotifications(apps, { it.substringBefore('/') }) {
            mapOf("a" to 3, "a#2" to 2, "c" to 101)[it] ?: 0
        }
        assertEquals(listOf("a/main" to 3, "a#2/main" to 2, "c/main" to 101), notices)
        assertEquals(106, slideNoticeTotal(notices.map { it.second }))
        assertEquals("99+", slideNoticeNumber(106))
        assertEquals("3", slideNoticeNumber(3))
        assertEquals(Int.MAX_VALUE, slideNoticeTotal(listOf(Int.MAX_VALUE, 2)))
    }

    @Test
    fun panelFitsAboveBottomDockAndBesideSideDock() {
        assertEquals(SlideBounds(10, 516, 380, 180),
            slideBounds(10, 30, 390, 790, 0, 700, false, 640, 180, 4))
        assertEquals(SlideBounds(56, 210, 640, 180),
            slideBounds(10, 30, 790, 390, 700, 0, true, 640, 180, 4))
        assertNull(slideBounds(10, 30, 390, 790, 0, 20, false, 640, 180, 4))
    }
}
