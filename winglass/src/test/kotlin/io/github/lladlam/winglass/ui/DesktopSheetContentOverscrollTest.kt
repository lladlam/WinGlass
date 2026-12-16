package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopSheetContentOverscrollTest {
    @Test
    fun pullingIsResistedAndNeverExceedsItsChildExtent() {
        val one = desktopSheetReboundDistance(0f, 48f, 100f)
        val two = desktopSheetReboundDistance(one, 48f, 100f)
        assertTrue(one in 0f..48f)
        assertTrue(two > one && two - one < one)
        assertTrue(desktopSheetReboundDistance(two, 10_000f, 100f) < 100f)
    }

    @Test
    fun reverseUnwindsTheSameRawDistanceWithoutCrossingTheTop() {
        val held = desktopSheetReboundDistance(0f, 96f, 100f)
        val backOne = desktopSheetReboundDistance(held, -48f, 100f)
        assertEquals(desktopSheetReboundDistance(0f, 48f, 100f), backOne, .001f)
        assertEquals(0f, desktopSheetReboundDistance(backOne, -70f, 100f))
        assertEquals(0f, desktopSheetReboundDistance(Float.NaN, 10f, 100f))
    }

    @Test
    fun aReversePullOnlyUnwindsTheScrollerThatProducedTheStretch() = runBlocking {
        val sheet = DesktopSheetContentOverscroll(this, 100f)
        val first = sheet.factory(null).createOverscrollEffect()
        val other = sheet.factory(null).createOverscrollEffect()
        val user = NestedScrollSource.UserInput
        try {
            first.applyToScroll(Offset(0f, 48f), user) {
                Offset(0f, sheet.pull(it.y, wheel = false))
            }
            assertTrue(first.isInProgress)
            assertFalse(other.isInProgress)
            other.applyToScroll(Offset(0f, -80f), user) {
                assertEquals(0f, sheet.pullBack(it.y, wheel = false))
                Offset.Zero
            }
            first.applyToScroll(Offset(0f, -80f), user) {
                assertEquals(-48f, sheet.pullBack(it.y, wheel = false), .01f)
                Offset.Zero
            }
            assertFalse(first.isInProgress)
        } finally { sheet.reset() }
    }
}
