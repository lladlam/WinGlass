package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import io.github.lladlam.winglass.glass.GlasmioMenuAnchorState
import kotlin.test.*

class DesktopExternalMenuDragTest {
    @Test fun openingGestureMayOwnTheSessionBeforeMenuBecomesReady() {
        var visible = false
        var delivered = 0
        val state = DesktopMenuDragSession(contains = { _, p -> p.x >= 40f }, isReady = { visible })
        val trigger = Any()
        val competing = Any()
        state.add(DesktopMenuDragSession.Row { delivered++ })
        assertTrue(state.acquire(trigger, opening = true, origin = Offset(15f, 15f)))
        assertFalse(state.acquire(competing, opening = true))
        state.move(trigger, Offset(60f, 40f))
        assertNull(state.hover)
        visible = true
        state.move(trigger, Offset(60f, 40f))
        assertNotNull(state.hover)
        state.finish(trigger, Offset(60f, 40f))
        state.finish(trigger, Offset(60f, 40f))
        assertEquals(1, delivered)
    }

    @Test fun closingOwnerDoesNotLetAnOldPointerCommitIntoNewMenu() {
        val anchor = GlasmioMenuAnchorState()
        val firstMenu = Any()
        val secondMenu = Any()
        val oldPointer = Any()
        val freshPointer = Any()
        assertTrue(anchor.dragSession.acquire(oldPointer, opening = true))
        anchor.acquire(firstMenu)
        anchor.setDragEnabled(firstMenu, true)
        anchor.setDragEnabled(firstMenu, false)
        anchor.acquire(secondMenu)
        anchor.setDragEnabled(secondMenu, true)
        anchor.release(firstMenu)
        assertTrue(anchor.dragSession.acquire(freshPointer))
        anchor.dragSession.finish(oldPointer)
        assertFalse(anchor.dragSession.acquire(Any()))
        anchor.dragSession.finish(freshPointer)
        assertTrue(anchor.dragSession.acquire(Any()))
    }
}
