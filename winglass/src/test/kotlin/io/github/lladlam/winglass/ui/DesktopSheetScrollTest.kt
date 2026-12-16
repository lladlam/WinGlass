package io.github.lladlam.winglass.ui

import org.junit.Test
import kotlin.test.assertEquals

class DesktopSheetScrollTest {
    @Test fun upwardInputExpandsOnlyToTheLargestDetent() {
        assertEquals(-35f, desktopSheetPreScroll(-35f, 440f, 180f))
        assertEquals(-12f, desktopSheetPreScroll(-35f, 192f, 180f))
        assertEquals(0f, desktopSheetPreScroll(-10f, 180f, 180f))
    }

    @Test fun downwardGestureIsLeftToTheContentFirst() {
        assertEquals(0f, desktopSheetPreScroll(25f, 300f, 180f))
        assertEquals(0f, desktopSheetPreScroll(Float.NaN, 300f, 180f))
    }
}
