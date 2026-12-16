// Ported from Glasmio (c0c1950), copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import io.github.lladlam.winglass.core.*
import io.github.lladlam.winglass.glass.*
import io.github.lladlam.winglass.glass.render.Backdrop
import kotlin.math.roundToInt

@Composable
fun <T> GlasmioSegmentedControl(
    items: List<Pair<T, String>>,
    selected: T?,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    positionAnimation: Animatable<Float, AnimationVector1D>? = null,
    height: Dp = 32.dp,
    enabled: Boolean = true,
    deferSelection: Boolean = false,
    itemContent: (@Composable BoxScope.(value: T, selected: Boolean) -> Unit)? = null,
) {
    require(items.isNotEmpty())
    require(height.value.isFinite() && height > 4.dp) { "Segment height must be finite and greater than 4 dp." }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val isLight = !colors.isDark
    val selectedIndex = if (selected == null) -1 else items.indexOfFirst { it.first == selected }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentDeferSelection by rememberUpdatedState(deferSelection)
    val currentItems by rememberUpdatedState(items)
    val currentOnSelected by rememberUpdatedState(onSelected)
    val scope = rememberCoroutineScope()
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val trackColor = colors.segmentedControlBackground.let {
        if (appearance.reduceTransparency) it.compositeOver(colors.elevatedBackground) else it
    }
    val indicatorHeight = height - 4.dp
    val indicatorColor = if (isLight) Color.White else Color(0xFF636366)

    // The native background and lifted label planes have independent recordings.
    val dragCoordinateSpace = remember { mutableStateOf<LayoutCoordinates?>(null) }
    BoxWithConstraints(
        modifier.swipeBackExcluded(enabled).fillMaxWidth().height(height)
            .selectableGroup().alpha(if (enabled) 1f else .45f)
            .onGloballyPositioned { dragCoordinateSpace.value = it },
    ) {
        val density = LocalDensity.current
        val measuredWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else with(LocalDensity.current) {
            (88.dp * items.size).roundToPx()
        }
        val contentWidthPx = measuredWidth.coerceAtLeast(items.size).toFloat()
        val tabWidthPx = contentWidthPx / items.size
        val insetPx = with(density) { 2.dp.toPx() }
        val indicatorWidthPx = (tabWidthPx - 2f * insetPx).coerceAtLeast(1f)
        val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
        fun positionOf(index: Int): Float = index.coerceAtLeast(0) * tabWidthPx
        fun logicalX(position: Offset): Float = if (isLtr) position.x else contentWidthPx - position.x
        fun indexAt(x: Float): Int = (x / tabWidthPx).toInt().coerceIn(0, items.lastIndex)

        val motion = remember(scope, tabWidthPx, indicatorWidthPx, indicatorHeightPx, density, items.size, isLtr, positionAnimation) {
            var touchAnchor = 0f
            NavigationTabMotion(
                animationScope = scope,
                isTopBar = false,
                density = density.density,
                initialCenterPx = positionAnimation?.value?.times(tabWidthPx) ?: positionOf(selectedIndex),
                initialWidthPx = indicatorWidthPx,
                heightPx = indicatorHeightPx,
                dragCoordinateSpace = { dragCoordinateSpace.value },
                onDragStarted = { position ->
                    val x = logicalX(position)
                    touchAnchor = (x - centerPx - tabWidthPx / 2f).coerceIn(-indicatorWidthPx / 2f, indicatorWidthPx / 2f)
                },
                onDragStopped = { position, isTap ->
                    val target = indexAt(logicalX(position))
                    val restingIndex = if (currentDeferSelection || isTap) currentSelectedIndex else target
                    moveTo(positionOf(if (restingIndex >= 0) restingIndex else target), indicatorWidthPx)
                    if (currentEnabled) currentOnSelected(currentItems[target].first)
                },
                onDragCancelled = {
                    moveTo(positionOf(currentSelectedIndex), indicatorWidthPx)
                },
                onDrag = { position, _ ->
                    val center = (logicalX(position) - tabWidthPx / 2f - touchAnchor)
                        .coerceIn(0f, positionOf(items.lastIndex))
                    moveTo(center, indicatorWidthPx, tracking = true)
                },
                sharedPositionAnimation = positionAnimation,
                positionStepPx = tabWidthPx,
            )
        }
        var pressedIndex by remember(motion) { mutableIntStateOf(-1) }
        LaunchedEffect(selectedIndex, enabled, motion) {
            if (!enabled) motion.cancelPress()
            if (selectedIndex >= 0 && !motion.isDragging) motion.moveTo(positionOf(selectedIndex), indicatorWidthPx)
        }
        val onUserSelected: (T) -> Unit = remember(motion) {
            { value ->
                if (currentEnabled) {
                    motion.press()
                    currentOnSelected(value)
                    motion.release()
                }
            }
        }
        val isLifted by remember(motion) { derivedStateOf { motion.pressProgress > 0.0001f } }
        val useGlass = appearance.usesRefraction && isLifted
        val indicatorFlex = Modifier.graphicsLayer {
            scaleX = motion.scaleX
            scaleY = motion.scaleY
            translationX = if (isLtr) motion.flexOffsetPx else -motion.flexOffsetPx
        }
        Box(Modifier.fillMaxSize().background(trackColor, ConvexCapsule))
        val indicatorPosition = Modifier
            .graphicsLayer {
                val center = tabWidthPx / 2f + motion.centerPx
                val physicalCenter = if (isLtr) center else contentWidthPx - center
                translationX = physicalCenter - size.width / 2f
                translationY = insetPx
            }
            .height(indicatorHeight)
            .layout { measurable, constraints ->
                val width = indicatorWidthPx.roundToInt()
                val child = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(width, child.height) { child.place(0, 0) }
            }
        if (selectedIndex >= 0 && !useGlass) {
            Box(Modifier.align(AbsoluteAlignment.TopLeft).then(indicatorPosition).then(indicatorFlex)
                .background(indicatorColor, ConvexCapsule))
        }
        Row(Modifier.fillMaxSize().clip(ConvexCapsule).padding(vertical = 2.dp)) {
            SegmentedTabContent(items, selectedIndex, onUserSelected, enabled, itemContent, pressedIndex = pressedIndex)
        }
        if (useGlass && selectedIndex >= 0) {
            GlassControlLens(
                NativeControlLensStyle.SegmentedIndicator,
                motion.pressProgress,
                Modifier.align(AbsoluteAlignment.TopLeft).then(indicatorPosition).then(indicatorFlex)
                    .desktopControlLensGeometry(NativeControlLensStyle.SegmentedIndicator, { motion.pressProgress })
                    .clearAndSetSemantics { },
                backdrop,
                indicatorColor.copy(alpha = .21f),
            ) {
                // Record the entire label row into the indicator's moving local viewport.
                // The GlassControlLens capture reuses this draw and suppresses its ordinary paint.
                Row(Modifier.layout { measurable, constraints ->
                    val child = measurable.measure(Constraints.fixed(contentWidthPx.roundToInt(), constraints.maxHeight))
                    val center = tabWidthPx / 2f + motion.centerPx
                    val physicalCenter = if (isLtr) center else contentWidthPx - center
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        child.place((constraints.maxWidth / 2f - physicalCenter).roundToInt(), 0)
                    }
                }) {
                    SegmentedTabContent(items, selectedIndex, onUserSelected, false, itemContent, interactive = false)
                }
            }
        }
        if (enabled) {
            // Input stays stationary while the selection previews, stretches and settles.
            val canTrackFrom: (Offset) -> Boolean = remember(motion) {
                { indexAt(logicalX(it)) == currentSelectedIndex }
            }
            val onPressChange: (Offset?) -> Unit = remember(motion) {
                { position ->
                    pressedIndex = position?.let { indexAt(logicalX(it)) }
                        ?.takeUnless { it == currentSelectedIndex } ?: -1
                }
            }
            Box(Modifier.fillMaxSize().then(motion.gestureModifier(
                canTrackFrom = canTrackFrom,
                onPressChange = onPressChange,
            )))
        }
    }
}

