package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopTopTabShellTest {
    @Test fun addsPhysicalSixteenPointsToTheLongEdgeAtFullPress() {
        listOf(44f, 100f, 195f, 260f).forEach { width ->
            assertEquals(width, width * topTabShellScale(width, 0f), .001f)
            assertEquals(width + 16f, width * topTabShellScale(width, 1f), .001f)
        }
    }

    @Test fun dragExcursionIsPhysicalMirroredAndBoundedByPadding() {
        assertEquals(0f, topTabShellOffset(200f, 4f, 0f), .001f)
        assertEquals(4f, topTabShellOffset(200f, 4f, 400f), .001f)
        assertEquals(-4f, topTabShellOffset(200f, 4f, -400f), .001f)
        val near = topTabShellOffset(200f, 4f, 65f)
        assertTrue(near > 0f && near < 4f)
        assertEquals(-near, topTabShellOffset(200f, 4f, -65f), .001f)
    }

    @Test fun releaseTuningUsesPanelWidthWithoutChangingPressDamping() {
        val compact = topTabShellSpring(72f, false); val wide = topTabShellSpring(200f, false)
        assertTrue(wide.damping > compact.damping)
        assertTrue(wide.stiffness > compact.stiffness)
        assertEquals(topTabShellSpring(72f, true).damping, topTabShellSpring(200f, true).damping)
    }

    @Test fun cancellingTheStationaryPointerClearsTheVisualInput() {
        val p = TopTabShellPointer()
        p.onPress(Offset(130f, 15f)); p.move(111f)
        assertTrue(p.pressed)
        assertEquals(-19f, p.displacement)
        p.onPress(null); p.move(225f)
        assertFalse(p.pressed)
        assertEquals(0f, p.displacement)
    }
}
