package dev.vulcanlauncher.home

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class ToolsPageTest {
    @Test fun missingNewsFallsBackWithoutChangingChoice() {
        assertEquals("tools", toolsPageContent("news", false))
        assertEquals("news", toolsPageContent("news", true))
        assertEquals("on", toolsPageContent("on", false))
        assertEquals("off", toolsPageContent("off", true))
    }

    @Test fun monthStartsOnLocaleWeekdayAndKeepsLeapDay() {
        val dates = toolsMonthDates(YearMonth.of(2028, 2), DayOfWeek.MONDAY)
        assertEquals(42, dates.size)
        assertEquals(LocalDate.of(2028, 1, 31), dates.first())
        assertTrue(dates.contains(LocalDate.of(2028, 2, 29)))
        assertEquals(DayOfWeek.SUNDAY, toolsMonthDates(YearMonth.of(2028, 2), DayOfWeek.SUNDAY).first().dayOfWeek)
    }

    @Test fun tileOrderPreservesRemovalAndOrder() {
        val known = setOf("wifi", "bluetooth", "vpn", "battery", "display")
        assertEquals(listOf("wifi", "bluetooth", "display", "vpn", "battery"), toolsTileOrder(null, known))
        assertEquals(listOf("vpn", "wifi"), toolsTileOrder("vpn,unknown,wifi,vpn", known))
        assertEquals(emptyList<String>(), toolsTileOrder("", known))
    }

    @Test fun dayBoundariesAreHalfOpen() {
        assertTrue(toolsEventOverlaps(0, 15, 10, 20))
        assertTrue(toolsEventOverlaps(10, 10, 10, 20))
        assertFalse(toolsEventOverlaps(0, 10, 10, 20))
        assertFalse(toolsEventOverlaps(20, 21, 10, 20))
        assertFalse(toolsEventOverlaps(20, 20, 10, 20))
    }
}
