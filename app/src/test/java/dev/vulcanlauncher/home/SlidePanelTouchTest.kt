package dev.vulcanlauncher.home

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlidePanelTouchTest {
    private class Env : HomeTouchEnv {
        var screen = HomeShows.HOME
        var exterior = true
        val gestures = mutableListOf<String>()
        override fun shows() = screen
        override fun overlayOpen() = screen == HomeShows.OVERLAY
        override fun dragPending() = false
        override fun lift() = Unit
        override fun swipeAt(x: Float, y: Float, down: Boolean): (() -> Unit)? = null
        override fun scrollsAt(x: Float, y: Float, dir: Int) = false
        override fun tapsHome(x: Float, y: Float) = exterior
        override fun tapsOverlay(x: Float, y: Float) = exterior
        override fun pullsDrawer() = true
        override fun pullFrom(x: Float, y: Float) = PullFrom.NONE
        override fun pullToSearch() = false
        override fun tabsAt(x: Float, y: Float) = false
        override fun velocity() = floatArrayOf(0f, 0f)
        override fun pull(up: Float, vy: Float, end: Boolean) = Unit
        override fun close(down: Float, vy: Float, end: Boolean) = Unit
        override fun search() = Unit
        override fun tabs(dx: Float, end: Boolean, vx: Float, cancelled: Boolean) = Unit
        override fun gesture(name: String) { gestures += name }
    }

    private fun HomeTouch.tap(time: Long, x: Float = 100f) {
        feed(Touch(MotionEvent.ACTION_DOWN, x, 200f, time))
        feed(Touch(MotionEvent.ACTION_UP, x, 200f, time + 30))
        arbiter.ended(true)
    }

    @Test
    fun doubleTapOnBlankHomeIsRecognizedOnlyOnSecondUp() {
        val env = Env()
        val touch = HomeTouch(env, 8f, 1f)
        touch.tap(1000)
        assertFalse(touch.doubleTapPerformed)
        assertTrue(env.gestures.isEmpty())
        touch.tap(1100)
        assertTrue(touch.doubleTapPerformed)
        assertEquals(listOf("doubleTap"), env.gestures)
    }

    @Test
    fun doubleTapOutsideOpenPanelButNeverInside() {
        val env = Env().apply { screen = HomeShows.OVERLAY }
        val touch = HomeTouch(env, 8f, 1f)
        touch.tap(1000)
        touch.tap(1100)
        assertEquals(listOf("doubleTap"), env.gestures)
        env.exterior = false
        touch.tap(2000)
        touch.tap(2100)
        assertEquals(listOf("doubleTap"), env.gestures)
    }

    @Test
    fun cutoffAndDistantOrLateTapCannotFireDoubleTap() {
        val env = Env()
        val touch = HomeTouch(env, 8f, 1f)
        touch.tap(1000)
        touch.arbiter.cut()
        touch.tap(1100)
        touch.tap(1200, 300f)
        touch.tap(1600, 300f)
        assertTrue(env.gestures.isEmpty())
    }

    @Test
    fun doubleTapSwipeStillHasPriorityOverDrawerPull() {
        val env = Env()
        val touch = HomeTouch(env, 8f, 1f)
        touch.tap(1000)
        touch.feed(Touch(MotionEvent.ACTION_DOWN, 100f, 200f, 1100))
        touch.feed(Touch(MotionEvent.ACTION_MOVE, 100f, 130f, 1150))
        touch.feed(Touch(MotionEvent.ACTION_UP, 100f, 100f, 1200))
        assertEquals(listOf("doubleTapUp"), env.gestures)
    }
}
