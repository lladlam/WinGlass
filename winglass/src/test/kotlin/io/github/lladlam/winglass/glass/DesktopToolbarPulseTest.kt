package io.github.lladlam.winglass.glass

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class DesktopToolbarPulseTest {
    @Test fun pulseHasDistinctPhysicalAxesAndReturnsToRest() {
        val p = DesktopToolbarPulse()
        assertEquals(DesktopToolbarContour(),p.pose(120f,44f))
        p.trigger()
        p.measuredOffsets(mapOf("a" to 0), mapOf("a" to 24),1f)
        val frames = (1..120).map { p.step(1/120f); p.pose(120f,44f) }
        assertTrue(frames.any { it.xScale > 1.04f && it.yScale > 1.05f })
        assertTrue(frames.any { abs(it.xScale-it.yScale) > .03f })
        assertTrue(frames.any { it.kickDp > 1f })
        assertTrue(frames.all { it.xScale in .8f..1.14f })
        repeat(240) { p.step(1/120f) }
        assertEquals(DesktopToolbarContour(), p.pose(120f,44f))
    }

    @Test fun onlyGlassRectanglesAreTransformedAndRtlMirrorsKick() {
        val original = listOf(Rect(0f,0f,40f,44f),Rect(48f,0f,88f,44f))
        val pose = DesktopToolbarContour(1.2f,1.1f,2f)
        val forward = desktopToolbarPulseRects(original,pose,2f,false)
        val reverse = desktopToolbarPulseRects(original,pose,2f,true)
        assertEquals(8f,forward[0].center.x-reverse[0].center.x,.0001f)
        assertEquals(48f,forward[0].width,.0001f)
        assertEquals(48.4f,forward[0].height,.0001f)
        assertEquals(Rect(0f,0f,40f,44f),original[0])
    }

    @Test fun interruptionAndReduceMotionSnapDoNotLeakAKick() {
        val p = DesktopToolbarPulse()
        p.trigger(); p.measuredOffsets(mapOf("a" to 0),mapOf("a" to 200),1f); p.step(.07f)
        p.trigger(); p.measuredOffsets(mapOf("old" to 0),mapOf("new" to 200),1f)
        p.snap()
        assertTrue(p.settled)
        assertEquals(DesktopToolbarContour(),p.pose(200f,44f))
    }
}
