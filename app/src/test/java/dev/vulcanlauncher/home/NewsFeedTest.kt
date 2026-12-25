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
}
