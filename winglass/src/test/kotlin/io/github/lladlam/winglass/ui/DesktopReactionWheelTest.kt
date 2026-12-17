package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopReactionWheelTest {
    @Test fun verticalNotchesDriveTheLogicalStripSymmetrically() {
        assertEquals(38f, desktopReactionWheelDelta(Offset(0f, 1f), 38f))
        assertEquals(-38f, desktopReactionWheelDelta(Offset(0f, -1f), 38f))
        assertEquals(19f, desktopReactionWheelDelta(Offset(0f, .5f), 38f))
        assertEquals(114f, desktopReactionWheelDelta(Offset(0f, 99f), 38f))
    }

    @Test fun horizontalGesturesAndInvalidNumbersAreLeftAlone() {
        assertEquals(0f, desktopReactionWheelDelta(Offset(1f, 1f), 38f))
        assertEquals(0f, desktopReactionWheelDelta(Offset(Float.NaN, 1f), 38f))
        assertEquals(0f, desktopReactionWheelDelta(Offset(0f, Float.POSITIVE_INFINITY), 38f))
        assertEquals(0f, desktopReactionWheelDelta(Offset(0f, 1f), Float.NaN))
    }
}
