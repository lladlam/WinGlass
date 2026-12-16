package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.DesktopToolbarAffine
import io.github.lladlam.winglass.DesktopToolbarUnion
import io.github.lladlam.winglass.ToolbarSharedPress
import io.github.lladlam.winglass.desktopOpticalShader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.RuntimeEffect

class DesktopToolbarAffineTest {
    @Test fun lensUsesItsOwnPivotAndLeavesHostReferenceStationary() {
        val pose = DesktopToolbarAffine(Offset(30f, 15f), Offset(.5f, 2f), Offset(50f, 18f))
        assertTrue(pose.valid)
        assertEquals(pose.pivot, pose.point(pose.pivot))
        assertEquals(Offset(50f, 18f), pose.reference)
        assertEquals(Rect(15f, -15f, 45f, 45f), pose.bounds(Rect(0f, 0f, 60f, 30f)))
        assertFalse(pose.copy(scale = Offset(0f, 1f)).valid)
        assertFalse(pose.copy(scale = Offset(Float.NaN, 1f)).valid)
    }

    @Test fun washAndShellUseTheSameProjectionWithoutExpandingTheStrokeBand() {
        val pose = DesktopToolbarAffine(Offset(30f, 15f), Offset(.5f, 2f), Offset(50f, 18f))
        val outline = Rect(0f, 0f, 60f, 30f)
        val press = ToolbarSharedPress(Offset(10f, 10f), Offset(15f, 10f), Offset(.5f, .8f), 1.5f, outline, true)
        val mapped = pose.highlight(press)
        assertEquals(Offset(20f, 5f), mapped.center)
        assertEquals(Offset(7.5f, 20f), mapped.radius)
        assertEquals(pose.bounds(outline), mapped.washBounds)
        assertEquals(press.opacity, mapped.opacity)
        assertEquals(pose.bounds(outline).inflate(3f), DesktopToolbarUnion(listOf(outline), 0f, mapped, pose).paintBounds)
    }

    @Test fun affineShaderIsSeparateFromTheNormalToolbarVariant() {
        for (pressed in listOf(false, true)) {
            val warped = desktopOpticalShader(0, toolbar = true, toolbarPress = pressed, toolbarAffine = true)
            val regular = desktopOpticalShader(0, toolbar = true, toolbarPress = pressed)
            assertTrue("toolbarOpticalNormal" in warped)
            assertTrue("toolbarOpticalNormal" !in regular)
            RuntimeEffect.makeForShader(warped).close()
        }
    }
}
