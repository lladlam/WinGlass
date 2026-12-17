package io.github.lladlam.winglass.ui

import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class DesktopListSwipeTest {
    @Test fun effectiveSwipeDirectionIsPhysical() {
        assertEquals(-1f, listSwipePhysicalSign(false, LayoutDirection.Ltr))
        assertEquals(1f, listSwipePhysicalSign(false, LayoutDirection.Rtl))
        assertEquals(1f, listSwipePhysicalSign(true, LayoutDirection.Ltr))
        assertEquals(-1f, listSwipePhysicalSign(true, LayoutDirection.Rtl))
    }

    @Test fun halfDistanceRevealsWithoutExecutingAnyAction() {
        assertFalse(listSwipeShouldReveal(0f, 0f))
        assertFalse(listSwipeShouldReveal(250f, 124.99f))
        assertTrue(listSwipeShouldReveal(250f, 125f))
        assertTrue(listSwipeShouldReveal(250f, 250f))
    }
}
