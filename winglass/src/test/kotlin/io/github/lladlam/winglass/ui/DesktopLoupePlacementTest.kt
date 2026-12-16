package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopLoupePlacementTest {
    @Test fun opensAtCaretBeforeLiftingAndKeepsMorphOvershoot() {
        val view = Rect(0f, 0f, 500f, 500f)
        val finger = Offset(240f, 230f)
        fun frame(t: Float) = desktopLoupePlacement(view, finger, Size(115f, 85f), Size(28f, 20f),
            lift = 75f, inset = 8f, vertical = false, progress = t)
        val open = frame(0f)
        assertEquals(finger, open.center)
        assertEquals(28f, open.size.width * open.scale.x, .01f)
        assertEquals(20f, open.size.height * open.scale.y, .01f)
        assertEquals(Offset(240f, 155f), frame(1f).center)
        assertTrue(frame(1.015f).center.y < frame(1f).center.y)
        assertTrue(frame(1.015f).scale.x > 1f)
    }

    @Test fun verticalLensLiftsRightAndUsesTheSameViewportOnItsTransverseAxis() {
        val view = Rect(50f, 90f, 400f, 400f)
        val frame = desktopLoupePlacement(view, Offset(175f, 399f), Size(85f, 115f), Size(20f, 28f),
            lift = 75f, inset = 8f, vertical = true, progress = 1f)
        assertEquals(250f, frame.center.x)
        assertEquals(326.5f, frame.center.y)
        assertEquals(Size(85f, 115f), frame.size)
    }

    @Test fun paneInsetsAndAnExtremelyNarrowViewportCannotClipTheFittedLens() {
        val view = Rect(30f, 50f, 62f, 73f)
        val frame = desktopLoupePlacement(view, Offset(-200f, 200f), Size(115f, 85f), Size(28f, 20f),
            lift = 75f, inset = 8f, vertical = false, progress = 1f)
        assertTrue(frame.size.width <= view.width && frame.size.height <= view.height)
        val center = desktopLoupeConstrainCenter(view, Offset(-500f, 500f), frame.size)
        assertTrue(center.x - frame.size.width / 2f >= view.left - .001f)
        assertTrue(center.y + frame.size.height / 2f <= view.bottom + .001f)
    }
}
