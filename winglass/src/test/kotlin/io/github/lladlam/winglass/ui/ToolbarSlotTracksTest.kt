package io.github.lladlam.winglass.ui

import org.junit.Assert.*
import org.junit.Test

class ToolbarSlotTracksTest {
    @Test fun unequalWidthsAndGapHaveLogicalPlacementIndependentOfDirection() {
        assertEquals(listOf(0, 52, 156), toolbarSlotOrigins(listOf(44,96,45),8))
        assertEquals(emptyList<Int>(), toolbarSlotOrigins(emptyList(),8))
    }

    @Test fun reversalsKeepMomentumAndReflowSameKeyRatherThanRemountIt() {
        val s = ToolbarSlotTracks()
        val a = s.track("retained")
        assertFalse(a.retarget(55f))
        assertTrue(a.retarget(180f))
        repeat(4) { a.advance(1f/60) }
        val position = a.position
        val speed = a.velocity
        assertTrue(position in 56f..179f && speed > 0f)
        s.retain(listOf("retained", "new"))
        assertSame(a, s.track("retained"))
        assertTrue(a.retarget(55f))
        assertEquals(position, a.position, 0f)
        assertEquals(speed, a.velocity, 0f)
        repeat(90) { a.advance(1f/60) }
        assertTrue(a.settled)
        assertEquals(55f, a.position, .1f)
    }

    @Test fun settlementIsFrameRateIndependentAndDisposedKeysStartFresh() {
        fun track() = ToolbarSlotTrack().apply { retarget(10f); retarget(70f) }
        val a = track()
        val b = track()
        repeat(12) { a.advance(1f/60) }
        repeat(6) { b.advance(1f/30) }
        assertEquals(a.position, b.position, .01f)
        val s = ToolbarSlotTracks()
        val former = s.track("menu")
        s.retain(emptyList())
        assertNotSame(former,s.track("menu"))
    }
}
