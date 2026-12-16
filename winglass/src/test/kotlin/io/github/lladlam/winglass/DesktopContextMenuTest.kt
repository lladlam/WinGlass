package io.github.lladlam.winglass

import androidx.compose.ui.graphics.TransformOrigin
import io.github.lladlam.winglass.ui.desktopContextMenuTransform
import org.junit.Test
import kotlin.test.assertEquals

class DesktopContextMenuTest {
    @Test
    fun expandsFromOpeningCornerToCenterWithoutDriftAtUnitScale() {
        val closed = desktopContextMenuTransform(0f, 0f, true, null, 1f, 240f, 140f)
        assertEquals(TransformOrigin(1f, 1f), closed.origin)
        assertEquals(.2f, closed.scale, .001f)
        val settled = desktopContextMenuTransform(1f, 1f, true, null, 1f, 240f, 140f)
        assertEquals(TransformOrigin.Center, settled.origin)
        assertEquals(1f, settled.scale)
        assertEquals(0f, settled.translationX)
        assertEquals(0f, settled.translationY)
    }

    @Test
    fun customScaleUsesOriginalOpeningPivotEvenAfterTransition() {
        val frame = desktopContextMenuTransform(1f, 1f, false, TransformOrigin(0f, 1f), .8f, 240f, 140f)
        assertEquals(.8f, frame.scale, .001f)
        assertEquals(-24f, frame.translationX, .001f)
        assertEquals(14f, frame.translationY, .001f)
        assertEquals(.2f, desktopContextMenuTransform(Float.NaN, Float.NaN, false, null, -2f, 240f, 140f).scale, .001f)
    }
}
