package io.github.lladlam.winglass.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    @Test fun unclaimedNotchUsesASmallBoundedVerticalNudgeWithoutEatingSidewaysInput() {
        assertEquals(48f, desktopSheetWheelPull(Offset(0f, -1f), 48f))
        assertEquals(-12f, desktopSheetWheelPull(Offset(0f, .25f), 48f))
        assertEquals(48f, desktopSheetWheelPull(Offset(0f, -5f), 48f))
        assertEquals(0f, desktopSheetWheelPull(Offset(.1f, -1f), 48f))
        assertEquals(0f, desktopSheetWheelPull(Offset(0f, Float.NaN), 48f))
    }

    private val source = NestedScrollSource.UserInput
    private suspend fun currentSheet(): GlasmioSheetState =
        GlasmioSheetState(initialValue = GlasmioSheetValue.Medium, skipPartiallyExpanded = false).also {
            it.updateAnchors(GlasmioSheetAnchors(hidden = 800f, large = 60f, medium = 400f))
            it.show()
        }

    @Test fun scrollThatReachesTheTopWaitsForANewGestureBeforePullingTheSheet() = runBlocking(Frames()) {
        val sheet = currentSheet()
        val scroll = DesktopSheetScrollConnection(sheet, this, { 60f }, { true }, {})
        try {
            assertEquals(Offset.Zero, scroll.onPostScroll(Offset(0f, 30f), Offset(0f, 40f), source))
            assertEquals(Offset.Zero, scroll.onPostScroll(Offset.Zero, Offset(0f, 90f), source))
            assertEquals(400f, sheet.offset)
            assertEquals(Velocity.Zero, scroll.onPreFling(Velocity(50f, 800f)))
            assertEquals(Offset(0f, 35f), scroll.onPostScroll(Offset.Zero, Offset(0f, 35f), source))
            assertEquals(435f, sheet.offset)
            assertEquals(Velocity.Zero, scroll.onPreFling(Velocity(32f, 0f)))
            assertEquals(GlasmioSheetValue.Medium, sheet.currentValue)
        } finally { scroll.dispose() }
    }

    @Test fun headerFirstOnlyUsesUpwardInputToUndoAnExistingBodyPull() = runBlocking(Frames()) {
        val sheet = currentSheet()
        val scroll = DesktopSheetScrollConnection(sheet, this, { 60f }, { false }, {})
        try {
            assertEquals(Offset.Zero, scroll.onPreScroll(Offset(14f, -100f), source))
            assertEquals(Offset(0f, 70f), scroll.onPostScroll(Offset.Zero, Offset(0f, 70f), source))
            assertEquals(Offset(0f, -70f), scroll.onPreScroll(Offset(18f, -115f), source))
            assertEquals(400f, sheet.offset)
            assertEquals(Velocity.Zero, scroll.onPreFling(Velocity(77f, -900f)))
            assertEquals(GlasmioSheetValue.Medium, sheet.currentValue)
        } finally { scroll.dispose() }
    }

    @Test fun momentumAtLargeContinuesIntoTheChildWithoutConsumingTheHorizontalAxis() = runBlocking(Frames()) {
        val sheet = currentSheet()
        val scroll = DesktopSheetScrollConnection(sheet, this, { 60f }, { true }, {})
        try {
            assertEquals(Offset(0f, -340f), scroll.onPreScroll(Offset(18f, -530f), source))
            assertEquals(60f, sheet.offset)
            assertEquals(Velocity.Zero, scroll.onPreFling(Velocity(75f, -900f)))
            assertEquals(GlasmioSheetValue.Large, sheet.currentValue)
            assertEquals(Offset(0f, 50f), scroll.onPostScroll(Offset.Zero, Offset(0f, 50f), source))
            assertEquals(Velocity(0f, 180f), scroll.onPreFling(Velocity(75f, 180f)))
        } finally { scroll.dispose() }
    }

    @Test fun heldPointerDoesNotUseWheelIdleAsRelease() = runBlocking(Frames()) {
        val sheet = currentSheet()
        val scroll = DesktopSheetScrollConnection(sheet, this, { 60f }, { true }, {})
        try {
            scroll.observePointer(PointerEventType.Press, true)
            scroll.onPostScroll(Offset.Zero, Offset(0f, 55f), source)
            delay(210)
            assertTrue(sheet.isDragging)
            assertEquals(455f, sheet.offset)
            scroll.observePointer(PointerEventType.Release, false)
            withTimeout(2_000) {
                while (sheet.isDragging || sheet.isAnimationRunning) yield()
            }
            assertFalse(sheet.isDragging)
            assertEquals(GlasmioSheetValue.Medium, sheet.currentValue)
        } finally { scroll.dispose() }
    }

    private class Frames : MonotonicFrameClock {
        private var now = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            now += 16_666_667L
            return onFrame(now)
        }
    }
}
