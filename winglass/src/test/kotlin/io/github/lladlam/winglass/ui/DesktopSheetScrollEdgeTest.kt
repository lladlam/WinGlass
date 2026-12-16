package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopSheetScrollEdgeTest {
    @Test fun bandFitsViewportAndNeverFallsBackToFullSheet() {
        assertEquals(76, desktopSheetScrollBand(339f, 28f, 48f))
        assertEquals(60, desktopSheetScrollBand(60f, 28f, 48f))
        assertEquals(77, desktopSheetScrollBand(339f, 28.2f, 48f))
        assertEquals(28, desktopSheetScrollBand(339f, 28f, -2f))
        assertEquals(0, desktopSheetScrollBand(339f, Float.NaN, 48f))
        assertEquals(0, desktopSheetScrollBand(0f, 28f, 48f))
    }

    @Test fun foregroundUsesPinnedFadeEndpoints() {
        assertEquals(1f, desktopSheetScrollMaskStart(0f))
        assertEquals(.625f, desktopSheetScrollMaskStart(.5f))
        assertEquals(.25f, desktopSheetScrollMaskStart(1f))
        assertEquals(.25f, desktopSheetScrollMaskStart(2f))
        assertEquals(1f, desktopSheetScrollMaskStart(Float.NaN))
    }
}
