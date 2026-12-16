package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.ui.DesktopMenuDragSession
import io.github.lladlam.winglass.ui.DesktopSubmenuDwellMillis
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DesktopMenuDragTest {
    @Test
    fun releaseSelectsTopmostEnabledRowExactlyOnce() {
        val placements = mutableMapOf<DesktopMenuDragSession.Row, Rect>()
        val events = mutableListOf<String>()
        val first = DesktopMenuDragSession.Row { events += "first" }
        val second = DesktopMenuDragSession.Row { events += "second" }
        for (row in listOf(first, second)) placements[row] = Rect(0f, 0f, 40f, 40f)
        val session = DesktopMenuDragSession({ row, point -> placements[row]?.contains(point) == true }) { true }
        session.add(first)
        session.add(second)
        val token = Any()
        assertTrue(session.acquire(token))
        assertFalse(session.acquire(Any()))
        session.move(token, Offset(12f, 12f))
        assertSame(second, session.hover)
        session.finish(token, Offset(12f, 12f))
        session.finish(token, Offset(12f, 12f))
        assertNull(session.hover)
        assertEquals(listOf("second"), events)
    }

    @Test
    fun cancelDetachOutsideAndDismissPreventAccidentalSelection() {
        var accepting = true
        var commits = 0
        val row = DesktopMenuDragSession.Row { commits++ }
        val session = DesktopMenuDragSession({ _, p -> Rect(0f, 0f, 40f, 40f).contains(p) }) { accepting }
        val inside = Offset(5f, 5f)
        val token = Any()
        session.add(row)
        assertTrue(session.acquire(token))
        session.move(token, inside)
        session.finish(token)
        assertNull(session.hover)
        assertTrue(session.acquire(token))
        session.move(token, inside)
        session.finish(token, Offset(42f, 42f))
        assertTrue(session.acquire(token))
        session.move(token, inside)
        session.remove(row)
        assertNull(session.hover)
        session.finish(token, inside)
        session.add(row)
        assertTrue(session.acquire(token))
        session.move(token, inside)
        accepting = false
        session.finish(token, inside)
        assertFalse(session.acquire(Any()))
        assertEquals(0, commits)
    }

    @Test
    fun submenuDwellRequiresFreshMovementBeforeCommittingItsChild() {
        val events = mutableListOf<String>()
        val submenu = DesktopMenuDragSession.Row({ DesktopSubmenuDwellMillis }) { events += "submenu" }
        val child = DesktopMenuDragSession.Row { events += "child" }
        val session = DesktopMenuDragSession({ _, point -> point.x in 4f..100f }) { true }
        val token = Any()
        val original = Offset(12f, 12f)
        session.add(submenu)
        session.acquire(token)
        session.move(token, original)
        session.navigate(submenu)
        assertEquals(listOf("submenu"), events)
        session.add(child)
        session.move(token, original + Offset(2f, 0f), renewedMovementPx = 4f)
        assertNull(session.hover)
        session.finish(token, original)
        assertEquals(listOf("submenu"), events)

        session.remove(child)
        session.acquire(token)
        session.move(token, original)
        session.navigate(submenu)
        session.add(child)
        session.move(token, original + Offset(7f, 0f), renewedMovementPx = 4f)
        assertSame(child, session.hover)
        session.finish(token, original + Offset(7f, 0f))
        assertEquals(listOf("submenu", "submenu", "child"), events)
    }

    @Test
    fun anchorCanReserveBeforeTheMenuIsReadyButCannotCommitUntilOpen() {
        var visible = false
        var committed = 0
        val row = DesktopMenuDragSession.Row { committed++ }
        val session = DesktopMenuDragSession({ _, _ -> true }) { visible }
        val token = Any()
        session.add(row)
        assertFalse(session.acquire(token))
        assertTrue(session.acquire(token, opening = true))
        session.move(token, Offset.Zero)
        assertNull(session.hover)
        visible = true
        session.move(token, Offset(10f, 0f))
        assertSame(row, session.hover)
        session.finish(token, Offset(10f, 0f))
        assertEquals(1, committed)
    }
}
