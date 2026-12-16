package io.github.lladlam.winglass.glass.render.backdrops

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DesktopSidebarExtensionTest {
    @Test fun insetAndReflectionMirrorAlongThePhysicalContentEdge() {
        val host = Offset(20f, 35f)
        val size = IntSize(900, 650)
        val left = desktopSidebarContentBounds(host, size, 280, true)
        val right = desktopSidebarContentBounds(host, size, 280, false)
        assertEquals(Rect(300f, 35f, 920f, 685f), left)
        assertEquals(Rect(20f, 35f, 640f, 685f), right)
        val l = assertNotNull(desktopSidebarReflection(left, Rect(28f, 43f, 292f, 677f), 264f, 1f, true))
        val r = assertNotNull(desktopSidebarReflection(right, Rect(648f, 43f, 912f, 677f), 264f, 1f, false))
        assertEquals(272f, l.axis)
        assertEquals(179f, l.left)
        assertEquals(264f, l.right)
        assertEquals(264f - l.axis, r.axis)
        assertEquals(264f - l.right, r.left)
        assertEquals(264f - l.left, r.right)
    }

    @Test fun unconsumedOrInvalidContentHasNoReflectionRegion() {
        val area = Rect(0f, 0f, 900f, 650f)
        val overlay = Rect(14f, 12f, 286f, 638f)
        assertNull(desktopSidebarReflection(area, overlay, 272f, 1f, true))
        assertNull(desktopSidebarReflection(area, overlay, 272f, 1f, false))
        val empty = desktopSidebarContentBounds(Offset.Zero, IntSize(600, 650), 700, true)
        assertEquals(0f, empty.width)
        assertNull(desktopSidebarReflection(empty, overlay, 272f, 1f, true))
        assertEquals(Rect.Zero, desktopSidebarContentBounds(Offset.Unspecified, IntSize(600, 650), 40, true))
    }

    @Test fun movingSurfaceClipsTheReflectedStripAndCapsReachAtHighResolution() {
        val source = Rect(350f, 0f, 2000f, 650f)
        val consumer = Rect(240f, 80f, 520f, 550f)
        val l = assertNotNull(desktopSidebarReflection(source, consumer, 280f, 1f, true))
        assertEquals(110f, l.axis)
        assertEquals(-20f, l.outer)
        assertEquals(0f, l.left)
        assertEquals(110f, l.right)
        val afterRight = Rect(500f, 80f, 640f, 550f)
        assertNull(desktopSidebarReflection(source, afterRight, 140f, 1f, true))
    }
}
