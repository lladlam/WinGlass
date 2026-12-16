package io.github.lladlam.winglass.scaffold

import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopTopNavigationSlotTest {
    @Test fun staysCenteredWhenSidesLeaveEnoughRoom() {
        val slot = desktopTopTabInterval(900, 44, 166, 20, 8)
        assertEquals(275, slot.centeredOrigin(900, 350))
    }

    @Test fun clampsOnlyTheNeededDistanceAndMirrorsInRtl() {
        val slot = desktopTopTabInterval(660, 44, 192, 20, 8)
        val x = slot.centeredOrigin(660, 320)
        assertEquals(120, x)
        assertEquals(220, 660 - x - 320)
        assertEquals(120, slot.clampedOrigin(222, 320))
        assertEquals(72, slot.clampedOrigin(0, 320))
    }

    @Test fun resizingBelowBothGroupsNeverCreatesNegativeSpace() {
        val slot = desktopTopTabInterval(124, 60, 175, 20, 8)
        assertEquals(0, slot.width)
        assertEquals(88, slot.centeredOrigin(124, 0))
    }
}
