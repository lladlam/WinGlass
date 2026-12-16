package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TopSidebarSlotTest {
    @Test fun releaseIntoLogicalStartCancelsTabSelectionAcrossLayoutDirections() {
        assertTrue(isTopSidebarSlot(55.9f, 252, 56f, ltr = true))
        assertFalse(isTopSidebarSlot(56f, 252, 56f, ltr = true))
        assertTrue(isTopSidebarSlot(196f, 252, 56f, ltr = false))
        assertFalse(isTopSidebarSlot(195.9f, 252, 56f, ltr = false))
    }
}
