package dev.vulcanlauncher.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowMediaTest {
    @Test
    fun onlyThePageOfCardsFollowsTheMusic() {
        assertTrue(mediaMoved(cards = true, shown = null, playing = "player:1"))
        assertFalse(mediaMoved(cards = true, shown = "player:1", playing = "player:1"))
        // The news and Wi-Fi pages show no music, whatever plays.
        assertFalse(mediaMoved(cards = false, shown = null, playing = "player:1"))
    }
}
