package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun desktopSheetPreScroll(request: Float, currentTop: Float, expandedTop: Float): Float =
    if (!request.isFinite() || !currentTop.isFinite() || !expandedTop.isFinite() || request >= 0f || currentTop <= expandedTop)
        0f else maxOf(request, expandedTop - currentTop)

/** Before the list moves, upward scrolling expands the sheet. It may collapse only after
 * the inner scroller leaves positive delta unused at its own top edge. */
internal class DesktopSheetScrollConnection(
    private val state: GlasmioSheetState,
    private val scope: CoroutineScope,
    private val largest: () -> Float,
    private val onHidden: () -> Unit,
) : NestedScrollConnection {
    private var owns = false
    private var wheelEnd: Job? = null

    private fun feed(delta: Float): Float {
        if (!delta.isFinite() || delta == 0f || !state.hasAnchors) return 0f
        if (!owns) {
            if (state.isDragging) return 0f
            state.beginDrag()
            owns = true
        }
        val consumed = state.dragBy(delta, allowOverdrag = false)
        wheelEnd?.cancel()
        // Mouse-wheel sequences may not dispatch a final fling; still settle their detent.
        wheelEnd = scope.launch { delay(155); finish(0f, cancelTimer = false) }
        return consumed
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        return Offset(0f, feed(desktopSheetPreScroll(available.y, state.offset, largest())))
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        return Offset(0f, feed(available.y))
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        // Sideways velocity stays with the child; it is not part of this detent gesture.
        if (!owns) return Velocity.Zero
        finish(available.y)
        return Velocity(0f, available.y)
    }

    fun handOffToHandle() {
        wheelEnd?.cancel()
        owns = false
    }

    private suspend fun finish(speed: Float, cancelTimer: Boolean = true) {
        if (!owns) return
        owns = false
        if (cancelTimer) wheelEnd?.cancel()
        wheelEnd = null
        state.endDrag(if (speed.isFinite()) speed else 0f)
        if (state.currentValue == GlasmioSheetValue.Hidden) onHidden()
    }

    fun dispose() {
        wheelEnd?.cancel()
        if (owns) scope.launch { state.cancelDrag() }
        owns = false
    }
}
