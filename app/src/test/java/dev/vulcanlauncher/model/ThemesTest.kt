package dev.vulcanlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemesTest {
    @Test
    fun readyThemesHoldOnlyValuesTheirSettingsTake() {
        for ((name, values) in READY_THEMES) for ((k, v) in values) {
            assertTrue("$name $k", k in THEME_STORED)
            assertTrue("$name $k=$v", LOOKS_BY_KEY.getValue(k.removePrefix("inner.")).accepts(v))
        }
    }

    @Test
    fun everyThemeIsALookOfItsOwn() {
        for ((i, a) in READY_THEMES.withIndex()) for ((j, b) in READY_THEMES.withIndex())
            assertEquals(i == j, sameLook(a.second, b.second))
    }

    /** What an owner fixed or never sees isn't changed behind their back. */
    @Test
    fun themesLeaveFixedSettingsAlone() {
        assertEquals(emptySet<String>(), THEME_KEYS.toSet() intersect HIDDEN_SETTINGS)
        assertTrue(THEME_KEYS.all { it in LOOKS_BY_KEY })
    }

    @Test
    fun aMissingValueIsTheDefault() {
        assertTrue(sameLook(emptyMap(), mapOf("labels" to "on", "inner.labels" to "on")))
        assertFalse(sameLook(emptyMap(), mapOf("inner.labels" to "off")))
    }

    @Test
    fun savedThemesComeBackAsTheyWere() {
        val saved = listOf(LookTheme("Mine", READY_THEMES[0].second), LookTheme("Plain", emptyMap()))
        assertEquals(saved, themesFromJson(themesToJson(saved)))
        assertEquals(emptyList<LookTheme>(), themesFromJson("not a list"))
        assertEquals(emptyList<LookTheme>(), themesFromJson(null))
    }

    /** From a backup edited by hand. */
    @Test
    fun badSavedValuesAreDropped() {
        val text =
            """[{"name":"A","values":{"labels":"off","shape":"nope","cols":"9"}},{"name":" ","values":{}},""" +
                """{"name":"A","values":{}},7]"""
        assertEquals(
            listOf(LookTheme("A", mapOf("labels" to "off")), LookTheme("A 2", emptyMap())),
            themesFromJson(text),
        )
    }
}
