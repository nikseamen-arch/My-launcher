package dev.vulcanlauncher.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectCallTest {
    @Test
    fun onlyACallNeedsThePermission() {
        assertTrue(placesCall("android.intent.action.CALL"))
        assertFalse(placesCall("android.intent.action.DIAL"))
        assertFalse(placesCall("android.intent.action.VIEW"))
        assertFalse(placesCall(null))
    }
}
