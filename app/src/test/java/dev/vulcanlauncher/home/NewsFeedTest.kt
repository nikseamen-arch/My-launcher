package dev.vulcanlauncher.home

import org.junit.Assert.assertEquals
import org.junit.Test

class NewsFeedTest {
    @Test
    fun readsStoriesAndPicksSummaries() {
        val items = (1..5).joinToString(",") { """{"id":"$it","title":"t$it","summary":"${if (it == 3) "" else "s"}"}""" }
        val stories = parseFeed("""{"items":[$items]}""")
        assertEquals(5, stories.size)
        assertEquals(listOf("2", "4", "5"), summaryStories(stories).map { it.id })
        assertEquals(null, stories.first().read)
        assertEquals(true, parseFeed("""{"items":[{"id":"1","title":"t","read":true}]}""").first().read)
        assertEquals(emptyList<Story>(), parseFeed("oops"))
        assertEquals(emptyList<Story>(), parseFeed(null))
    }

    @Test
    fun digestStandsInForTheSummary() {
        val stories =
            parseFeed(
                """{"items":[{"id":"1","title":"t"},{"id":"2","title":"t","summary":"s","digest":"d","digestType":"ai"},""" +
                    """{"id":"3","title":"t","digest":"start","digestType":"excerpt"}]}"""
            )
        assertEquals(listOf("d"), summaryStories(stories).map { it.brief })
        assertEquals("start", stories[2].digest)
        assertEquals("", stories[0].digest)
    }

    @Test
    fun lampSaysWhetherTheFirstStoriesAreReady() {
        val now = 1_800_000_000_000L
        val fine = NewsState(true, 10, 10, false, now - 10 * 60_000L, 30, "")
        assertEquals(NewsLamp.GREEN, newsLamp(fine, now))
        assertEquals(NewsLamp.GREEN, newsLamp(fine.copy(problem = "wifi"), now))
        assertEquals(NewsLamp.YELLOW, newsLamp(fine.copy(busy = true), now))
        assertEquals(NewsLamp.YELLOW, newsLamp(fine.copy(ready = 4), now))
        assertEquals(NewsLamp.RED, newsLamp(fine.copy(ready = 4, problem = "worker"), now))
        assertEquals(NewsLamp.GREEN, newsLamp(fine.copy(digest = false, ready = 0), now))
        assertEquals(NewsLamp.RED, newsLamp(fine.copy(updated = now - 61 * 60_000L), now))
        assertEquals(NewsLamp.GREEN, newsLamp(fine.copy(updated = now - 61 * 60_000L, interval = 60), now))
        assertEquals(NewsLamp.RED, newsLamp(fine.copy(updated = 0), now))
    }

    @Test
    fun readsTheState() {
        assertEquals(null, parseNewsState("""{"items":[]}"""))
        assertEquals(null, parseNewsState("oops"))
        val state = parseNewsState("""{"items":[],"state":{"digest":true,"ready":2,"total":10,"updated":5,"problem":"limit"}}""")
        assertEquals(NewsState(true, 2, 10, false, 5, 30, "limit"), state)
    }
}
