package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.lladlam.winglass.ToolbarContactFrame
import io.github.lladlam.winglass.ToolbarContactPress
import io.github.lladlam.winglass.desktopOpticalShader
import io.github.lladlam.winglass.strongestToolbarPress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.RuntimeEffect

class DesktopToolbarSharedPressTest {
    private fun frame(bounds: Rect, strength: Float, point: Offset, axes: Offset = Offset(1f, 1f)) =
        ToolbarContactFrame(Any(), bounds, Size(52f, 52f), axes, point,
            ToolbarContactPress(point, strength, .25f))

    @Test
    fun connectedRunPicksOneStrongestLightAndRetainsItsAxisScales() {
        val lower = frame(Rect(0f, 0f, 50f, 50f), .4f, Offset(45f, 23f))
        val stronger = frame(Rect(50f, 0f, 90f, 70f), .85f, Offset(64f, 35f), Offset(.8f, 1.3f))
        val press = requireNotNull(strongestToolbarPress(listOf(lower, stronger), 1f, true))
        assertEquals(Offset(64f, 35f), press.center)
        assertEquals(stronger.bounds, press.washBounds)
        assertEquals(press.radius.x / .8f, press.radius.y / 1.3f, .001f)
        assertEquals(.85f, press.opacity.y, .001f)
    }

    @Test
    fun detachedAndFullyReleasedRunsDoNotCreateASharedLight() {
        val restA = frame(Rect(0f, 0f, 50f, 50f), 0f, Offset(40f, 22f))
        val restB = frame(Rect(50f, 0f, 95f, 50f), 0f, Offset(70f, 24f))
        assertNull(strongestToolbarPress(listOf(restA), 1f, false))
        assertNull(strongestToolbarPress(listOf(restA, restB), 1f, false))
        val held = restB.copy(press = restB.press?.copy(progress = 1f))
        assertNull(strongestToolbarPress(listOf(held), 1f, false))
        assertTrue(requireNotNull(strongestToolbarPress(listOf(restA, held), 1f, false)).opacity.x > 0f)
    }

    @Test
    fun sharedPressShaderCompilesWithoutChangingTheIdleVariant() {
        val active = desktopOpticalShader(0, toolbar = true, toolbarPress = true)
        val idle = desktopOpticalShader(0, toolbar = true)
        assertTrue("applySharedToolbarPress" in active && "applySharedToolbarPress" !in idle)
        RuntimeEffect.makeForShader(active).close()
    }
}
