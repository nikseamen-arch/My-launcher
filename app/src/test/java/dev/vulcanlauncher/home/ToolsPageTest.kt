package dev.vulcanlauncher.home

import dev.vulcanlauncher.model.Item
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class ToolsPageTest {
    @Test fun missingNewsFallsBackWithoutChangingChoice() {
        assertEquals("tools", toolsPageContent("news", false))
        assertEquals("news", toolsPageContent("news", true))
        assertEquals("tools", toolsPageContent("on", false))
        assertEquals("tools", toolsPageContent("on", true))
        assertEquals("off", toolsPageContent("off", false))
        assertEquals("off", toolsPageContent("off", true))
    }

    @Test fun monthStartsOnLocaleWeekdayAndKeepsLeapDay() {
        val dates = toolsMonthDates(YearMonth.of(2028, 2), DayOfWeek.MONDAY)
        assertEquals(42, dates.size)
        assertEquals(LocalDate.of(2028, 1, 31), dates.first())
        assertTrue(dates.contains(LocalDate.of(2028, 2, 29)))
        assertEquals(DayOfWeek.SUNDAY, toolsMonthDates(YearMonth.of(2028, 2), DayOfWeek.SUNDAY).first().dayOfWeek)
    }

    @Test fun sizeAndSectionDefaultsAndPersistence() {
        val defaults = toolsConfig(null, null)
        assertEquals("medium", defaults.size)
        assertTrue(defaults.shows("calendar"))
        assertTrue(defaults.shows("widgets"))
        assertFalse(defaults.shows("contacts"))
        assertEquals("mini", toolsConfig("mini", "media,widgets,unknown").size)
        assertFalse(toolsConfig("maxi", "media,widgets").shows("widgets"))
        assertTrue(toolsConfig("bad", "").shows("contacts"))
        assertEquals("medium", toolsConfig("bad", "").size)
    }

    @Test fun miniWeekCrossesYearAndMonthSizesStayStable() {
        val day = LocalDate.of(2026, 12, 30)
        val week = toolsDates(day, DayOfWeek.MONDAY, "mini")
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 28), week.first())
        assertEquals(LocalDate.of(2027, 1, 3), week.last())
        assertEquals(42, toolsDates(day, DayOfWeek.MONDAY, "medium").size)
        assertEquals(42, toolsDates(day, DayOfWeek.MONDAY, "maxi").size)
    }

    @Test fun customSearchAndAppCardsHonorVisibilityWithoutHidingWidgets() {
        val search = Item(0, 0, 0, action = NOW_SEARCH)
        val apps = Item(0, 0, 0, label = "Calendar", children = listOf(Item(0, 0, 0, pkg = "calendar")))
        val widget = Item(0, 0, 0, widgetId = 9)
        val hidden = toolsConfig("medium", "search,apps")
        assertFalse(hidden.showsCard(search))
        assertFalse(hidden.showsCard(apps))
        assertTrue(hidden.showsCard(widget))
        assertFalse(hidden.shows("apps"))

        val searchOnly = toolsConfig("medium", "apps,widgets")
        assertTrue(searchOnly.showsCard(search))
        assertFalse(searchOnly.showsCard(apps))
        assertFalse(searchOnly.showsCard(widget))

        val restored = toolsConfig("medium", "")
        assertTrue(restored.showsCard(search))
        assertTrue(restored.showsCard(apps))
        assertTrue(restored.showsCard(widget))
    }

    @Test fun dayBoundariesAreHalfOpen() {
        assertTrue(toolsEventOverlaps(0, 15, 10, 20))
        assertTrue(toolsEventOverlaps(10, 10, 10, 20))
        assertFalse(toolsEventOverlaps(0, 10, 10, 20))
        assertFalse(toolsEventOverlaps(20, 21, 10, 20))
        assertFalse(toolsEventOverlaps(20, 20, 10, 20))
    }

    @Test
    fun frequentAppsHaveTheirOwnSwitch() {
        val onlyFrequent = toolsConfig("medium", toolsHiddenValue(listOf("frequent")))
        assertFalse(onlyFrequent.shows("frequent"))
        assertTrue(onlyFrequent.shows("apps"))
        val onlyApps = toolsConfig("medium", toolsHiddenValue(listOf("apps")))
        assertTrue(onlyApps.shows("frequent"))
        assertFalse(onlyApps.shows("apps"))
        // Saved before the switch was split: "apps" hid both, and still does.
        assertFalse(toolsConfig("medium", "apps").shows("frequent"))
        assertTrue(toolsConfig("medium", "media").shows("frequent"))
        assertTrue(toolsConfig(null, null).shows("frequent"))
    }
}
