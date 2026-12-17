package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ToolbarMenuSourceTest {
    private fun member(key: String, x: Int, y: Int = 0) =
        ToolbarMenuMember(key, Rect(x.toFloat(), y.toFloat(), x + 40f, y + 40f))

    @Test fun leftOrRightMemberAcquiresOnlyTheConnectedToolbarRun() {
        val left = member("left", 5)
        val right = member("right", 53)
        val detached = member("detached", 200)
        val runs = listOf(listOf(left, right), listOf(detached))
        val bounds = Rect(5f, 0f, 93f, 40f)
        val expected = ToolbarMenuSource(setOf("left", "right"), bounds,
            listOf(left.bounds.translate(-bounds.center), right.bounds.translate(-bounds.center)))
        assertEquals(expected, toolbarMenuSource(runs, left.bounds))
        assertEquals(expected, toolbarMenuSource(runs, right.bounds))
        assertNull(toolbarMenuSource(runs, detached.bounds))
    }

    @Test fun separateAnchorWinsEvenIfItsOuterBoundsSlightlyOverlapAJoinedRun() {
        val left = member("left", 5)
        val right = member("right", 53)
        val detached = member("detached", 101)
        val runs = listOf(listOf(left, right), listOf(detached))
        assertNull(toolbarMenuSource(runs, Rect(92f, 0f, 143f, 40f)))
        assertNull(toolbarMenuSource(runs, Rect.Zero))
        assertNull(toolbarMenuSource(runs, Rect(0f, 80f, 200f, 100f)))
    }
}
