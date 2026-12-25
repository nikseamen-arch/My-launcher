package dev.vulcanlauncher

import dev.vulcanlauncher.model.AiApp
import dev.vulcanlauncher.model.aiContent
import dev.vulcanlauncher.model.aiFits
import dev.vulcanlauncher.model.aiHeaderOk
import dev.vulcanlauncher.model.aiModelName
import dev.vulcanlauncher.model.aiResults
import dev.vulcanlauncher.model.aiTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAiTest {
    private val gateway = "https://gateway.ai.cloudflare.com/v1/account/news-proxy/compat"

    @Test
    fun onlyCloudflareAiAddresses() {
        assertEquals("$gateway/chat/completions", aiTarget("$gateway/"))
        assertEquals("$gateway/chat/completions", aiTarget("$gateway/chat/completions"))
        val rest = "https://api.cloudflare.com/client/v4/accounts/" + "a".repeat(32) + "/ai/v1"
        assertEquals("$rest/chat/completions", aiTarget(rest))
        assertNull(aiTarget("http://gateway.ai.cloudflare.com/v1/a/b/compat"))
        assertNull(aiTarget("https://example.com/v1/a/b/compat"))
        assertNull(aiTarget("$gateway?x=1"))
        assertEquals("@cf/x", aiModelName(rest, "workers-ai/@cf/x"))
        assertFalse(aiHeaderOk("Authorization", "x"))
        assertTrue(aiHeaderOk("cf-aig-gateway-id", "default"))
    }

    @Test
    fun answersAreChecked() {
        val apps = listOf(AiApp("a", "A"), AiApp("b", "B"), AiApp("c", "C"))
        val content =
            """Sure: {"results":[{"id":0,"category":"tools","confidence":"high"},
            {"id":1,"category":"tools","confidence":"low"},{"id":2,"category":"nonsense","confidence":"high"},
            {"id":9,"category":"tools"},{"id":0,"category":"games"}]}"""
        assertEquals(mapOf("a" to "tools", "b" to "", "c" to ""), aiResults(content, apps))
        assertNull(aiResults("no json", apps))
        assertEquals("OK", aiContent("""{"choices":[{"message":{"content":"OK"}}]}"""))
        assertNull(aiContent("<html>"))
    }

    @Test
    fun dailyLimit() {
        assertTrue(aiFits(0, 1000, 256))
        assertFalse(aiFits(230 * 1024L, 1000, 256))
        assertTrue(aiFits(Long.MAX_VALUE / 2, 1000, 0))
    }
}
