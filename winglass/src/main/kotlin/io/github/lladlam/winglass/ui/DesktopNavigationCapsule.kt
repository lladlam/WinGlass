package io.github.lladlam.winglass.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import io.github.lladlam.winglass.core.LocalGlassDimensions
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.glasmioString
import io.github.lladlam.winglass.glass.*
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.rememberCombinedBackdrop
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.DesktopButtonMotion
import io.github.lladlam.winglass.DesktopButtonPressOwner
import io.github.lladlam.winglass.ToolbarContactPress
import io.github.lladlam.winglass.desktopButtonSpring
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val topTabPadding = 10.dp
private val tabLabelGap = 6.dp
private val tabCellGap = 2.dp
private val tabCapsulePadding = 4.dp
private val fullMinTabWidth = 58.dp
private val topSidebarActionWidth = 54.dp
internal val LocalDesktopTopTabPadding = staticCompositionLocalOf { topTabPadding }
internal val LocalDesktopTopTabOptics = staticCompositionLocalOf { false }

/** Natural width even when the live navigation capsule has to scroll. */
@Composable
fun glasmioTopNavigationPreferredWidth(
    items: List<GlasmioTabItem<*>>,
    separateTrailing: Boolean,
    sidebarButton: Boolean,
): Dp = desktopTopNavigationPreferredWidth(items, separateTrailing, sidebarButton, insideSidebar = false)

