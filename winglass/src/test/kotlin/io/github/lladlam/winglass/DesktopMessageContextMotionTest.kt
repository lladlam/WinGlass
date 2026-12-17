package io.github.lladlam.winglass

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.ui.DesktopMessageContextTransition
import io.github.lladlam.winglass.ui.MessagePresentationMotion
import io.github.lladlam.winglass.ui.placeDesktopMessageContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopMessageContextMotionTest {
    @Test fun usesPinnedPreviewSpringsAndReactionExitRetention() {
        val open = MessagePresentationMotion.Open
        val action = MessagePresentationMotion.ActionExit
        val outside = MessagePresentationMotion.OutsideExit
        assertEquals(385.5314f, open.stiffness)
        assertEquals(322.2728f, action.stiffness)
        assertEquals(246.7401f, outside.stiffness)
        assertEquals(.80f, open.damping)
        assertEquals(.85f, action.damping)
        assertEquals(.85f, outside.damping)
        val at = 100_000_000L
        assertTrue(open.spec.getValueFromNanos(at, 0f, 1f, 0f) > .60f)
        assertTrue(action.spec.getValueFromNanos(at, 1f, 0f, 0f) <
            outside.spec.getValueFromNanos(at, 1f, 0f, 0f))
        assertTrue(action.finishAtNanos(1f, 0f, false) < outside.finishAtNanos(1f, 0f, false))
        assertTrue(outside.finishAtNanos(1f, 0f, false) < 900_000_000L)
        assertEquals(900_000_000L, action.finishAtNanos(1f, 0f, true))
        assertEquals(900_000_000L, outside.finishAtNanos(1f, 0f, true))
    }

    @Test fun placementsPreserveAlignmentAndOmitPickerInShortViewports() {
        val viewport = Rect(0f, 0f, 800f, 500f)
        val source = Rect(510f, 415f, 756f, 457f)
        val normal = placeDesktopMessageContext(source, viewport, 188f, true, true, 1f)
        assertEquals(source.right, normal.preview.right, .001f)
        assertEquals(1.105691f, normal.previewScale, .001f)
        assertTrue(normal.menu.bottom <= viewport.bottom - 8f)
        assertTrue(requireNotNull(normal.reactions).top >= 8f)
        val narrow = placeDesktopMessageContext(Rect(5f, 28f, 150f, 68f),
            Rect(0f, 0f, 220f, 109f), 188f, true, false, 1f)
        assertNull(narrow.reactions)
        assertTrue(narrow.menu.bottom <= 101f)
        assertTrue(narrow.preview.width <= 204f)
    }

    @Test fun reservedBottomKeepsMessageActionsAboveNavigationInScreenCoordinates() {
        val viewport = Rect(31f, 64f, 931f, 484f)
        val source = Rect(51f, 316f, 420f, 375f)
        val reserve = 62f
        val full = placeDesktopMessageContext(source, viewport, 171f, true, false, 1f)
        val adjusted = placeDesktopMessageContext(source, viewport, 171f, true, false, 1f, bottomOcclusion = reserve)
        assertTrue(full.menu.bottom > viewport.bottom - reserve)
        assertTrue(adjusted.menu.bottom <= viewport.bottom - reserve - 8f)
        assertEquals(171f, adjusted.menu.height, .01f)
        assertTrue(requireNotNull(adjusted.reactions).top >= viewport.top + 8f)
        assertEquals(full, placeDesktopMessageContext(source, viewport, 171f, true, false, 1f, bottomOcclusion = Float.NaN))
        val mirrored = placeDesktopMessageContext(Rect(540f, 316f, 910f, 375f), viewport,
            171f, true, true, 1f, bottomOcclusion = reserve)
        assertTrue(mirrored.menu.bottom <= viewport.bottom - reserve - 8f)
        assertTrue(mirrored.menu.left > adjusted.menu.left)
    }

    @Test fun cancelledExitIsNotCommittedAfterReopenAndCompletedActionFiresOnce() = runBlocking {
        withTimeout(5000) { checkInterruptedLifecycle() }
    }

    private suspend fun checkInterruptedLifecycle() = kotlinx.coroutines.coroutineScope {
        val clock = TestFrameClock()
        val motion = DesktopMessageContextTransition()
        var commits = 0
        val opening = launch(clock) { motion.animate(true, true) }
        clock.frame(0)
        clock.frame(1300)
        opening.join()
        assertTrue(motion.mounted)
        assertEquals(1f, motion.progress)

        motion.requestClose { commits++ }
        val interrupted = launch(clock) { motion.animate(false, true) }
        clock.frame(1500)
        clock.frame(1600)
        assertTrue(motion.progress in 0f..1f)
        assertEquals(0, commits)
        interrupted.cancelAndJoin()

        val reopened = launch(clock) { motion.animate(true, true) }
        clock.frame(1650)
        clock.frame(3000)
        reopened.join()
        assertEquals(1f, motion.progress)
        assertEquals(0, commits)

        assertTrue(motion.requestClose { commits++ })
        assertFalse(motion.requestClose(null))
        val completed = launch(clock) { motion.animate(false, true) }
        clock.frame(3200)
        clock.frame(4099)
        assertTrue(motion.mounted)
        assertEquals(0, commits)
        clock.frame(4100)
        completed.join()
        assertFalse(motion.mounted)
        assertEquals(1, commits)
    }
}

private class TestFrameClock : MonotonicFrameClock {
    override val key: CoroutineContext.Key<*> get() = MonotonicFrameClock
    private val pending = Channel<CompletableDeferred<Long>>(Channel.UNLIMITED)

    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
        val value = CompletableDeferred<Long>(coroutineContext[Job])
        pending.send(value)
        return onFrame(value.await())
    }

    suspend fun frame(ms: Long) {
        // A cancelled animation can have a queued waiter; don't feed it
        // a frame meant for the reversed animation.
        while (!pending.receive().complete(ms * 1_000_000)) {
            // Discard cancelled waiter and wait for the current generation.
        }
        kotlinx.coroutines.yield()
    }
}
