package io.github.lladlam.winglass.ui

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopSheetPlatterStyleTest {
    private val size = Size(800f, 360f)
    private val density = Density(1f)

    @Test fun fullBleedIgnoresTheCapsuleAndHasNoRadius() {
        val style = desktopSheetPlatterStyle(IosSheetPlacement.FullScreen, 42.dp)
        assertEquals(RectangleShape, style.shape)
        assertEquals(0.dp, style.radius)
    }

    @Test fun edgeAndBottomPlatterDoNotShareTheBottomCorners() {
        val edge = desktopSheetPlatterStyle(IosSheetPlacement.CompactEdge).shape as CornerBasedShape
        val bottom = desktopSheetPlatterStyle(IosSheetPlacement.Bottom).shape as CornerBasedShape
        assertEquals(38f, edge.topStart.toPx(size, density))
        assertEquals(0f, edge.bottomStart.toPx(size, density))
        assertEquals(20f, bottom.bottomStart.toPx(size, density))
        assertEquals(38f, bottom.topEnd.toPx(size, density))
    }

    @Test fun floatingAndVeryShortCapsularShapesUseTheirOwnRadii() {
        assertEquals(32.dp, desktopSheetPlatterStyle(IosSheetPlacement.Floating).radius)
        assertEquals(42.dp, desktopSheetPlatterStyle(IosSheetPlacement.Floating, 42.dp).radius)
    }
}
