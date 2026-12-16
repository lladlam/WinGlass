package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class CascadeHeadingVisualTest {
    @Test fun titleStrokeFollowsContinuousAppearanceInBothDirections() {
        assertEquals(0f, cascadeLabelStrokeEm(-.1f))
        assertEquals(.014f, cascadeLabelStrokeEm(.5f))
        assertEquals(.028f, cascadeLabelStrokeEm(1.1f))
        assertEquals(0f, cascadeLabelStrokeEm(0f))
    }

    @Test fun disclosureRotatesDownWithEitherLogicalDirection() {
        assertEquals(0f, cascadeDisclosureDegrees(-.01f, false))
        assertEquals(45f, cascadeDisclosureDegrees(.5f, false))
        assertEquals(-45f, cascadeDisclosureDegrees(.5f, true))
        assertEquals(90f, cascadeDisclosureDegrees(1.01f, false))
        assertEquals(-90f, cascadeDisclosureDegrees(1f, true))
    }
}
