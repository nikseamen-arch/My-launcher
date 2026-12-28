package dev.vulcanlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CardPlaceTest {
    @Test
    fun theBottomUnlessChosen() {
        for (key in listOf(null, "", "left")) assertEquals(CardPlace.BOTTOM, CardPlace.of(key))
        for (place in CardPlace.entries) assertEquals(place, CardPlace.of(place.key))
    }

    @Test
    fun aCardFillsTheFoldedScreenOnly() {
        assertEquals(1008, cardWidth(1008, 3f))
        assertEquals(1260, cardWidth(2000, 3f))
        assertEquals(0, cardWidth(-5, 3f))
    }
}
