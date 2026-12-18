// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import io.github.lladlam.winglass.core.*
import io.github.lladlam.winglass.glass.*
import io.github.lladlam.winglass.icons.*

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sh.calvin.reorderable.ReorderableColumn
import kotlin.math.abs

/**
 * Figma 5707:47196 grouped rows with a trailing iOS grabber.
 *
 * The grabber is the only drag target, so vertical scrolling remains available from the rest of
 * each row. The caller receives the complete reordered list and owns persistence.
 */
@Composable
fun <T> GlasmioReorderableGroup(
    items: List<T>,
    onReorder: (List<T>) -> Unit,
    dragHandleContentDescription: String,
    moveUpLabel: String,
    moveDownLabel: String,
    modifier: Modifier = Modifier,
    itemContent: @Composable RowScope.(T) -> Unit,
) {
    if (items.isEmpty()) return

    val colors = LocalGlassColors.current
    val hapticFeedback = LocalHapticFeedback.current
    val rowHeightPx = with(LocalDensity.current) { 52.dp.roundToPx() }
    var liftedIndex by remember { mutableStateOf<Int?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var restoreHandleAt by remember { mutableStateOf<Int?>(null) }
    var groupCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rowCoordinates = remember { mutableMapOf<Int, LayoutCoordinates>() }
    LaunchedEffect(liftedIndex, dragging, rowHeightPx) {
        val index = liftedIndex ?: return@LaunchedEffect
        if (dragging) return@LaunchedEffect
        // A no-op drag has no onSettle callback in ReorderableColumn. Keep its opaque
        // surface until the actual rendered position stops at its original slot.
        var previousOffset: Float? = null
        while (true) {
            withFrameNanos { }
            val parent = groupCoordinates
            val row = rowCoordinates[index]
            if (parent?.isAttached != true || row?.isAttached != true) {
                liftedIndex = null
                break
            }
            val offset = parent.localPositionOf(row, Offset.Zero).y - rowHeightPx * index
            if (abs(offset) < 0.001f && offset == previousOffset) {
                liftedIndex = null
                break
            }
            previousOffset = offset
        }
    }
    val commitMove: (Int, Int) -> Boolean = { fromIndex, toIndex ->
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            false
        } else {
            val reordered = items.toMutableList()
            val moved = reordered.removeAt(fromIndex)
            reordered.add(toIndex, moved)
            onReorder(reordered)
            true
        }
    }

    GlasmioGroupedList(modifier = modifier) {
        ReorderableColumn(
            list = items,
            onSettle = { fromIndex, toIndex ->
                commitMove(fromIndex, toIndex)
                liftedIndex = null
            },
            onMove = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            },
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { groupCoordinates = it }.drawBehind {
                // Dividers describe the fixed list slots, not a moving item's surface.
                // isDragging resets before the settle animation, so hiding an item-owned
                // divider with that flag would make it reappear in mid-flight on release.
                val rowHeight = 52.dp.roundToPx()
                val inset = 20.dp.toPx()
                for (index in 1 until items.size) {
                    val y = (rowHeight * index).toFloat()
                    drawLine(
                        color = colors.separator,
                        start = Offset(inset, y),
                        end = Offset(size.width - inset, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            },
        ) { index, item, isDragging ->
            ReorderableItem(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .onGloballyPositioned { rowCoordinates[index] = it }
                        .background(if (isDragging || liftedIndex == index) colors.elevatedBackground else Color.Transparent)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemContent(item)
                    val accessibilityActions = buildList {
                        if (index > 0) {
                            add(
                                CustomAccessibilityAction(moveUpLabel) {
                                    commitMove(index, index - 1)
                                },
                            )
                        }
                        if (index < items.lastIndex) {
                            add(
                                CustomAccessibilityAction(moveDownLabel) {
                                    commitMove(index, index + 1)
                                },
                            )
                        }
                    }
                    val canMove = accessibilityActions.isNotEmpty()
                    val handleFocus = remember { FocusRequester() }
                    var focused by remember { mutableStateOf(false) }
                    var movesOpen by remember { mutableStateOf(false) }
                    var movedTo by remember { mutableStateOf<Pair<Int, T>?>(null) }
                    fun openMoves(): Boolean {
                        if (!canMove || dragging) return false
                        movedTo = null
                        movesOpen = true
                        return true
                    }
                    LaunchedEffect(restoreHandleAt, index, canMove) {
                        if (restoreHandleAt == index) {
                            withFrameNanos { }
                            if (restoreHandleAt == index) {
                                if (canMove) handleFocus.requestFocus()
                                restoreHandleAt = null
                            }
                        }
                    }
                    fun moveFromMenu(toIndex: Int) {
                        if (commitMove(index, toIndex)) movedTo = toIndex to item
                    }
                    LaunchedEffect(canMove) {
                        if (!canMove) movesOpen = false
                    }
                    Box(
                        modifier = Modifier
                            .swipeBackExcluded()
                            .width(38.dp)
                            .fillMaxHeight()
                            .draggableHandle(
                                onDragStarted = {
                                    liftedIndex = index
                                    dragging = true
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.GestureThresholdActivate,
                                    )
                                },
                                onDragStopped = {
                                    dragging = false
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                },
                            )
                            .semantics {
                                contentDescription = dragHandleContentDescription
                                role = Role.Button
                                customActions = accessibilityActions
                                if (canMove) onClick { openMoves() }
                            }
                            .focusRequester(handleFocus)
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent {
                                if (canMove && (it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.Spacebar)) {
                                    if (it.type == KeyEventType.KeyUp) openMoves()
                                    true
                                } else false
                            }
                            .focusable(enabled = canMove)
                            .drawBehind {
                                if (focused) {
                                    val inset = 2.dp.toPx()
                                    drawRoundRect(
                                        colors.accent, topLeft = Offset(inset, inset),
                                        size = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
                                        cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()),
                                    )
                                }
                            }
                            .padding(start = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SfIcon(
                            systemName = "line.3.horizontal",
                            contentDescription = null,
                            tint = colors.tertiaryContent,
                            size = 22.dp,
                            fontSize = 17.sp,
                        )
                        ReorderMovesPopup(
                            visible = movesOpen, label = dragHandleContentDescription,
                            moveUp = if (index > 0) moveUpLabel to { moveFromMenu(index - 1) } else null,
                            moveDown = if (index < items.lastIndex) moveDownLabel to { moveFromMenu(index + 1) } else null,
                            onDismiss = { movesOpen = false },
                            onClosed = {
                                // The drag library can retain focus by visual slot. For a completed
                                // menu move, follow the moved row rather than the vacated slot.
                                restoreHandleAt = movedTo?.takeIf { (to, moved) -> items.getOrNull(to) == moved }?.first ?: index
                                movedTo = null
                            },
                        )
                    }
                }
            }
        }
    }
}


