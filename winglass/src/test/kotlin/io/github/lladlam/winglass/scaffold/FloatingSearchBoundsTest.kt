package io.github.lladlam.winglass.scaffold

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FloatingSearchBoundsTest {
    @Test fun detachedPortraitAnchorReturnsToIdenticalRectangle() {
        val anchor = Rect(428f, 598f, 472f, 642f)
        fun at(t: Float) = desktopSearchBounds(480, 650, 14, 14, 52, anchor, t, false, true)
        assertEquals(anchor, at(0f))
        val middle = at(.5f)
        assertEquals(Rect(221f, 591f, 469f, 639f), middle)
        assertEquals(Rect(14f, 584f, 466f, 636f), at(1f))
        assertTrue(at(.6f).width > middle.width)
        assertEquals(middle, at(.5f)) // forward and reversed sample
        assertEquals(anchor, at(0f))
    }

    @Test fun physicalRtlAnchorIsNotMirroredTwice() {
        val anchor = Rect(8f, 10f, 60f, 62f)
        fun at(t: Float) = desktopSearchBounds(900, 650, 14, 14, 52, anchor, t, true, false)
        assertEquals(anchor, at(0f))
        assertEquals(Rect(11f, 12f, 473f, 64f), at(.5f))
        assertEquals(Rect(14f, 14f, 886f, 66f), at(1f))
    }

    @Test fun previousViewportOffscreenSourceUsesVisibleFallback() {
        val wide = Rect(642f, 5f, 688f, 49f)
        assertEquals(Rect(414f, 584f, 466f, 636f), desktopSearchBounds(480, 650, 14, 14, 52,
            wide, 0f, false, true))
        val gone = Rect(428f, 598f, 472f, 642f)
        assertEquals(Rect(14f, 14f, 66f, 66f), desktopSearchBounds(900, 420, 14, 14, 52,
            gone, 0f, true, false))
    }

    @Test fun invalidBoundsUseLogicalEdgeAndTinyConstraintsStayValid() {
        assertEquals(Rect(14f, 14f, 66f, 66f), desktopSearchBounds(900, 650, 14, 14, 52,
            Rect(Float.NaN, 0f, 0f, 0f), Float.NaN, true, false))
        for (t in listOf(0f, .5f, 1f)) {
            assertEquals(Rect.Zero, desktopSearchBounds(0, 0, 14, 14, 52, null, t, false, true))
            val narrow = desktopSearchBounds(9, 15, 14, 14, 52, Rect(800f, 460f, 820f, 488f),
                t, false, true)
            assertTrue(narrow.left <= narrow.right && narrow.right <= 9f)
            assertTrue(narrow.top <= narrow.bottom && narrow.bottom <= 15f)
        }
    }
}
