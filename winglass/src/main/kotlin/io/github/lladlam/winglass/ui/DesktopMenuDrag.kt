package io.github.lladlam.winglass.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

internal val LocalDesktopMenuDrag = staticCompositionLocalOf<DesktopMenuDragSession?> { null }
internal val LocalDesktopMenuDwellMillis = staticCompositionLocalOf<Long?> { null }
internal const val DesktopSubmenuDwellMillis = 500L

/** Desktop ports preserve the original row's pointer stream while testing live screen coordinates. */
internal class DesktopMenuDragSession(
    private val contains: (Row, Offset) -> Boolean = Row::contains,
    private val isReady: () -> Boolean,
) {
    internal class Row(val dwellMillis: () -> Long? = { null }, val panel: MenuPanelFlex? = null, val commit: () -> Unit) {
        var placement: LayoutCoordinates? = null

        fun contains(screen: Offset): Boolean {
            val coordinates = placement?.takeIf { it.isAttached } ?: return false
            val local = coordinates.screenToLocal(screen)
            if (!local.isFinite || !Rect(0f, 0f, coordinates.size.width.toFloat(), coordinates.size.height.toFloat()).contains(local)) return false
            val windowPoint = coordinates.localToWindow(local)
            return windowPoint.isFinite && coordinates.boundsInWindow().contains(windowPoint)
        }
    }

    private val rows = mutableListOf<Row>()
    private var owner: Any? = null
    private var blockedAt: Offset? = null
    private val panels = mutableStateListOf<MenuPanelFlex>()
    val activePanel get() = panels.lastOrNull()
    var position by mutableStateOf<Offset?>(null)
        private set
    var origin by mutableStateOf<Offset?>(null)
        private set

    fun addPanel(panel: MenuPanelFlex) { panels += panel; hover = null }
    fun removePanel(panel: MenuPanelFlex) { panels -= panel; if (hover?.panel === panel) hover = null }
    var hover by mutableStateOf<Row?>(null)
        private set

    fun add(row: Row) { rows += row }

    fun remove(row: Row) {
        rows -= row
        if (hover === row) hover = null
    }

    fun acquire(token: Any, opening: Boolean = false, origin: Offset? = null): Boolean {
        if (owner != null || (!opening && !isReady())) return false
        owner = token
        this.origin = origin
        return true
    }

    fun move(token: Any, position: Offset, renewedMovementPx: Float = 0f) {
        if (owner !== token) return
        this.position = position
        updateBlock(position, renewedMovementPx)
        hover = hit(position)
    }

    fun navigate(row: Row) {
        val point = position ?: return
        if (owner == null || hover !== row || row.dwellMillis() == null || hit(point) !== row) return
        blockedAt = point
        hover = null
        row.commit()
    }

    private fun updateBlock(point: Offset, threshold: Float) {
        val previous = blockedAt ?: return
        if ((point - previous).getDistance() > threshold) blockedAt = null
    }

    fun finish(token: Any, release: Offset? = null) {
        if (owner !== token) return
        val target = release?.let(::hit)
        cancel()
        target?.commit?.invoke()
    }

    fun cancel() {
        owner = null
        blockedAt = null
        position = null
        origin = null
        hover = null
    }

    private fun hit(position: Offset): Row? =
        if (blockedAt == null && isReady() && position.isFinite) rows.asReversed().firstOrNull { (activePanel == null || it.panel === activePanel) && contains(it, position) } else null
}

/** Touch scrolling wins via Final pass; primary mouse scrubbing claims only after real movement. */
@Composable
internal fun Modifier.desktopMenuDragTarget(
    enabled: Boolean,
    onClick: () -> Unit,
    highlightShape: androidx.compose.ui.graphics.Shape = ContinuousRoundedRectangle(10.dp),
): Modifier {
    val session = LocalDesktopMenuDrag.current ?: return this
    if (!enabled) return this
    val action = rememberUpdatedState(onClick)
    val dwell = rememberUpdatedState(LocalDesktopMenuDwellMillis.current)
    val panel = LocalDesktopMenuPanel.current
    val row = remember(session, panel) { DesktopMenuDragSession.Row({ dwell.value }, panel) { action.value() } }
    LaunchedEffect(session, row) {
        snapshotFlow { dwell.value.takeIf { session.hover === row } }.collectLatest { millis ->
            if (millis != null) {
                delay(millis)
                session.navigate(row)
            }
        }
    }
    DisposableEffect(session, row) {
        session.add(row)
        onDispose { session.remove(row) }
    }
    val colors = LocalGlassColors.current
    val highlighted by animateColorAsState(
        if (session.hover === row) (if (colors.isDark) Color.White else Color(0xFF767680)).copy(alpha = .12f)
        else Color.Transparent,
        spring(dampingRatio = 1f, stiffness = 440f),
    )
    return onGloballyPositioned { row.placement = it }
        .pointerInput(session, row) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val mouse = down.type == PointerType.Mouse
                if (mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                val anchor = row.placement?.takeIf { it.isAttached } ?: return@awaitEachGesture
                val origin = anchor.localToScreen(down.position).takeIf { it.isFinite } ?: return@awaitEachGesture
                val threshold = if (mouse) 5.dp.toPx() else maxOf(10.dp.toPx(), viewConfiguration.touchSlop)
                val token = Any()
                var dragging = false
                try {
                    while (true) {
                        val pass = if (dragging || mouse) PointerEventPass.Initial else PointerEventPass.Final
                        val event = awaitPointerEvent(pass)
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.changes.any { it.id != down.id && it.pressed }) break
                        val live = row.placement?.takeIf { it.isAttached } ?: break
                        val point = live.localToScreen(pointer.position).takeIf { it.isFinite } ?: break
                        if (pointer.isConsumed && pointer.previousPressed) break
                        if (!pointer.pressed) {
                            if (dragging) {
                                pointer.consume()
                                session.finish(token, point)
                            }
                            break
                        }
                        if (!dragging && pointer.previousPressed && (point - origin).getDistance() >= threshold) {
                            if (!session.acquire(token, origin = origin)) break
                            dragging = true
                        }
                        if (dragging) {
                            pointer.consume()
                            session.move(token, point, 4.dp.toPx())
                        }
                    }
                } finally {
                    session.finish(token)
                }
            }
        }
        .background(highlighted, highlightShape)
}


