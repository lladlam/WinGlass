package io.github.lladlam.winglass.ui

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopSheetMaterialTest {
    @Test fun cellAndSemanticLabelTransfersMatchPinnedEndpoints() {
        assertEquals(Color.White, desktopSheetCellFill(false, -1f))
        assertEquals(Color.White.copy(alpha = .55f), desktopSheetCellFill(false, 2f))
        assertEquals(Color(0xFF272729).copy(alpha = .775f), desktopSheetCellFill(true, .5f))
        assertEquals(-1f, desktopSheetLabelBias(false, false))
        assertEquals(-.4f, desktopSheetLabelBias(false, true))
        assertEquals(.95f, desktopSheetLabelBias(true, false))
        assertEquals(.3f, desktopSheetLabelBias(true, true))
    }

    @Test fun picksOpaqueOnlyPastTheExpandedThresholdAndRevertsWhileClosing() {
        assertEquals(1f, desktopSheetGlassTarget(.5f, visible = true, notClosing = true))
        assertEquals(0f, desktopSheetGlassTarget(.5001f, visible = true, notClosing = true))
        assertEquals(1f, desktopSheetGlassTarget(1f, visible = false, notClosing = true))
        assertEquals(1f, desktopSheetGlassTarget(1f, visible = true, notClosing = false))
    }

    @Test fun lightAndDarkPaintKeepTheirPinnedEndpointsAndGuardInvalidFraction() {
        assertEquals(Color(0xFFF5F5F4), desktopSheetPlateColor(false, 0f))
        assertEquals(Color(0xFFE2E2E7).copy(alpha = .55f), desktopSheetPlateColor(false, 1f))
        assertEquals(Color(0xFF1C1C1E), desktopSheetPlateColor(true, Float.NaN))
        assertEquals(0f, desktopSheetPlateColor(true, 1f).alpha)
    }
}
