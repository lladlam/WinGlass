package io.github.lladlam.winglass.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.glasmioString
import io.github.lladlam.winglass.glass.*
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun <T> DesktopNavigationCapsule(
    items: List<GlasmioTabItem<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier,
    style: GlasmioNavigationBarStyle,
    compact: Boolean,
    backdrop: Backdrop,
    drawSurface: Boolean = true,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    onReselect: ((T) -> Unit)? = null,
    hideItem: (T) -> Boolean = { false },
    distributePortraitItems: Boolean = false,
    morphProgress: State<Float>? = null,
    compactItemKey: T? = null,
    onExpand: (() -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    val appearance = GlasmioTheme.appearance
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val height = style.surfaceHeight - 8.dp
    val heightPx = with(density) { height.toPx() }
    val visibleItems = items.filterNot { hideItem(it.key) }
    val morph = morphProgress?.value?.let(::normalizedBottomCompact) ?: 0f
    val compactTarget = compactItemKey ?: selected
    val compactOwnsInput = morphProgress != null && bottomCompactOwnsInput(morph)
    val compactDescription = items.firstOrNull { it.key == compactTarget }?.contentDescription
    val showNonselected = if (morphProgress == null) 1f else (1f - morph / .70f).coerceIn(0f, 1f)
    val currentItems by rememberUpdatedState(visibleItems)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelected by rememberUpdatedState(onSelected)
    val currentReselect by rememberUpdatedState(onReselect)
    val frames = remember { mutableStateMapOf<T, Rect>() }
    val cellCoordinates = remember { mutableMapOf<T, LayoutCoordinates>() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var inputWidth by remember { mutableIntStateOf(0) }
    fun refreshFrame(key: T, cell: LayoutCoordinates, host: LayoutCoordinates? = coordinates) {
        if (host?.isAttached == true && cell.isAttached) {
            val bounds = host.localBoundingBoxOf(cell, clipBounds = false)
            if (bounds.width > 0f && bounds.height > 0f) frames[key] = bounds
        }
    }
    val selectedFrame = frames[selected]
    fun targetAt(x: Float): GlasmioTabItem<T>? = currentItems
        .mapNotNull { item -> frames[item.key]?.let { item to it } }
        .minByOrNull { (_, frame) -> abs(frame.center.x - x) }
        ?.first
    val motion = remember(scope, density.density, heightPx) {
        var dragAnchor = 0f
        NavigationTabMotion(
            animationScope = scope, isTopBar = false, density = density.density,
            initialCenterPx = selectedFrame?.center?.x ?: 0f,
            initialWidthPx = selectedFrame?.width ?: 1f,
            heightPx = heightPx, dragCoordinateSpace = { coordinates },
            onDragStarted = { position ->
                dragAnchor = (position.x - centerPx).coerceIn(-widthPx / 2f, widthPx / 2f)
            },
            onDragStopped = { position, isTap ->
                val target = targetAt(position.x)
                if (target != null) {
                    frames[target.key]?.let { moveTo(it.center.x, it.width) }
                    if (target.key != currentSelected) currentOnSelected(target.key)
                    // The stationary gesture plane consumes real mouse taps before the
                    // cell's semantic click. Forward a reselect here only for an actual
                    // tap in the selected cell, never a drag returning to that cell.
                    else if (isTap && frames[target.key]?.contains(position) == true) currentReselect?.invoke(target.key)
                }
            },
            onDragCancelled = { frames[currentSelected]?.let { moveTo(it.center.x, it.width) } },
            onDrag = { position, _ ->
                val min = currentItems.minOfOrNull { frames[it.key]?.center?.x ?: centerPx } ?: centerPx
                val max = currentItems.maxOfOrNull { frames[it.key]?.center?.x ?: centerPx } ?: centerPx
                val center = (position.x - dragAnchor).coerceIn(min, max)
                val nearestWidth = targetAt(center)?.let { frames[it.key]?.width } ?: widthPx
                moveTo(center, nearestWidth, tracking = true)
            },
        )
    }
    var initialized by remember(motion) { mutableStateOf(false) }
    val maintainIndicator = morphProgress == null || morph < .08f
    LaunchedEffect(selectedFrame, motion, maintainIndicator) {
        if (maintainIndicator && selectedFrame != null && !motion.isDragging) {
            if (!initialized) {
                motion.snapTo(selectedFrame.center.x, selectedFrame.width)
                initialized = true
            } else motion.moveTo(selectedFrame.center.x, selectedFrame.width)
        }
    }
    val onActivate: (T) -> Unit = remember(motion) {
        { key ->
            if (key != currentSelected) {
                motion.press()
                frames[key]?.let { motion.moveTo(it.center.x, it.width) }
                currentOnSelected(key)
                motion.release()
            } else currentReselect?.invoke(key)
        }
    }
    val canTrack: (Offset) -> Boolean = remember(motion) {
        { pos -> frames[currentSelected]?.contains(pos) == true }
    }
    val showLift = initialized && appearance.usesRefraction && motion.pressProgress > 0f && morph < .05f
    val coating = colors.accent.copy(alpha = .17f * (1f - morph / .72f).coerceIn(0f, 1f))
    val owner = LocalDesktopBottomContact.current?.takeIf { drawSurface && it.backdrop === backdrop }
    val bottomSources = owner?.bottomLens?.takeIf { showLift && selectedFrame != null && inputWidth > 0 }
    if (bottomSources != null) {
        val lensId = remember { Any() }
        DisposableEffect(bottomSources, lensId) {
            bottomSources.begin(lensId)
            onDispose { bottomSources.end(lensId) }
        }
    }
    val distribute = distributePortraitItems && style == GlasmioNavigationBarStyle.Portrait
    val capsule: @Composable BoxScope.() -> Unit = {
        BoxWithConstraints(
            Modifier.padding(4.dp)
                .then(when {
                    morphProgress != null -> Modifier.fillMaxSize().then(if (morph > .05f) Modifier.clipToBounds() else Modifier)
                    distribute -> Modifier.fillMaxWidth()
                    else -> Modifier.horizontalScroll(rememberScrollState())
                })
                .then(if (compactOwnsInput) Modifier else Modifier.selectableGroup())
                .onGloballyPositioned { host ->
                    coordinates = host
                    inputWidth = host.size.width
                    cellCoordinates.forEach { (key, cell) -> refreshFrame(key, cell, host) }
                },
        ) {
            val indicator = Modifier.align(AbsoluteAlignment.TopLeft)
                .graphicsLayer {
                    translationX = motion.centerPx - size.width / 2f + motion.flexOffsetPx
                    scaleX = motion.scaleX
                    scaleY = motion.scaleY
                }
                .height(height)
                .layout { measurable, constraints ->
                    val w = motion.widthPx.roundToInt().coerceIn(1, 4096)
                    val child = measurable.measure(Constraints.fixed(w, constraints.maxHeight))
                    layout(w, child.height) { child.place(0, 0) }
                }
            if (initialized && selectedFrame != null && !showLift) {
                Box(indicator.background(coating, ConvexCapsule))
            }
            val slot = if (distribute && maxWidth != androidx.compose.ui.unit.Dp.Infinity)
                maxWidth / visibleItems.size.coerceAtLeast(1) else androidx.compose.ui.unit.Dp.Infinity
            val tabCells: @Composable () -> Unit = {
                visibleItems.forEach { item ->
                    key(item.key) {
                        val chosen = item.key == selected
                        DisposableEffect(item.key) {
                            onDispose { cellCoordinates.remove(item.key); frames.remove(item.key) }
                        }
                        val keepsIcon = item.key == compactTarget
                        val exposed = !compactOwnsInput && (keepsIcon || showNonselected > .03f)
                        val tabInput = if (exposed) Modifier.semantics { contentDescription = item.contentDescription }
                            .selectable(chosen, interactionSource = null, indication = null, role = Role.Tab,
                                onClick = { onActivate(item.key) })
                        else Modifier.clearAndSetSemantics { hideFromAccessibility() }
                        val dimensions = if (morphProgress == null)
                            Modifier.widthIn(min = minOf(slot, if (compact) 44.dp else 58.dp), max = slot).heightIn(min = height)
                        else Modifier
                        Box(
                            dimensions
                                .onGloballyPositioned { cell ->
                                    cellCoordinates[item.key] = cell
                                    refreshFrame(item.key, cell)
                                    if (cell.isAttached && (exposed || keepsIcon)) onItemBoundsChanged?.invoke(item.key, cell.boundsInWindow())
                                }
                                .clip(ConvexCapsule)
                                .alpha(if (keepsIcon) 1f else showNonselected)
                                .then(tabInput),
                            contentAlignment = Alignment.Center,
                        ) {
                            DesktopNavigationTabLabel(item, style, compact, chosen || (keepsIcon && compactOwnsInput),
                                morphProgress?.let { morph })
                        }
                    }
                }
            }
            if (morphProgress == null) {
                Row(
                    modifier = if (distribute) Modifier.fillMaxWidth() else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (distribute) Arrangement.SpaceBetween else Arrangement.spacedBy(2.dp),
                ) { tabCells() }
            } else {
                Layout(content = tabCells, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight
                    val shared = (width / measurables.size.coerceAtLeast(1)).coerceAtLeast(0)
                    val target = visibleItems.indexOfFirst { it.key == compactTarget }
                    val slots = measurables.mapIndexed { index, item ->
                        // At either end we avoid negative widths even for a very narrow window.
                        val floor = minOf(shared, 58.dp.roundToPx())
                        val currentMax = if (index == target) maxOf(shared, (width * morph).roundToInt()) else shared
                        item.measure(Constraints(minWidth = minOf(floor, currentMax),
                            maxWidth = currentMax, minHeight = height, maxHeight = height))
                    }
                    val space = (width - slots.sumOf { it.width }).coerceAtLeast(0)
                    layout(width, height) {
                        var edge = 0
                        slots.forEachIndexed { index, cell ->
                            val natural = edge + if (slots.size > 1) space * index / (slots.size - 1) else space / 2
                            val landing = (width - cell.width) / 2
                            val x = (natural + (landing - natural) * morph).roundToInt()
                            cell.placeRelative(x, 0, zIndex = if (index == target) 1f else 0f)
                            edge += cell.width
                        }
                    }
                }
            }
            if (showLift && selectedFrame != null && inputWidth > 0) {
                desktopGlassControlLens(
                    NativeControlLensStyle.TabBarIndicator,
                    motion.pressProgress,
                    indicator.desktopControlLensGeometry(NativeControlLensStyle.TabBarIndicator, { motion.pressProgress })
                        .clearAndSetSemantics { },
                    backdrop, coating, bottomSources,
                ) {
                    // Crop the same width/position-scanned label plane to the animated viewport.
                    Box(Modifier.layout { measurable, constraints ->
                        val child = measurable.measure(Constraints.fixed(inputWidth, constraints.maxHeight))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            child.place((constraints.maxWidth / 2f - motion.centerPx).roundToInt(), 0)
                        }
                    }) {
                        visibleItems.forEach { item ->
                            val bounds = frames[item.key] ?: return@forEach
                            Box(
                                Modifier.align(AbsoluteAlignment.CenterLeft)
                                    .absoluteOffset { androidx.compose.ui.unit.IntOffset(bounds.left.roundToInt(), 0) }
                                    .width(with(density) { bounds.width.toDp() }),
                                contentAlignment = Alignment.Center,
                            ) {
                                DesktopNavigationTabLabel(item, style, compact, item.key == selected)
                            }
                        }
                    }
                }
            }
            if (!compactOwnsInput && selectedFrame != null) {
                Box(Modifier.matchParentSize().then(motion.gestureModifier(canTrackFrom = canTrack)))
            }
        }
    }
    val expandLabel = glasmioString("expand")
    val outer = if (compactOwnsInput && onExpand != null) modifier.semantics {
        contentDescription = "$expandLabel: ${compactDescription.orEmpty()}"
    }.clickable(role = Role.Button, onClick = onExpand) else modifier
    when {
        owner != null -> Box(outer.bottomContactMember(owner), content = capsule)
        drawSurface -> GlassSurface(outer, backdrop, cornerRadius = 1000.dp, shape = ConvexCapsule, content = capsule)
        else -> Box(outer, content = capsule)
    }
}

@Composable
private fun <T> DesktopNavigationTabLabel(
    item: GlasmioTabItem<T>,
    style: GlasmioNavigationBarStyle,
    compact: Boolean,
    chosen: Boolean,
    morph: Float? = null,
) {
    val colors = GlasmioTheme.colors
    val color = if (chosen) colors.accent else colors.content
    val label: @Composable () -> Unit = {
        if (morph == null) {
            AnimatedVisibility(!compact) {
                Text(item.label, style = IosTypography.caption, color = color,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            val reveal = (1f - morph / .72f).coerceIn(0f, 1f)
            if (reveal > 0f) Text(item.label, Modifier.alpha(reveal).layout { m, c ->
                val child = m.measure(c.copy(minWidth = 0, minHeight = 0))
                val w = if (style == GlasmioNavigationBarStyle.Horizontal) (child.width * reveal).roundToInt() else child.width
                val h = if (style == GlasmioNavigationBarStyle.Portrait) (child.height * reveal).roundToInt() else child.height
                layout(w, h) { child.placeRelative(0, 0) }
            }, style = IosTypography.caption, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val symbolSize = style.iconSize + (28.dp - style.iconSize) * (morph ?: 0f)
    val icon: @Composable () -> Unit = { SfIcon(item.symbol, null, tint = color, size = symbolSize) }
    if (style == GlasmioNavigationBarStyle.Horizontal) {
        Row(Modifier.padding(horizontal = 10.dp * (1f - (morph ?: 0f))),
            horizontalArrangement = Arrangement.spacedBy(6.dp * (1f - (morph ?: 0f))),
            verticalAlignment = Alignment.CenterVertically) { icon(); label() }
    } else {
        Column(Modifier.padding(horizontal = 9.dp * (1f - (morph ?: 0f))), horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            label()
        }
    }
}
