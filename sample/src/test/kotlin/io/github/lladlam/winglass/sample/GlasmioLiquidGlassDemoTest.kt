package io.github.lladlam.winglass.sample

import androidx.compose.ui.geometry.Offset
import io.github.lladlam.winglass.core.DefaultGlassDiffusion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlasmioLiquidGlassDemoTest {
    @Test
    fun horizontallyDominantDragIsNotOwnedByThePreviewInEitherDirection() {
        assertEquals(LiquidPreviewMouseIntent.Horizontal, liquidPreviewMouseIntent(Offset(52f, -22f), 10f))
        assertEquals(LiquidPreviewMouseIntent.Horizontal, liquidPreviewMouseIntent(Offset(-52f, -22f), 10f))
        assertEquals(LiquidPreviewMouseIntent.Horizontal, liquidPreviewMouseIntent(Offset(18f, 18f), 10f))
    }

    @Test
    fun smallMotionWaitsButVerticallyDominantMotionStillDragsThePreview() {
        assertEquals(LiquidPreviewMouseIntent.Pending, liquidPreviewMouseIntent(Offset(10f, -9f), 10f))
        assertEquals(LiquidPreviewMouseIntent.Vertical, liquidPreviewMouseIntent(Offset(12f, -32f), 10f))
        assertEquals(LiquidPreviewMouseIntent.Vertical, liquidPreviewMouseIntent(Offset(-4f, 24f), 10f))
    }

    @Test
    fun revealAdvancesAtEachFortyEightDpAndLocksAtTwoForty() {
        var state = LiquidPullState()
        val threshold = LiquidPullThresholdDp
        repeat(LiquidSecret.length) { index ->
            state = state.drag(48f, atBottom = true, isPressed = true, threshold)
            assertEquals(index + 1, liquidVisibleLetters(state.distance, threshold, state.unlocked))
            assertEquals(index == LiquidSecret.lastIndex, state.unlocked)
        }
        assertEquals(5, liquidVisibleLetters(0f, threshold, unlocked = true))
        assertEquals(state, state.drag(-96f, atBottom = true, isPressed = true, threshold))
    }

    @Test
    fun wheelAndMovementBeforeBottomCannotUnlockAndPullCanRecede() {
        val threshold = LiquidPullThresholdDp
        val initial = LiquidPullState()
        assertEquals(initial, initial.drag(400f, atBottom = false, isPressed = true, threshold))
        assertEquals(initial, initial.drag(400f, atBottom = true, isPressed = false, threshold))
        val partial = initial.drag(99f, atBottom = true, isPressed = true, threshold)
        assertEquals(2, liquidVisibleLetters(partial.distance, threshold, partial.unlocked))
        val returned = partial.drag(-60f, atBottom = true, isPressed = true, threshold)
        assertEquals(0, liquidVisibleLetters(returned.distance, threshold, returned.unlocked))
        assertFalse(returned.unlocked)
        assertTrue(partial.drag(400f, atBottom = true, isPressed = true, threshold).unlocked)
    }

    @Test
    fun diffusionUsesNamedEndsAndPercentages() {
        assertEquals("Default", liquidDiffusionLabel(DefaultGlassDiffusion))
        assertEquals("Clear", liquidDiffusionLabel(0f))
        assertEquals("Tinted", liquidDiffusionLabel(1f))
        assertEquals("70%", liquidDiffusionLabel(.7f))
    }

    @Test
    fun prematureReboundDoesNotShowFifthLetterAndInvalidInputsAreSafe() {
        assertEquals(4, liquidVisibleLetters(239.9f, 240f, unlocked = false))
        assertEquals(4, liquidVisibleLetters(500f, 240f, unlocked = false))
        assertEquals(0, liquidVisibleLetters(Float.NaN, 240f, unlocked = false))
        assertEquals(0, liquidVisibleLetters(90f, 0f, unlocked = false))
        assertEquals(LiquidPullState(), LiquidPullState().drag(Float.NaN, true, true, 240f))
    }
}
