package dev.vulcanlauncher

import dev.vulcanlauncher.model.Box
import dev.vulcanlauncher.model.cutOut
import dev.vulcanlauncher.model.detectTarget
import dev.vulcanlauncher.model.pickBox
import dev.vulcanlauncher.model.topEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherShapeTest {
    private val id = "0123456789abcdef0123456789abcdef"

    @Test
    fun detectorAddress() {
        assertEquals(
            "https://api.cloudflare.com/client/v4/accounts/$id/ai/run/@cf/facebook/detr-resnet-50",
            detectTarget("https://api.cloudflare.com/client/v4/accounts/$id/ai/v1"),
        )
        assertEquals(
            "https://gateway.ai.cloudflare.com/v1/acc/gw/workers-ai/@cf/facebook/detr-resnet-50",
            detectTarget("https://gateway.ai.cloudflare.com/v1/acc/gw/compat/chat/completions"),
        )
        assertNull(detectTarget("https://example.com/compat"))
    }

    @Test
    fun carBeatsABiggerThing() {
        val body =
            """{"result":[{"label":"person","score":0.9,"box":{"xmin":0,"ymin":0,"xmax":90,"ymax":90}},
            {"label":"car","score":0.8,"box":{"xmin":1,"ymin":2,"xmax":30,"ymax":20}}]}"""
        assertEquals("car", pickBox(body)?.label)
        assertNull(pickBox("{}"))
    }

    @Test
    fun cutsABrightShapeFromADarkGround() {
        val pixels = IntArray(100 * 100) { if (it % 100 in 30..69 && it / 100 in 40..69) -1 else 0xFF000000.toInt() }
        val outline = cutOut(pixels, 100, 100, Box(25, 35, 75, 75, "car"))
        assertNotNull(outline)
        val xs = outline!!.filterIndexed { i, _ -> i % 2 == 0 }
        assertEquals(0.30f, xs.min(), 0.02f)
        assertEquals(0.70f, xs.max(), 0.02f)
    }

    @Test
    fun topOfASquare() {
        val top = topEdge(floatArrayOf(0.25f, 0.5f, 0.75f, 0.5f, 0.75f, 0.9f, 0.25f, 0.9f), 4)
        assertTrue(top[0].isNaN())
        assertEquals(0.5f, top[1], 0.001f)
    }
}
