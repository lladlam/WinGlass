package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertNotNull

class DesktopExternalOpeningLightTest {
    @Test fun standaloneOwnershipSurvivesTheMovedLobeButDoesNotReplayOnClose() {
        val size = Size(40f, 40f)
        val light = assertNotNull(standaloneToolbarPress(size, Offset(24f, 12f), 1f, 0f, 1f, true))
        val tracker = ToolbarMenuOpeningLight()
        val rect = Rect(80f, 20f, 120f, 60f)
        fun frame(p: Float, dest: Rect = rect) = DesktopMenuGeometry(
            LiquidMenuMorphFrame(rect, 20f, 20f, 0f, 1f, sourceLobe = dest, sourceOpacity = p),
            Offset(10f, 5f))
        val a = assertNotNull(tracker.project(frame(1f), size) { light })
        assertEquals(Offset(94f, 27f), a.center)
        val b = assertNotNull(tracker.project(frame(.5f, Rect(100f, 40f, 120f, 60f)), size) { error("new owner") })
        assertEquals(Offset(102f, 41f), b.center)
        assertEquals(a.radius / 2f, b.radius)
        assertEquals(a.opacity / 2f, b.opacity)
        assertEquals(b.opacity, tracker.project(frame(.9f), size) { error("reacquired") }?.opacity)
        assertNull(tracker.project(frame(0f), size) { error("reacquired") })
        assertNull(tracker.project(frame(1f), size) { error("replayed") })
    }
}
