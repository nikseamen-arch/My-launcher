package dev.vulcanlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiCardTest {
    private fun found(line: String) = amounts(line).map { line.substring(it) }

    @Test
    fun onlyAmountsOfDataStandOut() {
        assertEquals(listOf("48 МБ"), found("48 МБ за последние 10 минут"))
        assertEquals(listOf("2,4 МБ/с", "3 МБ/с"), found("2,4 МБ/с из 3 МБ/с на телефоне за последние 5 мин"))
        assertEquals(listOf("1.2 GB"), found("Used meanwhile: 1.2 GB"))
        assertEquals(listOf("120\u00A0МБ"), found("За это время ушло 120\u00A0МБ"))
        assertEquals(emptyList<String>(), found("Экран выключен 35 мин"))
        assertEquals(emptyList<String>(), found("Starlink подключён"))
        // A word that only begins like a unit.
        assertEquals(emptyList<String>(), found("5 Больших файлов"))
    }
}