/** A standard, visible action surface for desktop peers that cannot export custom semantics. */
@Composable
private fun ReorderMovesPopup(
    visible: Boolean,
    label: String,
    moveUp: Pair<String, () -> Unit>?,
    moveDown: Pair<String, () -> Unit>?,
    onDismiss: () -> Unit,
    onClosed: () -> Unit,
) {
    val colors = LocalGlassColors.current
    val firstFocus = remember { FocusRequester() }
    GlassPopup(visible, onDismiss, LocalGlassBackdrop.current, alignStart = false, onClosed = onClosed,
        maxWidth = 200.dp) {
        Text(
            label, color = colors.secondaryContent, style = IosTypography.footnote,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
        listOfNotNull(moveUp, moveDown).forEachIndexed { index, (title, move) ->
            var focused by remember { mutableStateOf(false) }
            GlasmioMenuItem(
                title, { if (visible) { onDismiss(); move() } },
                Modifier.then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                    .onFocusChanged { focused = it.isFocused }
                    .drawBehind {
                        if (focused) drawRoundRect(colors.accent.copy(alpha = .25f), cornerRadius = CornerRadius(8.dp.toPx()))
                    },
                enabled = visible, reserveIconSpace = false,
            )
        }
        LaunchedEffect(visible) {
            if (visible) {
                withFrameNanos { }
                firstFocus.requestFocus()
            }
        }
    }
}
