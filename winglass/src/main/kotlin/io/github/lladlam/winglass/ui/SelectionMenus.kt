package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuRepresentation
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.PopupPositionProvider
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop

@Immutable
data class GlasmioTextSelectionLabels(
    val cut: String = "Cut",
    val copy: String = "Copy",
    val paste: String = "Paste",
    val selectAll: String = "Select All",
    val autofill: String = "AutoFill",
    val more: String = "More",
    val expanded: String = "Expanded",
    val collapsed: String = "Collapsed",
)

/** Compact edit actions at window-local pixel bounds, with cascades from the More button. */
@Composable
fun GlasmioTextSelectionMenu(
    selectionBounds: Rect,
    primaryActions: List<GlasmioCascadingMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    additionalItems: List<GlasmioCascadingMenuItem> = emptyList(),
    labels: GlasmioTextSelectionLabels = GlasmioTextSelectionLabels(),
    backdrop: Backdrop = LocalBlurBackdrop.current,
    onToolbarBoundsChanged: ((Rect) -> Unit)? = null,
    expanded: Boolean = true,
    onClosed: () -> Unit = {},
) = DesktopTextSelectionToolbar(selectionBounds, primaryActions, onDismiss, modifier, additionalItems,
    labels, backdrop, onToolbarBoundsChanged, expanded, onClosed)

@Composable
internal fun DesktopTextSelectionToolbar(
    selectionBounds: Rect,
    primaryActions: List<GlasmioCascadingMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    additionalItems: List<GlasmioCascadingMenuItem> = emptyList(),
    labels: GlasmioTextSelectionLabels = GlasmioTextSelectionLabels(),
    backdrop: Backdrop = LocalBlurBackdrop.current,
    onToolbarBoundsChanged: ((Rect) -> Unit)? = null,
    expanded: Boolean = true,
    onClosed: () -> Unit = {},
    ownsKeyboard: Boolean = true,
    overflowState: DesktopEditOverflow = remember { DesktopEditOverflow() },
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = expanded
    val transition = rememberTransition(state)
    val scale by transition.animateFloat(transitionSpec = {
        // Glasmio c0c1950 compact toolbar easing.
        tween(180, easing = CubicBezierEasing(.23f, 1f, .32f, 1f))
    }) { if (it) 1f else 0f }
    LaunchedEffect(expanded) { if (!expanded) overflowState.reset() }
    val onFinish by rememberUpdatedState(onClosed)
    if (!expanded && !state.currentState && state.isIdle) return
    DisposableEffect(Unit) { onDispose { onFinish() } }

    val compact = primaryActions.filter { it.children.isEmpty() }.take(3)
    val overflow = primaryActions.filterNot { it in compact } + additionalItems
    if (compact.isEmpty() && overflow.isEmpty()) return
    val trackingSpec = spring<androidx.compose.ui.geometry.Offset>(dampingRatio = .85f, stiffness = 420f)
    val start by animateOffsetAsState(selectionBounds.topLeft, trackingSpec)
    val end by animateOffsetAsState(selectionBounds.bottomRight, trackingSpec)
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val inset = with(LocalDensity.current) { 12.dp.roundToPx() }
    val placement = remember(start, end, gap, inset) { EditToolbarPosition(Rect(start, end), gap, inset) }
    val colors = LocalGlassColors.current
    Popup(placement, onDismissRequest = { if (!overflowState.back()) onDismiss() }, properties = PopupProperties(focusable = expanded && ownsKeyboard)) {
        // A separate popup is not in the page SelectionContainer coordinate hierarchy.
        DisableSelection { GlassSurface(
            modifier.onGloballyPositioned { onToolbarBoundsChanged?.invoke(it.boundsInWindow()) }.graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, placement.pivotY)
            },
            backdrop = backdrop, shape = ContinuousRoundedRectangle(34.dp), material = NavigationGlassMaterial.RegularMedium,
        ) {
            if (overflowState.active) {
                DesktopEditOverflowRows(overflowState, overflow, compact, onDismiss, labels, expanded)
            } else Row(Modifier.widthIn(max = 360.dp).height(44.dp).padding(start = 20.dp, end = if (overflow.isEmpty()) 20.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                compact.forEachIndexed { index, item ->
                    if (index > 0) Box(Modifier.width(1.dp).height(18.dp).background(colors.content.copy(alpha = .18f)))
                    Box(
                        Modifier.height(44.dp)
                            .clickable(item.enabled && expanded, role = Role.Button) { item.onClick?.invoke() }
                            .padding(start = if (index == 0) 0.dp else 16.dp, end = if (index < compact.lastIndex || overflow.isNotEmpty()) 16.dp else 0.dp), contentAlignment = Alignment.Center,
                    ) { Text(item.title, color = colors.content.copy(alpha = if (item.enabled) 1f else .45f), fontSize = 15.sp, maxLines = 1) }
                }
                if (overflow.isNotEmpty()) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .background(if (colors.isDark) androidx.compose.ui.graphics.Color(0xFF373737) else androidx.compose.ui.graphics.Color(0xFFEDEDED))
                            .clickable(expanded, role = Role.Button) { overflowState.openRoot() },
                        contentAlignment = Alignment.Center,
                    ) { SfIcon("chevron.right", labels.more, size = 16.dp, tint = colors.content) }
                }
            }
        } }
    }
}