@Composable
internal fun desktopTopNavigationPreferredWidth(
    items: List<GlasmioTabItem<*>>,
    separateTrailing: Boolean,
    sidebarButton: Boolean,
    insideSidebar: Boolean,
): Dp {
    val density = LocalDensity.current
    val measure = rememberTextMeasurer()
    val iconSize = LocalGlassDimensions.current.iconButtonSize
    val separate = separateTrailing && items.size > 1
    val cells = if (separate) items.dropLast(1) else items
    val extras = (if (separate) 1 else 0) + (if (sidebarButton && !insideSidebar) 1 else 0)
    val leadingSlot = sidebarButton && insideSidebar
    return with(density) {
        val gap = tabLabelGap.roundToPx()
        val icon = GlasmioNavigationBarStyle.Horizontal.iconSize.roundToPx()
        val padding = 2 * topTabPadding.roundToPx()
        val row = cells.sumOf { item -> maxOf(fullMinTabWidth.roundToPx(), icon + gap + padding +
            measure.measure(AnnotatedString(item.label), IosTypography.caption, maxLines = 1).size.width) }
        val count = cells.size + if (leadingSlot) 1 else 0
        (row + (if (leadingSlot) topSidebarActionWidth.roundToPx() else 0) +
            (count - 1).coerceAtLeast(0) * tabCellGap.roundToPx() +
            2 * tabCapsulePadding.roundToPx() + extras * (iconSize.roundToPx() + 8.dp.roundToPx())).toDp()
    }
}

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
    onItemIconBoundsChanged: ((T, Rect) -> Unit)? = null,
    onReselect: ((T) -> Unit)? = null,
    hideItem: (T) -> Boolean = { false },
    distributePortraitItems: Boolean = false,
    morphProgress: State<Float>? = null,
    platterCompactSize: Dp = style.surfaceHeight,
    platterExpandedWidth: (() -> Float)? = null,
    compactItemKey: T? = null,
    onExpand: (() -> Unit)? = null,
    interactive: Boolean = true,
    leadingSidebarAction: (() -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    val appearance = GlasmioTheme.appearance
    val isAdaptiveTop = LocalDesktopTopTabOptics.current
    val hasSidebarAction = leadingSidebarAction != null && isAdaptiveTop && morphProgress == null
    val tabsInset = if (hasSidebarAction) topSidebarActionWidth + tabCellGap else 0.dp
    val tabsInsetPx = with(LocalDensity.current) { tabsInset.toPx() }
    val ltr = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Ltr
    val rejectSidebarRelease by rememberUpdatedState<(Float, Int) -> Boolean> { x, width ->
        hasSidebarAction && isTopSidebarSlot(x, width, tabsInsetPx, ltr)
    }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val height = style.surfaceHeight - 8.dp
    val heightPx = with(density) { height.toPx() }
    val visibleItems = items.filterNot { hideItem(it.key) }
    val morph = morphProgress?.value?.let(::normalizedBottomCompact) ?: 0f
    val compactTarget = compactItemKey ?: selected
    val compactOwnsInput = morphProgress != null && bottomCompactOwnsInput(morph)
    val compactDescription = items.firstOrNull { it.key == compactTarget }?.contentDescription
    val showNonselected = if (morphProgress == null) 1f else desktopBottomLabelAlpha(morph)
    val shellPointer = remember { TopTabShellPointer() }
    var outerWidth by remember { mutableIntStateOf(0) }
    val drivesTopShell = isAdaptiveTop && interactive && drawSurface && appearance.usesRefraction
    val shellVisual = if (drivesTopShell) {
        DisposableEffect(shellPointer) { onDispose { shellPointer.onPress(null) } }
        rememberTopTabShellVisual(shellPointer, outerWidth, with(density) { tabCapsulePadding.toPx() })
    } else null
    val owner = LocalDesktopBottomContact.current?.takeIf { drawSurface && it.backdrop === backdrop }
    val bottomLight = if (owner != null && interactive && appearance.usesRefraction)
        remember(scope) { DesktopButtonMotion(scope) } else null
    var platterPointer by remember(bottomLight) { mutableStateOf(false) }
    val compactInteraction = if (bottomLight != null && compactOwnsInput) remember { MutableInteractionSource() } else null
    val compactPressed = compactInteraction?.collectIsPressedAsState()?.value == true
    val pointerPressed = bottomLight != null && (platterPointer || compactPressed)
    val compactSizeDp = platterCompactSize.value
    val platterLength = if (compactOwnsInput || compact) compactSizeDp
        else platterExpandedWidth?.invoke()?.takeIf { it > 0f } ?: outerWidth / density.density
    val puff = if (bottomLight != null) {
        val spring = remember(platterLength, pointerPressed) { desktopBottomPlatterSpring(platterLength, pointerPressed) }
        animateFloatAsState(if (pointerPressed) 1f else 0f, spring, .001f, label = "Bottom platter")
    } else null
    // Keep layout/input geometry stationary. Only the shell and visible artwork read the puff.
    fun platterScale(): Float = puff?.let {
        val observedDp = outerWidth / density.density
        val progress = morphProgress?.value ?: if (compact) 1f else 0f
        val fullDp = platterExpandedWidth?.invoke()?.takeIf { it > 0f } ?: observedDp
        desktopBottomPlatterScale(fullDp, style.surfaceHeight.value, compactSizeDp, progress, it.value)
    } ?: 1f
    val gesturePress: ((Offset?) -> Unit)? = remember(drivesTopShell, shellPointer, bottomLight) {
        if (bottomLight == null && !drivesTopShell) null else { position ->
            if (drivesTopShell) shellPointer.onPress(position)
            if (bottomLight != null) {
                platterPointer = position != null
                if (position != null) bottomLight.down(DesktopButtonPressOwner.Pointer, position, desktopButtonSpring(true, false, 120f))
                else bottomLight.up(DesktopButtonPressOwner.Pointer, desktopButtonSpring(false, false, 120f))
            }
        }
    }
    DisposableEffect(bottomLight) { onDispose { bottomLight?.cancel() } }
    val currentItems by rememberUpdatedState(visibleItems)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelected by rememberUpdatedState(onSelected)
    val currentReselect by rememberUpdatedState(onReselect)
    val frames = remember { mutableStateMapOf<T, Rect>() }
    val cellCoordinates = remember { mutableMapOf<T, LayoutCoordinates>() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lensAnchor by remember { mutableStateOf<LayoutCoordinates?>(null) }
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
    val motion = remember(scope, density.density, heightPx, isAdaptiveTop, bottomLight) {
        var dragAnchor = 0f
        NavigationTabMotion(
            animationScope = scope, isTopBar = isAdaptiveTop, density = density.density,
            initialCenterPx = selectedFrame?.center?.x ?: 0f,
            initialWidthPx = selectedFrame?.width ?: 1f,
            heightPx = heightPx, dragCoordinateSpace = { coordinates },
            onDragStarted = { position ->
                dragAnchor = (position.x - centerPx).coerceIn(-widthPx / 2f, widthPx / 2f)
            },
            onDragStopped = { position, isTap ->
                val target = if (rejectSidebarRelease(position.x, inputWidth)) null else targetAt(position.x)
                if (target != null) {
                    frames[target.key]?.let { moveTo(it.center.x, it.width) }
                    if (target.key != currentSelected) currentOnSelected(target.key)
                    // The stationary gesture plane consumes real mouse taps before the
                    // cell's semantic click. Forward a reselect here only for an actual
                    // tap in the selected cell, never a drag returning to that cell.
                    else if (isTap && frames[target.key]?.contains(position) == true) currentReselect?.invoke(target.key)
                } else frames[currentSelected]?.let { moveTo(it.center.x, it.width) }
            },
            onDragCancelled = { frames[currentSelected]?.let { moveTo(it.center.x, it.width) } },
            onDrag = { position, _ ->
                shellPointer.move(position.x)
                bottomLight?.move(position)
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
    val onActivate: (T) -> Unit = remember(motion, bottomLight) {
        { key ->
            frames[key]?.let { place ->
                bottomLight?.let { light ->
                    light.down(DesktopButtonPressOwner.Keyboard, place.center, desktopButtonSpring(true, false, 120f))
                    scope.launch {
                        delay(80)
                        light.up(DesktopButtonPressOwner.Keyboard, desktopButtonSpring(false, false, 120f))
                    }
                }
            }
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
    LaunchedEffect(isAdaptiveTop, interactive, motion) {
        if (isAdaptiveTop && !interactive) motion.cancelPress()
    }
    val showLift = initialized && appearance.usesRefraction && motion.pressProgress > 0f && morph < .05f &&
        (!isAdaptiveTop || interactive)
    val coating = if (isAdaptiveTop) colors.content.copy(alpha = .10f)
        else colors.accent.copy(alpha = .17f * (1f - morph / .72f).coerceIn(0f, 1f))
    val ownsTopTrack = isAdaptiveTop && drawSurface && interactive && appearance.usesRefraction
    val trackPlane = if (ownsTopTrack) rememberDesktopRasterPlane("TOP_TAB_TRACK", showLift) else null
    val labelsPlane = if (ownsTopTrack) rememberDesktopRasterPlane("TOP_TAB_LABELS", showLift) else null
    val trackSource = if (trackPlane != null) rememberCombinedBackdrop(backdrop, trackPlane) else backdrop
    val bottomSources = owner?.bottomLens?.takeIf { showLift && selectedFrame != null && inputWidth > 0 }
    if (bottomSources != null) {
        val lensId = remember { Any() }
        DisposableEffect(bottomSources, lensId) {
            bottomSources.begin(lensId, { lensAnchor }, { motion.pressProgress })
            onDispose { bottomSources.end(lensId) }
        }
    }
    val distribute = distributePortraitItems && style == GlasmioNavigationBarStyle.Portrait
    val capsule: @Composable BoxScope.() -> Unit = {
        BoxWithConstraints(
            Modifier.padding(tabCapsulePadding)
                .then(when {
                    morphProgress != null -> Modifier.fillMaxSize().then(if (morph > .05f) Modifier.clipToBounds() else Modifier)
                    distribute -> Modifier.fillMaxWidth()
                    else -> Modifier.horizontalScroll(rememberScrollState(), enabled = interactive)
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
                    val panel = platterScale()
                    val pivot = inputWidth / 2f
                    translationX = pivot + (motion.centerPx + motion.flexOffsetPx - pivot) * panel - size.width / 2f
                    scaleX = motion.scaleX * panel
                    scaleY = motion.scaleY * panel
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
                        val exposed = interactive && !compactOwnsInput && (keepsIcon || showNonselected > .03f)
                        val tabInput = if (exposed) Modifier.semantics { contentDescription = item.contentDescription }
                            .selectable(chosen, interactionSource = null, indication = null, role = Role.Tab,
                                onClick = { onActivate(item.key) })
                        else Modifier.clearAndSetSemantics { hideFromAccessibility() }
                        val dimensions = if (morphProgress == null)
                            Modifier.widthIn(min = minOf(slot, if (compact) 44.dp else fullMinTabWidth), max = slot).heightIn(min = height)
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
                            val paint = if (puff != null) Modifier.graphicsLayer {
                                val center = frames[item.key]?.center?.x ?: inputWidth / 2f
                                val panel = platterScale()
                                val spacing = (frames[item.key]?.width ?: motion.widthPx).coerceAtLeast(1f)
                                val local = desktopBottomPlatterLabelScale((motion.centerPx - center) / spacing, panel,
                                    if (initialized && selectedFrame != null) 1f - morph else 0f)
                                translationX = (center - inputWidth / 2f) * (panel - 1f)
                                scaleX = local
                                scaleY = local
                            } else Modifier
                            Box(paint) {
                                DesktopNavigationTabLabel(item, style, compact, chosen,
                                    morph = morphProgress?.let { morph },
                                    collapseLabel = keepsIcon || chosen,
                                    onIconBoundsChanged = onItemIconBoundsChanged?.let { cb ->
                                        { bounds -> cb(item.key, bounds) }
                                    })
                            }
                        }
                    }
                }
            }
            if (morphProgress == null) {
                val row = if (distribute) Modifier.fillMaxWidth() else Modifier
                Row(
                    modifier = if (showLift && labelsPlane != null) row.desktopRasterPlane(labelsPlane) else row,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (distribute) Arrangement.SpaceBetween else Arrangement.spacedBy(tabCellGap),
                ) {
                    if (hasSidebarAction) TopSidebarAction(height, interactive, checkNotNull(leadingSidebarAction))
                    tabCells()
                }
            } else {
                Layout(content = tabCells, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight
                    val count = measurables.size.coerceAtLeast(1)
                    val inset = 2 * tabCapsulePadding.roundToPx()
                    val expanded = platterExpandedWidth?.invoke()?.let { it * density.density - inset }
                        ?.takeIf { it > 0 } ?: width.toFloat()
                    val compactWidth = (platterCompactSize.roundToPx() - inset).coerceAtLeast(0).toFloat()
                    val target = visibleItems.indexOfFirst { it.key == compactTarget }
                    val anchor = visibleItems.indexOfFirst { it.key == selected }
                    val slots = measurables.mapIndexed { index, item ->
                        val selectedArtwork = index == target || index == anchor
                        // Preserve the icon size while cells collapse, without inflating hit targets.
                        val slot = width / count
                        val actual = if (selectedArtwork) maxOf(slot, style.iconSize.roundToPx()).coerceAtMost(width) else slot
                        item.measure(Constraints.fixed(actual, height))
                    }
                    layout(width, height) {
                        slots.forEachIndexed { index, cell ->
                            val center = desktopBottomTabCenter(expanded, compactWidth, index, count, morph,
                                index == target || index == anchor)
                            val x = (center - cell.width / 2f).roundToInt()
                            cell.placeRelative(x, 0, zIndex = if (index == target) 1f else 0f)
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
                    trackSource, coating, bottomSources, liftedLabels = labelsPlane,
                ) {
                    // The adaptive top lens samples the real label row with an external
                    // guard band. Legacy/bottom navigation keeps its existing crop.
                    if (labelsPlane == null) Box(Modifier.layout { measurable, constraints ->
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
                                val sourceScale = if (puff != null) Modifier.graphicsLayer {
                                    val scale = 1f + .16f * motion.pressProgress.coerceIn(0f, 1f)
                                    scaleX = scale
                                    scaleY = scale
                                } else Modifier
                                Box(sourceScale) { DesktopNavigationTabLabel(item, style, compact, item.key == selected) }
                            }
                        }
                    }
                }
            }
            if (interactive && !compactOwnsInput && selectedFrame != null) {
                Box(Modifier.matchParentSize().padding(start = tabsInset)
                    .then(motion.gestureModifier(canTrackFrom = canTrack, onPressChange = gesturePress)))
            }
        }
    }
    val expandLabel = glasmioString("expand")
    val outer = if (interactive && compactOwnsInput && onExpand != null) modifier.semantics {
        contentDescription = "$expandLabel: ${compactDescription.orEmpty()}"
    }.clickable(interactionSource = compactInteraction, indication = null, role = Role.Button, onClick = onExpand) else modifier
    when {
        owner != null -> Box(outer.onSizeChanged { outerWidth = it.width }.onGloballyPositioned { lensAnchor = it }
            .bottomContactMember(owner, liveMotion = { motion.pressProgress }, press = {
                bottomLight?.let { ToolbarContactPress(it.position, it.glowProgress, it.dissipationProgress, coordinates) }
            }, visualScale = ::platterScale), content = capsule)
        trackPlane != null -> Box(outer.onSizeChanged { outerWidth = it.width }
            .then(if (shellVisual != null) Modifier.topTabShellPose(shellVisual) else Modifier)) {
            val material = Modifier.matchParentSize().let {
                if (showLift) it.desktopRasterPlane(trackPlane) else it
            }.then(if (shellVisual != null) Modifier.topTabShellHighlight(shellVisual, colors.isDark) {
                motion.centerPx + with(density) { tabCapsulePadding.toPx() }
            } else Modifier)
            GlassSurface(material, backdrop, NavigationGlassMaterial.RegularLarge,
                cornerRadius = 1000.dp, shape = ConvexCapsule) {}
            capsule()
        }
        drawSurface -> GlassSurface(outer, backdrop, cornerRadius = 1000.dp, shape = ConvexCapsule, content = capsule)
        else -> Box(outer, content = capsule)
    }
}

internal fun isTopSidebarSlot(x: Float, width: Int, inset: Float, ltr: Boolean): Boolean =
    if (ltr) x < inset else x >= width - inset

@Composable
private fun TopSidebarAction(height: Dp, interactive: Boolean, onClick: () -> Unit) {
    val description = glasmioString("expand")
    val colors = GlasmioTheme.colors
    var focused by remember { mutableStateOf(false) }
    val trace = remember { System.getProperty("winglass.qa.traceTabBounds") == "true" }
    val input = if (interactive) Modifier
        .then(if (trace) Modifier.onGloballyPositioned { println("TOP_SIDEBAR_ACTION bounds=${it.boundsInWindow()}") } else Modifier)
        .semantics { contentDescription = description }
        .onFocusChanged { focused = it.isFocused }
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
    else Modifier.clearAndSetSemantics { hideFromAccessibility() }
    Box(
        Modifier.width(topSidebarActionWidth).height(height).clip(ConvexCapsule)
            .then(if (interactive && focused) Modifier.border(1.dp, colors.accent, ConvexCapsule) else Modifier)
            .then(input),
        contentAlignment = Alignment.Center,
    ) {
        val ltr = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Ltr
        Canvas(Modifier.size(21.dp, 16.dp)) {
            val stroke = 1.5.dp.toPx()
            val inset = stroke / 2f
            val radius = 3.dp.toPx()
            drawRoundRect(colors.content, topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            val cut = size.width * if (ltr) .34f else .66f
            drawLine(colors.content, Offset(cut, inset), Offset(cut, size.height - inset), stroke)
        }
    }
}

@Composable
private fun <T> DesktopNavigationTabLabel(
    item: GlasmioTabItem<T>,
    style: GlasmioNavigationBarStyle,
    compact: Boolean,
    chosen: Boolean,
    morph: Float? = null,
    collapseLabel: Boolean = true,
    onIconBoundsChanged: ((Rect) -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    val color = if (chosen) colors.accent else colors.content
    val trace = remember { java.lang.Boolean.getBoolean("winglass.qa.traceBottomHandoff") }
    val label: @Composable () -> Unit = {
        if (morph == null) {
            AnimatedVisibility(!compact) {
                Text(item.label, style = IosTypography.caption, color = color,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            val reveal = if (collapseLabel) desktopBottomLabelAlpha(morph) else 1f
            if (reveal > 0f) Text(item.label, Modifier.alpha(reveal).layout { m, c ->
                val child = m.measure(c.copy(minWidth = 0, minHeight = 0))
                val w = if (style == GlasmioNavigationBarStyle.Horizontal) (child.width * reveal).roundToInt() else child.width
                val h = if (style == GlasmioNavigationBarStyle.Portrait) (child.height * reveal).roundToInt() else child.height
                layout(w, h) { child.placeRelative(0, 0) }
            }, style = IosTypography.caption, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val icon: @Composable () -> Unit = {
        val capture = if (onIconBoundsChanged == null && !(trace && morph != null)) Modifier
        else Modifier.onGloballyPositioned {
            val bounds = it.boundsInWindow()
            onIconBoundsChanged?.invoke(bounds)
            if (trace && morph != null) println("NAVICON ${item.key} $morph ${bounds.center.x} ${bounds.center.y} ${bounds.width} ${bounds.height}")
        }
        SfIcon(item.symbol, null, modifier = capture, tint = color, size = style.iconSize)
    }
    if (style == GlasmioNavigationBarStyle.Horizontal) {
        Row(Modifier.padding(horizontal = LocalDesktopTopTabPadding.current * (1f - (morph ?: 0f))),
            horizontalArrangement = Arrangement.spacedBy(tabLabelGap * (1f - (morph ?: 0f))),
            verticalAlignment = Alignment.CenterVertically) { icon(); label() }
    } else {
        Column(Modifier.padding(horizontal = 9.dp * (1f - (morph ?: 0f))), horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            label()
        }
    }
}
