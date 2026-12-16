package io.github.lladlam.winglass.ui

import org.junit.Test
import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.glass.bottomContactRuns
import io.github.lladlam.winglass.glass.bottomContactSmoothness
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopToolbarMotionTest {
    @Test fun searchEditorPrecedesCancelAndRevealIsContinuous() {
        assertEquals(DesktopSearchReveal(0f, 0f, 0f), desktopSearchReveal(0f))
        assertEquals(DesktopSearchReveal(1f, 1f, 1f), desktopSearchReveal(1f))
        val early = desktopSearchReveal(.35f)
        assertEquals(0f, early.cancel)
        assertTrue(early.editor > .2f && early.leading > early.editor)
        assertEquals(.5f, desktopSearchReveal(.575f).cancel, .001f)
        assertEquals(0f, desktopSearchReveal(Float.NaN).editor)
    }

    @Test fun collapseChannelsUseSourceEndpoints() {
        assertEquals(DesktopToolbarCollapse(0f, .92f, 8f), desktopToolbarCollapse(-1f))
        assertEquals(DesktopToolbarCollapse(1f, 1f, 0f), desktopToolbarCollapse(3f))
        val middle = desktopToolbarCollapse(.5f)
        assertEquals(.96f, middle.scale, .001f)
        assertEquals(4f, middle.blurDp)
    }

    @Test fun bottomContactKeepsNearbyAndOffAxisPillsInOneField() {
        val main = Rect(10f, 0f, 110f, 58f)
        val near = Rect(111f, 5f, 163f, 57f)
        val detached = Rect(118f, 0f, 176f, 58f)
        val vertical = Rect(111f, 70f, 163f, 120f)
        assertEquals(listOf(listOf(main, near)), bottomContactRuns(listOf(near, main), 6f))
        assertEquals(listOf(listOf(main), listOf(detached)), bottomContactRuns(listOf(detached, main), 6f))
        assertEquals(2, bottomContactRuns(listOf(main, vertical), 6f).size)
    }

    @Test fun bottomContactDoesNotInventAnAuxiliaryAtMergedRest() {
        val main = Rect(0f, 0f, 100f, 44f)
        assertEquals(listOf(listOf(main)), bottomContactRuns(listOf(main), 0f))
        assertEquals(0f, bottomContactSmoothness(6f, 0f))
        assertEquals(1.5f, bottomContactSmoothness(6f, .25f))
        assertEquals(6f, bottomContactSmoothness(6f, null))
    }

    @Test fun centeredTitleProtectsTheLargerLeadingOrTrailingSlot() {
        assertTrue(desktopToolbarFitsCentered(400f, 200, 40f, 90f))
        assertFalse(desktopToolbarFitsCentered(400f, 250, 40f, 90f))
        assertFalse(desktopToolbarFitsCentered(400f, 250, 81f, 44f))
    }
}
