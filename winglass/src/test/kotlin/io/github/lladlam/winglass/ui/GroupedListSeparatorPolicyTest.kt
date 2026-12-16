package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GroupedListSeparatorPolicyTest {
    @Test fun framedTopEdgeSuppressesOnlyTheFirstRule() {
        assertFalse(groupedListSeparatorVisible(0f))
        assertFalse(groupedListSeparatorVisible(-0.49f))
        assertTrue(groupedListSeparatorVisible(0.5f))
        assertTrue(groupedListSeparatorVisible(52f))
    }

    @Test fun unframedOrUnavailableCoordinatesKeepTheRule() {
        assertTrue(groupedListSeparatorVisible(null))
    }
}
