package io.github.lladlam.winglass.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopBottomCompactTest {
    @Test fun endpointsPreserveLandscapeAndPortraitLaunchSizes() {
        assertEquals(DesktopBottomCompactSize(294, 58, 58), desktopBottomCompactSize(360, 58, 44, 8, 0f, true))
        assertEquals(DesktopBottomCompactSize(44, 44, 44), desktopBottomCompactSize(360, 58, 44, 8, 1f, true))
        assertEquals(DesktopBottomCompactSize(211, 0, 44), desktopBottomCompactSize(400, 44, 44, 8, 0f, false, 211))
    }

    @Test fun mergedSourceDoesNotLoseTrailingPaddingOnFirstAnimatedFrame() {
        assertEquals(360, desktopBottomCompactSize(360, 58, 44, 8, 0f, false).mainWidth)
        assertTrue(desktopBottomCompactSize(360, 58, 44, 8, .01f, false).mainWidth >= 356)
        assertEquals(44, desktopBottomCompactSize(360, 58, 44, 8, 1f, false).mainWidth)
    }

    @Test fun narrowAndInvalidProgressStayWithinViewport() {
        val narrow = desktopBottomCompactSize(59, 58, 44, 8, 1f, true)
        assertTrue(narrow.mainWidth + narrow.auxiliaryWidth + 8 <= 59)
        assertEquals(0f, normalizedBottomCompact(Float.NaN))
        assertFalse(bottomCompactOwnsInput(.739f))
        assertTrue(bottomCompactOwnsInput(.74f))
    }
}
