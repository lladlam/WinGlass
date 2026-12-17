package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopToolbarLiftTest {
    @Test fun onePoseMovesBothMembersWithoutMovingLayoutSlots() {
        val a = Rect(10f, 20f, 54f, 64f)
        val b = Rect(62f, 20f, 106f, 64f)
        val driven = DesktopToolbarLiftDrive(1f, Offset(19f, -7f), 1f)
        val both = desktopToolbarLiftPose(listOf(a, b), driven, 1f)
        val left = both.forMember(a).bounds(a)
        val right = both.forMember(b).bounds(b)
        assertTrue(left.width > a.width)
        assertTrue(right.height > b.height)
        assertTrue(kotlin.math.abs(right.width - left.width) < .0001f)
        assertTrue(kotlin.math.abs((right.center.x - left.center.x) -
            (b.center.x - a.center.x) * both.transform.scaleX) < .0001f)
        assertEquals(a, desktopToolbarLiftPose(listOf(b, a), DesktopToolbarLiftDrive(), 1f).forMember(a).bounds(a))
        val mirror = desktopToolbarLiftPose(listOf(b, a), driven.copy(offset = Offset(-19f, -7f)), 1f)
        assertTrue(kotlin.math.abs(mirror.forMember(b).translation.x + both.forMember(a).translation.x) < .0001f)
    }

    @Test fun menuComposesLiveGlyphBasisWithItsOwnMorphNotAnUnscaledRaster() {
        val source = Rect(30f, 40f, 130f, 90f)
        val pressed = ToolbarGlyphPlacement(Offset(45f, 52f), Offset(1.22f, .06f), Offset(-.03f, 1.17f))
        val identity = pressed.intoMenu(source, source.topLeft, Offset(1f, 1f))
        assertEquals(pressed, identity)
        val moved = pressed.intoMenu(source, Offset(100f, 130f), Offset(.5f, .75f))
        assertEquals(Offset(107.5f, 139f), moved.origin)
        assertEquals(pressed.xAxis.x * .5f, moved.xAxis.x)
        assertEquals(pressed.xAxis.y * .75f, moved.xAxis.y)
        assertEquals(pressed.yAxis.x * .5f, moved.yAxis.x)
        assertEquals(pressed.yAxis.y * .75f, moved.yAxis.y)
    }
}
