package io.github.lladlam.winglass.ui

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

internal fun desktopSheetPreScroll(request: Float, currentTop: Float, expandedTop: Float): Float =
    if (!request.isFinite() || !currentTop.isFinite() || !expandedTop.isFinite() || request >= 0f || currentTop <= expandedTop)
        0f else maxOf(request, expandedTop - currentTop)

/** Track releases passively; holding a pointer still is not a wheel gesture ending. */
internal fun desktopSheetWheelPull(delta: Offset, stepPx: Float): Float =
    if (delta.x != 0f || !delta.y.isFinite() || !stepPx.isFinite() || stepPx <= 0f) 0f
    else -delta.y.coerceIn(-1f, 1f) * stepPx

internal fun Modifier.desktopSheetScrollInput(connection: DesktopSheetScrollConnection): Modifier =
    onGloballyPositioned(connection::locateBody).pointerInput(connection) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                connection.observePointer(e.type, e.changes.any { it.pressed }, e.changes.firstOrNull()?.position)
                if (e.type != PointerEventType.Scroll) continue
                // A Compose scrollable can decline a fresh notch at its boundary
                // before invoking NestedScrollConnection. Try after it had its turn.
                val final = awaitPointerEvent(PointerEventPass.Final)
                if (final.changes.any { it.isConsumed }) continue
                val delta = final.changes.fold(Offset.Zero) { sum, change -> sum + change.scrollDelta }
                // An unclaimed notch nudges the platter, not the page. Bound the
                // displacement while retaining fractional, vertical-only input.
                if (connection.consumeUnclaimedWheel(desktopSheetWheelPull(delta, 48.dp.toPx()))) {
                    final.changes.forEach { it.consume() }
                }
            }
        }
    }

/** Adapted from Glasmio c0c1950 (Apache-2.0): keep a scroll that reaches the leading
 * edge with the child until it ends. A fresh pull from that edge can move the sheet. */
internal class DesktopSheetScrollConnection(
    private val state: GlasmioSheetState,
    private val scope: CoroutineScope,
    private val largest: () -> Float,
    private val expandFirst: () -> Boolean,
    private val onHidden: () -> Unit,
    private val rebound: DesktopSheetContentOverscroll? = null,
) : NestedScrollConnection {
    private var owns = false
    private var contentMoved = false
    private var originTop = 0f
    private var pointerHeld = false
    private var wheel = false
    private var wheelEnd: Job? = null

    private var body: LayoutCoordinates? = null
    fun locateBody(coordinates: LayoutCoordinates) { body = coordinates }

    fun observePointer(type: PointerEventType, pressed: Boolean, position: Offset? = null) {
        when (type) {
            PointerEventType.Scroll -> {
                wheel = true
                if (position != null) rebound?.targetWheel(body, position)
                if (owns || contentMoved) scheduleEnd()
            }
            PointerEventType.Press -> {
                pointerHeld = pressed
                wheel = false
                wheelEnd?.cancel()
                wheelEnd = null
                if (!owns) contentMoved = false
            }
            PointerEventType.Release, PointerEventType.Exit -> if (!pressed) {
                pointerHeld = false
                wheel = false
                if (owns || contentMoved) scheduleEnd()
            }
        }
    }

    fun consumeUnclaimedWheel(dy: Float): Boolean {
        if (!dy.isFinite() || dy == 0f) return false
        val available = Offset(0f, dy)
        return if (dy > 0f) onPostScroll(Offset.Zero, available, NestedScrollSource.UserInput).y != 0f
        else onPreScroll(available, NestedScrollSource.UserInput).y != 0f
    }

    private fun scheduleEnd() {
        wheelEnd?.cancel()
        wheelEnd = null
        if (pointerHeld && !wheel) return
        // Wheel input may never dispatch a fling. A stationary held pointer must
        // not settle until release, when this is just a fallback for no fling.
        wheelEnd = scope.launch {
            delay(155)
            wheelEnd = null
            finish(0f)
        }
    }

    private fun feed(delta: Float): Float {
        if (!delta.isFinite() || delta == 0f || !state.hasAnchors || !state.isVisible) return 0f
        if (!owns) {
            if (state.isDragging) return 0f
            originTop = state.offset
            state.beginDrag()
            if (!state.isDragging) return 0f
            owns = true
        }
        val consumed = state.dragBy(delta, allowOverdrag = false)
        scheduleEnd()
        return consumed
    }

    private fun stoppingTop(): Float = if (expandFirst()) largest() else originTop

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        val unStretch = rebound?.pullBack(available.y, wheel) ?: 0f
        if (unStretch != 0f) {
            contentMoved = true
            scheduleEnd()
        }
        val paneDelta = if (expandFirst() || owns)
            feed(desktopSheetPreScroll(available.y - unStretch, state.offset, stoppingTop())) else 0f
        return Offset(0f, unStretch + paneDelta)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (consumed.y.isFinite() && consumed.y != 0f) {
            contentMoved = true
            scheduleEnd()
        }
        if (!available.y.isFinite() || available.y <= 0f) return Offset.Zero
        if (contentMoved) {
            val pulled = rebound?.pull(available.y, wheel) ?: 0f
            if (pulled != 0f) scheduleEnd()
            return Offset(0f, pulled)
        }
        feed(available.y)
        // At the limit it is still the sheet's pull; do not also stretch the list.
        return if (owns) Offset(0f, available.y) else Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        // At the stopping detent, pass upward momentum to the list instead of
        // swallowing the rest of the fling; never consume horizontal velocity.
        val passesToContent = owns && state.offset <= stoppingTop() + .5f && (available.y < 0f || contentMoved)
        val consumesY = owns && !passesToContent && available.y.isFinite()
        finish(if (consumesY) available.y else 0f)
        return if (consumesY) Velocity(0f, available.y) else Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val consumesY = owns && available.y.isFinite()
        finish(if (consumesY) available.y else 0f)
        return if (consumesY) Velocity(0f, available.y) else Velocity.Zero
    }

    fun handOffToHandle() {
        wheelEnd?.cancel()
        wheelEnd = null
        contentMoved = false
        owns = false
        rebound?.release()
    }

    private suspend fun finish(speed: Float) {
        wheelEnd?.cancel()
        wheelEnd = null
        val hadSheet = owns
        owns = false
        contentMoved = false
        rebound?.release()
        if (!hadSheet) return
        state.endDrag(speed)
        if (state.currentValue == GlasmioSheetValue.Hidden) onHidden()
    }

    fun dispose() {
        wheelEnd?.cancel()
        wheelEnd = null
        if (owns) scope.launch { state.cancelDrag() }
        owns = false
        contentMoved = false
        pointerHeld = false
        wheel = false
        rebound?.reset()
    }
}

/** Adapted from Glasmio c0c1950 (Apache-2.0). A cancelled pointer reports zero
 * velocity to Draggable, but a genuine release can also come to rest at zero. */
internal class DesktopSheetDragInteractions : MutableInteractionSource {
    private val source = MutableInteractionSource()
    override val interactions: Flow<Interaction> get() = source.interactions
    var cancelled = false
        private set
    private fun track(interaction: Interaction) {
        when (interaction) {
            is DragInteraction.Start -> cancelled = false
            is DragInteraction.Cancel -> cancelled = true
        }
    }
    override suspend fun emit(interaction: Interaction) {
        track(interaction)
        source.emit(interaction)
    }
    override fun tryEmit(interaction: Interaction): Boolean {
        track(interaction)
        return source.tryEmit(interaction)
    }
}
