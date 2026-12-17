package io.github.lladlam.winglass.glass

import androidx.compose.ui.geometry.Rect
import kotlin.test.*

class MenuAnchorLifetimeTest {
    private val first = Rect(24f, 35f, 88f, 77f)
    private val moved = Rect(50f, 110f, 114f, 152f)
    private val replacement = Rect(90f, 40f, 154f, 82f)

    @Test fun removalPreservesOnlyTheClosingSessionNotTheNextOpening() {
        val state = GlasmioMenuAnchorState()
        val a = Any()
        val menu = Any()
        state.bind(a)
        state.place(a, first)
        state.acquire(menu)
        state.place(a, moved)
        assertEquals(moved, state.renderBounds(true))
        state.unbind(a)
        assertNull(state.liveBounds)
        assertEquals(moved, state.renderBounds(false))
        state.release(menu)
        assertNull(state.renderBounds(true))
        assertFalse(state.isAcquired)
    }

    @Test fun closingAtOriginalNeverPoisonsTheLiveAnchor() {
        val state = GlasmioMenuAnchorState()
        val a = Any()
        val menu = Any()
        state.bind(a)
        state.place(a, first)
        state.acquire(menu)
        state.place(a, moved)
        state.closeToOriginalCenter()
        assertEquals(moved, state.liveBounds)
        assertEquals(moved, state.renderBounds(true))
        assertEquals(first, state.renderBounds(false))
        state.release(menu)
        assertEquals(moved, state.renderBounds(true))
    }

    @Test fun newHeaderOwnsBoundsEvenIfOutgoingHeaderRelayoutsAndDetaches() {
        val state = GlasmioMenuAnchorState()
        val a = Any()
        val b = Any()
        val oldMenu = Any()
        val newMenu = Any()
        state.bind(a)
        state.place(a, first)
        state.acquire(oldMenu)
        state.bind(b)
        state.place(b, replacement)
        state.place(a, moved)
        state.unbind(a)
        state.acquire(newMenu)
        state.release(oldMenu)
        assertTrue(state.isAcquired)
        assertEquals(replacement, state.liveBounds)
        state.place(b, Rect.Zero)
        assertNull(state.liveBounds)
        assertEquals(replacement, state.renderBounds(false))
    }
}