@Composable
private fun <T> androidx.compose.foundation.layout.RowScope.SegmentedTabContent(
    items: List<Pair<T, String>>,
    selectedIndex: Int,
    onSelected: (T) -> Unit,
    enabled: Boolean,
    itemContent: (@Composable BoxScope.(value: T, selected: Boolean) -> Unit)?,
    interactive: Boolean = true,
    pressedIndex: Int = -1,
) {
    val colors = LocalGlassColors.current
    items.forEachIndexed { index, (key, label) ->
        val isSelected = index == selectedIndex
        val pressed = index == pressedIndex
        val contentColor by animateColorAsState(
            targetValue = if (pressed) colors.secondaryContent else colors.content,
            animationSpec = tween(if (pressed) 60 else 140),
            label = "Segment press color",
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(ConvexCapsule)
                .then(if (interactive) Modifier.selectable(
                    selected = isSelected,
                    enabled = enabled,
                    interactionSource = null,
                    indication = null,
                    role = Role.Tab,
                    onClick = { if (enabled) onSelected(key) },
                ) else Modifier)
                .then(if (itemContent != null) Modifier.semantics { contentDescription = label } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (itemContent == null) Text(
                label,
                style = IosTypography.caption.copy(fontSize = 13.sp, lineHeight = 15.513672.sp),
                color = contentColor,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
            ) else CompositionLocalProvider(
                LocalContentColor provides contentColor,
            ) {
                Box(Modifier.clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                    itemContent(key, isSelected)
                }
            }
        }
    }
}
