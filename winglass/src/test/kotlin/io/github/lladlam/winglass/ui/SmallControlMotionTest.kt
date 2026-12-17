package io.github.lladlam.winglass.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.input.key.Key
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SmallControlMotionTest {
    @Test fun switchTapAndReleaseUseDifferentRules() {
        assertEquals(1f, switchReleaseTarget(0f, false, false))
        assertEquals(0f, switchReleaseTarget(1f, false, true))
        assertEquals(0f, switchReleaseTarget(.49f, true, true))
        assertEquals(1f, switchReleaseTarget(.5f, true, false))
        assertEquals(1.25f, switchThumbStretch(9f).x)
        assertEquals(.8f, switchThumbStretch(9f).y)
    }

    @Test fun sliderUsesStationaryPlatterWithThumbInsets() {
        assertEquals(0f, sliderTrackFraction(18.5f, 300, 37))
        assertEquals(.5f, sliderTrackFraction(150f, 300, 37))
        assertEquals(1f, sliderTrackFraction(281.5f, 300, 37))
        assertEquals(0f, sliderTrackFraction(-1f, 30, 30))
        assertEquals(.55f, sliderKeyboardFraction(.5f, false, Key.DirectionLeft))
    }

    @Test fun segmentedIndicatorMovesContinuouslyAndSettlesAfterRetarget() {
        val manualFrameClock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = awaitCancellation()
        }
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob() + manualFrameClock)
        try {
            val motion = NavigationTabMotion(scope, false, 1f, 0f, 100f, 28f,
                { null }, {}, { _, _ -> }, {}, { _, _ -> })
            motion.press()
            motion.moveTo(200f, 100f)
            repeat(4) { motion.advance(1f / 120f) }
            assertTrue(motion.centerPx in .1f..199f)
            assertTrue(motion.pressProgress > 0f)
            val centerBeforeRetarget = motion.centerPx
            motion.moveTo(100f, 100f)
            assertEquals(centerBeforeRetarget, motion.centerPx)
            motion.release()
            repeat(240) { motion.advance(1f / 120f) }
            assertEquals(100f, motion.centerPx, .1f)
            assertEquals(0f, motion.pressProgress, .001f)
        } finally { scope.cancel() }
    }
    @org.junit.Test fun diffusionMarksMatchPointerTravelAndMirror() {
        for (value in listOf(0f, .5f, 1f)) {
            val left = diffusionMarkerCenter(237f, 37f, value, true)
            val right = diffusionMarkerCenter(237f, 37f, value, false)
            org.junit.Assert.assertEquals(237f, left + right, .001f)
            org.junit.Assert.assertEquals(value, sliderTrackFraction(left, 237, 37), .001f)
            org.junit.Assert.assertEquals(value, 1f - sliderTrackFraction(right, 237, 37), .001f)
        }
        org.junit.Assert.assertEquals(.5f, snapDesktopDiffusion(.49f), .001f)
        org.junit.Assert.assertEquals(.42f, snapDesktopDiffusion(.42f), .001f)
        org.junit.Assert.assertEquals(.5f, snapDesktopDiffusion(Float.NaN), .001f)
    }

    @org.junit.Test fun diffusionKeyboardBurstDoesNotWaitForRecomposition() {
        for (ltr in listOf(true, false)) {
            val cursor = UnitSliderKeyboardCursor(1f, snapsToDiffusionDefault = true)
            val towardClear = if (ltr) androidx.compose.ui.input.key.Key.DirectionLeft else androidx.compose.ui.input.key.Key.DirectionRight
            repeat(5) { cursor.advance(ltr, towardClear) }
            org.junit.Assert.assertEquals(.75f, cursor.value, .001f)
            cursor.advance(ltr, androidx.compose.ui.input.key.Key.MoveHome)
            org.junit.Assert.assertEquals(0f, cursor.value, .001f)
            cursor.sync(.5f)
            cursor.advance(ltr, towardClear)
            org.junit.Assert.assertEquals(.45f, cursor.value, .001f)
        }
    }

}
