package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopBottomTabHandoffTest {
    @Test fun selectedCenterUsesOneContinuousEndpointTrajectory() {
        val values = listOf(0f, .25f, .5f, .70f, .74f, .78f, 1f).map {
            desktopBottomTabCenter(352f, 36f, 2, 3, it, true)
        }
        assertEquals(352f * 2.5f / 3f, values.first(), .001f)
        assertEquals(18f, values.last(), .001f)
        assertTrue(values.zipWithNext().all { (a, b) -> a > b })
        assertEquals((values.first() - values.last()) * .04f, values[3] - values[4], .001f)
        assertEquals((values.first() - values.last()) * .04f, values[4] - values[5], .001f)
    }

    @Test fun labelFadeIsIndependentOfInputThreshold() {
        assertEquals(1f, desktopBottomLabelAlpha(-.15f))
        assertEquals(.26f, desktopBottomLabelAlpha(.74f), .001f)
        assertEquals(0f, desktopBottomLabelAlpha(1.1f))
    }
}
