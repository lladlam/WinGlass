package io.github.lladlam.winglass.scaffold

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabSidebarMotionTest {
    private val tabs = Rect(320f, 8f, 580f, 60f)
    private val sidebar = Rect(8f, 8f, 278f, 640f)

    @Test fun wideTabToSidebarUsesIntermediateAndSettlesAtMeasuredDestination() {
        val engine = TabSidebarMotion(false)
        engine.updateGeometry(tabs, sidebar, 1f)
        engine.retarget(true)
        assertTrue(engine.running)
        assertEquals(0, engine.phase)
        repeat(240) { engine.advance(1f / 120f) }
        assertFalse(engine.running)
        assertEquals(sidebar, engine.bounds)
        assertEquals(1f, engine.materialProgress, .001f)
        assertEquals(1f, engine.contentInsetProgress, .001f)
    }

    @Test fun reverseAnActiveMorphStartsAtItsCurrentGeometry() {
        val engine = TabSidebarMotion(false)
        engine.updateGeometry(tabs, sidebar, 1f)
        engine.retarget(true)
        repeat(7) { engine.advance(1f / 60f) }
        val before = engine.bounds
        engine.retarget(false)
        assertEquals(before, engine.bounds)
        repeat(240) { engine.advance(1f / 120f) }
        assertFalse(engine.running)
        assertEquals(tabs.left, engine.bounds.left, .001f)
        assertEquals(tabs.top, engine.bounds.top, .001f)
        assertEquals(tabs.right, engine.bounds.right, .001f)
        assertEquals(tabs.bottom, engine.bounds.bottom, .001f)
        assertEquals(0f, engine.contentInsetProgress, .001f)
    }

    @Test fun reducedMotionJumpEndsWithoutChangingRequestedState() {
        val engine = TabSidebarMotion(false)
        engine.updateGeometry(tabs, sidebar, 1f)
        engine.retarget(true)
        engine.advance(0f, reduceMotion = true)
        assertTrue(engine.expanded)
        assertFalse(engine.running)
        assertEquals(sidebar, engine.bounds)
    }
}
