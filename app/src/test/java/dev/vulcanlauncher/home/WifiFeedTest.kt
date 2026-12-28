package dev.vulcanlauncher.home

import dev.vulcanlauncher.model.dataTypeFixes
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiFeedTest {
    @Test
    fun readsAnAnswer() {
        val data =
            parseWifi(
                """{"access":true,"limit":{"total":1000,"used":250,"known":true},"speed":{"rx":5,"tx":6},
                "apps":[{"name":"Chrome","pkg":"com.android.chrome","bytes":10}],"appsTotal":10}""",
            )!!
        assertEquals(listOf(WifiApp("Chrome", "com.android.chrome", 10)), data.apps)
        assertEquals(75, percentLeft(data.limit, data.used))
        assertNull(data.days)
    }

    @Test
    fun readsTheBlockState() {
        val data =
            parseWifi(
                """{"access":true,"limit":{"total":1,"used":0,"known":true},"speed":{"rx":0,"tx":0},
                "apps":[{"name":"Drive","pkg":"a.drive","bytes":1,"fw":"blocked"}],"fw":{"state":"ON","count":1}}""",
            )!!
        assertEquals("blocked", data.apps!!.single().fw)
        assertEquals(WifiFirewall("ON", 1), data.firewall)
    }

    @Test
    fun readsSpeedsAndConnections() {
        val data =
            parseWifi(
                """{"access":true,"live":true,"limit":{"total":1,"used":0,"known":true},"speed":{"rx":0,"tx":0},
                "apps":[{"name":"Claude","pkg":"a","bytes":9,"rate":2100,"conns":3}]}""",
            )!!
        assertEquals(true, data.live)
        assertEquals(2100L to 3, data.apps!!.single().let { it.rate to it.connections })
    }

    @Test
    fun unreadableIsNothing() {
        assertNull(parseWifi(null))
        assertNull(parseWifi("{}"))
    }

    @Test
    fun countsBy1024() {
        assertEquals("512" to 0, byteParts(512, Locale.US))
        assertEquals("1.00" to 2, byteParts(1048576, Locale.US))
        assertEquals("1.95" to 3, byteParts(2000L * 1048576, Locale.US))
        assertEquals(0, percentLeft(100, 300))
    }

    /** A switch missing from DATA_FLAGS is rewritten as text on the next start, and reading it then crashes. */
    @Test
    fun thePageSwitchStaysABoolean() {
        assertEquals(emptyMap<String, Any?>(), dataTypeFixes(mapOf("wifiPage" to true)))
        assertEquals(mapOf("wifiPage" to true), dataTypeFixes(mapOf("wifiPage" to "true")))
    }

    @Test
    fun theListTakesWhatTheOtherBlocksLeave() {
        assertEquals(700, filledHeight(list = 500, room = 2000, content = 1800, min = 100))
        assertEquals(300, filledHeight(list = 700, room = 2000, content = 2400, min = 100))
        assertEquals(100, filledHeight(list = 200, room = 500, content = 900, min = 100))
    }

    @Test
    fun readsOneApplication() {
        val app =
            parseWifiApp(
                """{"ok":true,"rx":5,"tx":6,"today":7,"fw":"free","conns":[{"ip":"1.2.3.4","port":443,"udp":false}]}"""
            )!!
        assertEquals(7L, app.today)
        assertEquals("1.2.3.4", app.connections.single().ip)
        assertNull(parseWifiApp("""{"ok":false}"""))
    }

    @Test
    fun namesThePorts() {
        assertEquals(PortKind.SECURE, portKind(443, true))
        assertEquals(PortKind.NOTIFICATIONS, portKind(5228, false))
        assertEquals(PortKind.OTHER, portKind(8080, false))
    }
}
