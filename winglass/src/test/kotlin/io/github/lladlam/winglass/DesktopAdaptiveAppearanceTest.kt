package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import io.github.lladlam.winglass.glass.toolbarLuminanceBounds
import io.github.lladlam.winglass.core.defaultGlassColors
import io.github.lladlam.winglass.glass.render.adaptiveDarkTarget
import io.github.lladlam.winglass.glass.render.adaptiveDesktopInk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopAdaptiveAppearanceTest {
    @Test fun ambiguousOrMissingSamplesKeepThePreviousRecipe() {
        assertTrue(adaptiveDarkTarget(.12f, false, false))
        assertTrue(adaptiveDarkTarget(.35f, true, false))
        assertFalse(adaptiveDarkTarget(.82f, true, false))
        assertFalse(adaptiveDarkTarget(.35f, false, false))
        assertTrue(adaptiveDarkTarget(null, true, false))
        assertFalse(adaptiveDarkTarget(Float.NaN, false, false))
        assertTrue(adaptiveDarkTarget(.5f, true, false))
    }

    @Test fun environmentThresholdAndValidLocalOverrideAreIndependent() {
        assertTrue(adaptiveDarkTarget(.55f, false, true))
        assertTrue(adaptiveDarkTarget(.8f, true, true))
        assertFalse(adaptiveDarkTarget(.95f, true, true))
        assertFalse(adaptiveDarkTarget(.55f, true, true, .2f.. .5f))
        assertTrue(adaptiveDarkTarget(.55f, false, true, 1f..0f))
    }

    @Test fun semanticInkChangesButEnvironmentAndExplicitColorsDoNot() {
        val light = defaultGlassColors(false).copy(tertiaryContent = Color.Magenta)
        val dark = defaultGlassColors(true)
        val resolved = adaptiveDesktopInk(light, 1f)
        assertFalse(resolved.isDark)
        assertEquals(dark.content, resolved.content)
        assertEquals(Color.Magenta, resolved.tertiaryContent)
        assertEquals(light.accent, resolved.accent)
        assertEquals(light.elevatedBackground, resolved.elevatedBackground)
        assertEquals(light, adaptiveDesktopInk(light, 0f))
    }

    @Test fun toolbarProbeIncludesOnlyTheMeasuredPlacedRuns() {
        assertEquals(null, toolbarLuminanceBounds(listOf(emptyList(), listOf(Rect.Zero))))
        assertEquals(Rect(12f, 3f, 126f, 48f), toolbarLuminanceBounds(listOf(
            listOf(Rect(12f, 3f, 62f, 44f)),
            listOf(Rect.Zero, Rect(74f, 6f, 126f, 48f)),
        )))
    }

    @Test fun toolbarRecipeUsesOneContinuousStateAndRetainsBothLegacyEndpoints() {
        fun optics(dark: Boolean, fraction: Float? = null) =
            desktopToolbarContactOptics(52f, 1f, dark, .5f, adaptiveFraction = fraction)
        val light = optics(false)
        val dark = optics(true)
        assertEquals(light, optics(false, 0f).copy(edgeDarkFraction = null))
        assertEquals(dark, optics(true, 1f).copy(edgeDarkFraction = null))
        val mid = optics(false, .5f)
        assertEquals(.5f, mid.edgeDarkFraction)
        assertEquals(mid.fillWeights.darken, mid.fillWeights.lighten)
        assertTrue(mid.black in dark.black..<light.black)
        assertEquals(light.innerAmount, mid.innerAmount)
    }
}