internal class DesktopEditOverflow {
    var path by mutableStateOf(emptyList<Int>())
        private set
    val active: Boolean get() = path.isNotEmpty()
    fun openRoot() { path = listOf(-1) }
    fun openChild(index: Int) { path = path + index }
    fun back(): Boolean {
        if (!active) return false
        path = path.dropLast(1)
        return true
    }
    fun reset() { path = emptyList() }
}

@Composable
private fun DesktopEditOverflowRows(
    state: DesktopEditOverflow,
    root: List<GlasmioCascadingMenuItem>,
    clipboardRows: List<GlasmioCascadingMenuItem>,
    close: () -> Unit,
    labels: GlasmioTextSelectionLabels,
    enabled: Boolean,
) {
    val colors = LocalGlassColors.current
    var current = root
    var title = labels.more
    for (index in state.path.drop(1)) {
        val item = current.getOrNull(index) ?: break
        title = item.title
        current = item.children
    }
    val itemKey = state.path
    Column(Modifier.width(238.dp).heightIn(max = 365.dp).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth().height(38.dp)
            .clickable(enabled, role = Role.Button) { state.back() }, verticalAlignment = Alignment.CenterVertically) {
            SfIcon("chevron.left", "Back", size = 16.dp, tint = colors.content)
            Text(title, color = colors.content, modifier = Modifier.padding(start = 8.dp))
        }
        if (itemKey.size == 1 && clipboardRows.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().height(42.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                clipboardRows.forEach { item ->
                    Text(item.title, color = colors.content.copy(alpha = if (item.enabled) 1f else .45f),
                        modifier = Modifier.clickable(enabled && item.enabled) { item.onClick?.invoke(); close() }
                            .padding(5.dp), maxLines = 1)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.separator))
        key(itemKey) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                current.forEachIndexed { index, item ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp)
                        .clickable(enabled && item.enabled, role = Role.Button) {
                            if (item.children.isNotEmpty()) state.openChild(index)
                            else item.onClick?.invoke()
                        }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        item.systemName?.let { SfIcon(it, null, size = 17.dp, tint = colors.content) }
                        Text(item.title, color = colors.content.copy(alpha = if (item.enabled) 1f else .45f),
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp), fontSize = 15.sp, maxLines = 2)
                        if (item.children.isNotEmpty()) SfIcon("chevron.right", null, size = 14.dp, tint = colors.content)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DesktopSelectionMenuProvider(
    modifier: Modifier = Modifier,
    additionalItems: List<GlasmioCascadingMenuItem> = emptyList(),
    labels: GlasmioTextSelectionLabels = GlasmioTextSelectionLabels(),
    backdrop: Backdrop = LocalBlurBackdrop.current,
    content: @Composable () -> Unit,
) {
    val currentExtras by rememberUpdatedState(additionalItems)
    val currentLabels by rememberUpdatedState(labels)
    val currentBackdrop by rememberUpdatedState(backdrop)
    val representation = remember {
        object : ContextMenuRepresentation {
            @Composable
            override fun Representation(state: ContextMenuState, items: () -> List<ContextMenuItem>) {
                var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
                val retained = remember { DesktopEditRetention() }
                val open = state.status as? ContextMenuState.Status.Open
                val root = coordinates?.takeIf { it.isAttached }
                Box(Modifier.onGloballyPositioned { coordinates = it }) {
                    val current = if (root != null && open != null) {
                        val bounds = Rect(root.localToWindow(open.rect.topLeft), root.localToWindow(open.rect.bottomRight))
                        DesktopEditPresentation(bounds, items().map { item ->
                            GlasmioCascadingMenuItem(item.label, enabled = item.enabled, onClick = {
                                state.status = ContextMenuState.Status.Closed
                                item.onClick()
                            })
                        })
                    } else null
                    SideEffect { if (current != null) retained.last = current }
                    (current ?: retained.last)?.let { menu ->
                        if (menu.bounds.isFinite) GlasmioTextSelectionMenu(
                            menu.bounds, menu.actions, { state.status = ContextMenuState.Status.Closed },
                            additionalItems = currentExtras, labels = currentLabels, backdrop = currentBackdrop,
                            expanded = current != null, onClosed = { if (state.status == ContextMenuState.Status.Closed) retained.last = null },
                        )
                    }
                }
            }
        }
    }
    CompositionLocalProvider(LocalContextMenuRepresentation provides representation) { Box(modifier) { content() } }
}

private class DesktopEditRetention(var last: DesktopEditPresentation? = null)
private data class DesktopEditPresentation(val bounds: Rect, val actions: List<GlasmioCascadingMenuItem>)

internal class EditToolbarPosition(private val bounds: Rect, private val gap: Int, private val inset: Int) : PopupPositionProvider {
    var pivotY: Float = 0f
        private set
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val width = popupContentSize.width
        val height = popupContentSize.height
        val left = inset.coerceAtMost(windowSize.width / 2)
        val top = inset.coerceAtMost(windowSize.height / 2)
        val right = windowSize.width - left
        val bottom = windowSize.height - top
        val above = bounds.top - gap - height
        val below = bounds.bottom + gap
        val desiredY = when {
            below + height <= bottom -> below
            above >= top -> above
            bottom - below >= bounds.top - gap - top -> below
            else -> above
        }
        val x = bounds.left.toInt().coerceIn(left, (right - width).coerceAtLeast(left))
        val y = desiredY.toInt().coerceIn(top, (bottom - height).coerceAtLeast(top))
        pivotY = if (y >= bounds.center.y) 0f else 1f
        return IntOffset(x, y)
    }
}
