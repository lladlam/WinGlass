package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopBottomPlatterPressTest {
    @Test fun expandedAndCompactUseTheirOwnPhysicalExpansion() {
        assertEquals(1f, desktopBottomPlatterScale(400f, 58f, 44f, 0f, 0f))
        val wide = desktopBottomPlatterScale(400f, 58f, 44f, 0f, 1f)
        assertEquals(16f - 12f * 14f / 116f, (wide - 1f) * 400f, .001f)
        val compact = desktopBottomPlatterScale(400f, 58f, 44f, 1f, 1f)
        assertEquals(16f, (compact - 1f) * 44f, .001f)
        assertEquals(1f, desktopBottomPlatterScale(0f, 58f, 44f, 0f, 1f))
    }

    @Test fun springsAndLabelAnchoringDoNotFollowTheCommittedTab() {
        assertTrue(desktopBottomPlatterSpring(400f, true).stiffness >
            desktopBottomPlatterSpring(400f, false).stiffness)
        assertEquals(1f, desktopBottomPlatterLabelScale(0f, 1.2f, 1f))
        assertEquals(1.1f, desktopBottomPlatterLabelScale(-.5f, 1.2f, 1f), .001f)
        assertEquals(1.2f, desktopBottomPlatterLabelScale(1f, 1.2f, 1f))
        assertEquals(1.2f, desktopBottomPlatterLabelScale(0f, 1.2f, 0f))
    }
}
