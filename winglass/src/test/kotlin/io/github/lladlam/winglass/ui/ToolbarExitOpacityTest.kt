package io.github.lladlam.winglass.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarExitOpacityTest {
    @Test fun retiredDrawOnlyLayerHasFiniteLifetime() {
        assertEquals(1f, toolbarRetirementOpacity(1f,0f),0f)
        assertEquals(.5f, toolbarRetirementOpacity(1f,.12f),.0001f)
        assertEquals(0f, toolbarRetirementOpacity(1f,.24f),.0001f)
        assertEquals(0f, toolbarRetirementOpacity(.1f,10f),.0001f)
    }

    @Test fun partitionsOfFrameTimeYieldSameOpacity() {
        val slow = toolbarRetirementOpacity(1f,.12f)
        var fast = 1f
        repeat(6) { fast = toolbarRetirementOpacity(fast,.02f) }
        assertEquals(slow,fast,.0001f)
    }
}