private class AnchorGestureCoordinates {
    var layout: LayoutCoordinates? = null

    fun resolve(local: Offset): Offset? =
        layout?.takeIf(LayoutCoordinates::isAttached)?.localToScreen(local)?.takeIf { it.isFinite }
}

/**
 * Adapted from Glasmio c0c1950's MenuAnchorGesture (Apache-2.0). Apply to the
 * actual clickable anchor inside GlasmioMenu. Ordinary click/Enter/Space
 * remain the anchor's responsibility; Menu and Shift+F10 open the menu.
 * Opt in to mouse long holds
 * only when the trigger has no other mouse-long-click action.
 */
@Composable
fun Modifier.glasmioMenuGesture(
    onOpenMenu: () -> Unit,
    mouseLongPress: Boolean = false,
): Modifier {
    val selection = LocalDesktopMenuDrag.current ?: return this
    return desktopMenuAnchorGesture(selection, onOpenMenu, mouseLongPress)
}

@Composable
internal fun Modifier.desktopMenuAnchorGesture(
    selection: DesktopMenuDragSession,
    onOpenMenu: () -> Unit,
    mouseLongPress: Boolean,
    pressChanged: ((Offset?) -> Unit)? = null,
): Modifier {
    val open by rememberUpdatedState(onOpenMenu)
    val press by rememberUpdatedState(pressChanged)
    val anchor = remember { AnchorGestureCoordinates() }
    return onGloballyPositioned { anchor.layout = it }.onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown &&
            (event.key == Key.Menu || (event.key == Key.F10 && event.isShiftPressed))
        ) {
            open()
            true
        } else false
    }.pointerInput(selection, mouseLongPress) {
        val dragThreshold = 4.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val supported = when (down.type) {
                PointerType.Mouse -> mouseLongPress && currentEvent.buttons.isPrimaryPressed
                PointerType.Touch, PointerType.Stylus -> true
                else -> false
            }
            if (!supported) return@awaitEachGesture
            val origin = anchor.resolve(down.position) ?: return@awaitEachGesture
            press?.invoke(down.position)
            try {
                var hold = origin
                val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis - 1L) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!pointer.pressed || event.changes.any { it.id != down.id && it.pressed }) break
                        // Child buttons are allowed to consume DOWN; another gesture
                        // consuming a later MOVE (e.g. a scroll) wins over the hold.
                        if (pointer.previousPressed && pointer.isConsumed) break
                        hold = anchor.resolve(pointer.position) ?: break
                        if ((hold - origin).getDistance() > viewConfiguration.touchSlop) break
                    }
                    true
                } ?: false
                if (interrupted) return@awaitEachGesture
                val token = Any()
                if (!selection.acquire(token, opening = true, origin = hold)) return@awaitEachGesture
                var dragging = false
                try {
                    open()
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (pointer.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                        val point = anchor.resolve(pointer.position) ?: break
                        pointer.consume()
                        if (!pointer.pressed) {
                            if (dragging) selection.finish(token, point)
                            break
                        }
                        if (dragging || (point - hold).getDistance() >= dragThreshold) {
                            dragging = true
                            selection.move(token, point, dragThreshold)
                        }
                    }
                } finally {
                    selection.finish(token)
                }
            } finally {
                press?.invoke(null)
            }
        }
    }
}

/** Stable pane handler. Scrolling and enabled row recognizers retain first refusal. */
@Composable
internal fun Modifier.desktopMenuPanelGesture(session: DesktopMenuDragSession?, panel: MenuPanelFlex): Modifier {
    if (session == null) return this
    val anchor = remember { AnchorGestureCoordinates() }
    return onGloballyPositioned { anchor.layout = it }.pointerInput(session, panel) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val mouse = down.type == PointerType.Mouse
            if ((mouse && !currentEvent.buttons.isPrimaryPressed) ||
                (!mouse && down.type != PointerType.Touch && down.type != PointerType.Stylus) ||
                session.activePanel !== panel
            ) return@awaitEachGesture
            val origin = anchor.resolve(down.position) ?: return@awaitEachGesture
            val token = Any()
            var tracking = false
            try {
                while (true) {
                    val event = awaitPointerEvent(if (tracking) PointerEventPass.Initial else PointerEventPass.Final)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (pointer.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    val point = anchor.resolve(pointer.position) ?: break
                    if (!pointer.pressed) {
                        if (tracking) {
                            pointer.consume()
                            session.finish(token, point)
                        }
                        break
                    }
                    if (!tracking && (point - origin).getDistance() > 10.dp.toPx()) {
                        if (!session.acquire(token, origin = origin)) break
                        tracking = true
                    }
                    if (tracking) {
                        pointer.consume()
                        session.move(token, point, 4.dp.toPx())
                    }
                }
            } finally {
                session.finish(token)
            }
        }
    }
}
