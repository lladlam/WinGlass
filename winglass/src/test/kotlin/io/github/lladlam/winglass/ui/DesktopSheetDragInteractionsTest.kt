package io.github.lladlam.winglass.ui

import androidx.compose.foundation.interaction.DragInteraction
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopSheetDragInteractionsTest {
    @Test
    fun cancellationIsDistinctFromAReleaseAndDoesNotLeakIntoTheNextGesture() {
        val input = DesktopSheetDragInteractions()
        val first = DragInteraction.Start()
        input.tryEmit(first)
        input.tryEmit(DragInteraction.Cancel(first))
        assertTrue(input.cancelled)
        val next = DragInteraction.Start()
        input.tryEmit(next)
        input.tryEmit(DragInteraction.Stop(next))
        assertFalse(input.cancelled)
    }
}
