package io.github.lladlam.winglass.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.LocalGlassAppearance
import io.github.lladlam.winglass.core.IosCardGroupSpacing
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.LocalGlassAppearance as LocalComponentGlassAppearance
import io.github.lladlam.winglass.core.glasmioString
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlasmioBackdropProvider
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.desktopRasterPlane
import io.github.lladlam.winglass.glass.rememberDesktopRasterPlane
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.emptyBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val GlasmioModalSheetShape = ContinuousRoundedRectangle(34.dp)
// Glasmio c0c1950 distinguishes the full bleed, floating and attached platters.
internal data class DesktopSheetPlatterStyle(val shape: Shape, val radius: Dp)

internal fun desktopSheetPlatterStyle(
    placement: IosSheetPlacement,
    capsularRadius: Dp? = null,
): DesktopSheetPlatterStyle = when {
    placement == IosSheetPlacement.FullScreen -> DesktopSheetPlatterStyle(RectangleShape, 0.dp)
    capsularRadius != null -> DesktopSheetPlatterStyle(ContinuousRoundedRectangle(capsularRadius), capsularRadius)
    placement == IosSheetPlacement.Floating -> DesktopSheetPlatterStyle(ContinuousRoundedRectangle(32.dp), 32.dp)
    placement == IosSheetPlacement.CompactEdge ->
        DesktopSheetPlatterStyle(ContinuousRoundedRectangle(topStart = 38.dp, topEnd = 38.dp), 38.dp)
    // Desktop does not supply platform rounded-corner insets. Use the source's
    // 20dp minimum for the two bottom corners instead of guessing a device mask.
    else -> DesktopSheetPlatterStyle(
        ContinuousRoundedRectangle(topStart = 38.dp, topEnd = 38.dp, bottomStart = 20.dp, bottomEnd = 20.dp), 38.dp,
    )
}

val LocalGlasmioSheetContentPadding = staticCompositionLocalOf { PaddingValues(0.dp) }

@Composable
fun GlasmioModalOverlay(visible: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    if (visible) Box(modifier.fillMaxSize().background(Color(0x3B29293A)), contentAlignment = Alignment.Center, content = content)
}

@Composable
fun GlasmioSheetSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    shape: Shape = GlasmioModalSheetShape,
    glassFraction: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) = DesktopSheetSurface(modifier, backdrop, shape, glassFraction = glassFraction, directBackplate = false, content = content)

/** The host can record a fresh source while a retained sheet is not redrawn.
 * Schedule at most one repair per unseen source; a normal scene draw acknowledges it first. */
private class SheetBackdropDrawSync {
    var source = 0L
    var seen = 0L
    val redraw = mutableLongStateOf(0L)
}

@Composable
private fun DesktopSheetSurface(
    modifier: Modifier,
    backdrop: Backdrop,
    shape: Shape = GlasmioModalSheetShape,
    opticalRadius: Dp = 34.dp,
    glassFraction: Float,
    directBackplate: Boolean,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    controlLens: DesktopSheetLens? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val fraction = if (LocalGlassAppearance.current.reduceTransparency) 0f
        else glassFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val dark = LocalGlassColors.current.isDark
    val fill = desktopSheetPlateColor(dark, fraction)
    val fractionState = rememberUpdatedState(fraction)
    val sampling = fraction > 0f
    val activeLens = controlLens?.takeIf { it.hasConsumers }
    val recordsCustom = activeLens != null && contentBackground != null
    val recordsPlate = sampling || recordsCustom
    val plate = rememberDesktopRasterPlane(traceTag = "SHEET_MATERIAL", active = recordsPlate)
    DisposableEffect(activeLens) {
        activeLens?.start()
        onDispose { activeLens?.close() }
    }
    val sync = remember(backdrop) { SheetBackdropDrawSync() }
    val scope = rememberCoroutineScope()
    DisposableEffect(backdrop, sync, fraction > 0f) {
        val frame = backdrop.frame
        var pending: Job? = null
        val observed: () -> Unit = {
            sync.source++
            if (pending?.isActive != true) pending = scope.launch {
                withFrameNanos { }
                if (sync.seen != sync.source) sync.redraw.longValue = sync.source
            }
        }
        val detach = if (fraction <= 0f) null
            else if (frame != null) frame.observeHostFrame(observed) else backdrop.observeSourceChanges(observed)
        onDispose { detach?.invoke(); pending?.cancel() }
    }
    val sheetMaterial = remember(dark, plate, directBackplate, sync) {
        DesktopSheetMaterial(dark, fractionState, plate, plate.sceneBackdrop, directBackplate, sync.redraw)
    }
    Box(modifier.drawWithCache {
        val path = when (val outline = shape.createOutline(size, layoutDirection, this)) {
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Generic -> outline.path
        }
        // Clip in the current scene pass. A retained shape layer can replay an
        // earlier opaque recording when only the app backdrop changes.
        onDrawWithContent { clipPath(path) { this@onDrawWithContent.drawContent() } }
    }) {
        val background = Modifier.matchParentSize()
        val liveBackground = if (sampling) background.drawWithContent {
            sync.redraw.longValue
            sync.seen = sync.source
            drawContent()
        } else background
        val material = when {
            activeLens != null -> liveBackground.onGloballyPositioned {
                activeLens.locate(it)
                if (recordsPlate) plate.locate(it)
            }.drawWithContent {
                activeLens.record(this, plate.takeIf { recordsPlate }, shape, fill)
            }
            recordsPlate -> liveBackground.desktopRasterPlane(plate)
            else -> liveBackground
        }
        // Compose the explicit background once, together with the base glass. The
        // grabber, header and body are siblings after this pass, never source pixels.
        Box(material) {
            if (sampling) GlassSurface(Modifier.matchParentSize(), backdrop, NavigationGlassMaterial.RegularLarge,
                cornerRadius = opticalRadius, shape = shape, tint = fill) {}
            else Box(Modifier.matchParentSize().background(fill))
            contentBackground?.invoke(this)
        }
        CompositionLocalProvider(LocalDesktopSheetMaterial provides sheetMaterial) { content() }
    }
}

@Composable
fun GlasmioBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets(0, 0, 0, 0) },
    sheetState: GlasmioSheetState = rememberGlasmioSheetState(skipPartiallyExpanded),
    contentNavigationBarInsets: @Composable () -> WindowInsets = { WindowInsets(0, 0, 0, 0) },
    visible: Boolean = true,
    fitContent: Boolean = false,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    title: String = "Sheet",
    topBar: (@Composable () -> Unit)? = null,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    edgeAttachedInCompactHeight: Boolean = false,
    prefersScrollingExpandsWhenScrolledToEdge: Boolean = true,
    topBarBlurProgress: Float = 0f,
    windowOverlay: (@Composable BoxScope.() -> Unit)? = null,
    showDefaultTitle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible, sheetState.hasAnchors) {
        if (sheetState.hasAnchors) {
            if (visible) sheetState.show() else sheetState.hide()
        }
    }
    if (!visible && sheetState.currentValue == GlasmioSheetValue.Hidden) return
    val dark = LocalGlassColors.current.isDark
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = contentWindowInsets()
    var presentedPlacement by remember(sheetState) { mutableStateOf<IosSheetPlacement?>(null) }
    GlasmioOverlay(
        dismiss = { if (visible) dismiss() },
        pane = title,
        dismissOnEscape = dismissOnBackPress,
        dismissOnOutsideClick = dismissOnClickOutside &&
            presentedPlacement != null && presentedPlacement != IosSheetPlacement.FullScreen,
        dim = Color.Black.copy(alpha = (if (dark) .48f else .20f) * sheetState.presentationProgress.coerceIn(0f, 1f)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (constraints.maxWidth <= 0 || constraints.maxHeight <= 0) return@BoxWithConstraints
            val layout = IosSheetLayout.page(
                constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
                insets.getTop(density).toFloat(), insets.getLeft(density, direction).toFloat(),
                insets.getBottom(density).toFloat(), insets.getRight(density, direction).toFloat(),
                0f, density.density, !skipPartiallyExpanded && !fitContent, edgeAttachedInCompactHeight,
            )
            val fullScreen = layout.placement == IosSheetPlacement.FullScreen
            val contentSized = fitContent && !fullScreen
            var fitHeight by remember(contentSized) { mutableIntStateOf(0) }
            val anchors = layout.anchors(skipPartiallyExpanded || contentSized,
                if (contentSized && fitHeight > 0) fitHeight.toFloat() else null)
            SideEffect {
                presentedPlacement = layout.placement
                sheetState.updateAnchors(anchors, density.density, layout.fullTop)
            }
            val first = anchors.medium ?: anchors.large
            val offset = if (sheetState.hasAnchors) sheetState.offset else anchors.hidden
            val frame = layout.frame(offset, first, fullHeightDetentAvailable = !contentSized)
            val capsule = if (frame.capsularProgress > 0f) with(density) { (frame.naturalHeight / 2f).toDp() } else null
            val platterStyle = remember(layout.placement, capsule) { desktopSheetPlatterStyle(layout.placement, capsule) }
            val glass = remember(sheetState) { Animatable(1f) }
            val glassTarget = desktopSheetGlassTarget(frame.expansionProgress, sheetState.isVisible,
                visible && sheetState.targetValue != GlasmioSheetValue.Hidden)
            LaunchedEffect(glassTarget) {
                glass.animateTo(glassTarget, if (sheetState.controllerPresentationInFlight) IosSheetPresentationMotion
                    else IosSheetMotion.materialSpringSpec())
            }
            val panelWidth = with(density) { frame.visibleWidth.coerceAtLeast(1f).toDp() }
            val measureHeight = if (contentSized) layout.fittedMeasureLimit(frame.scale) else frame.visibleHeight
            val panelHeight = with(density) { measureHeight.coerceAtLeast(1f).toDp() }
            val drag = rememberDraggableState { amount -> sheetState.dragBy(amount) }
            val largest by rememberUpdatedState(anchors.large)
            val expandOnScroll by rememberUpdatedState(prefersScrollingExpandsWhenScrolledToEdge)
            val onScrollHidden by rememberUpdatedState<(()->Unit)> { if (visible) dismiss() }
            val reboundExtent = with(density) { 100.dp.toPx() }
            val rebound = remember(sheetState, scope, reboundExtent) { DesktopSheetContentOverscroll(scope, reboundExtent) }
            val underlyingOverscroll = LocalOverscrollFactory.current
            val contentOverscroll = remember(rebound, underlyingOverscroll, fullScreen) {
                if (fullScreen) underlyingOverscroll else rebound.factory(underlyingOverscroll)
            }
            val scrollConnection = remember(sheetState, scope, rebound) {
                DesktopSheetScrollConnection(sheetState, scope, { largest }, { expandOnScroll }, { onScrollHidden() }, rebound)
            }
            DisposableEffect(scrollConnection, prefersScrollingExpandsWhenScrolledToEdge, fullScreen) {
                onDispose { scrollConnection.dispose() }
            }
            val gripInteractions = remember(sheetState) { DesktopSheetDragInteractions() }
            val headerInteractions = remember(sheetState) { DesktopSheetDragInteractions() }
            fun verticalDrag(enabled: Boolean, interactions: DesktopSheetDragInteractions): Modifier =
                Modifier.draggable(
                    drag, Orientation.Vertical, enabled = enabled,
                    interactionSource = interactions,
                    startDragImmediately = sheetState.isAnimationRunning,
                    onDragStarted = { scrollConnection.handOffToHandle(); sheetState.beginDrag() },
                    onDragStopped = { speed ->
                        if (visible) {
                            if (interactions.cancelled) sheetState.cancelDrag()
                            else {
                                sheetState.endDrag(speed)
                                if (sheetState.currentValue == GlasmioSheetValue.Hidden) dismiss()
                            }
                        }
                    },
                )
            // As in Glasmio, a header drives the sheet instead of body-first scrolling
            // only when that policy is disabled. The hit plane sits behind controls:
            // a drag that starts on a control never enters this plane.
            val headerEnabled = visible && !fullScreen && !prefersScrollingExpandsWhenScrolledToEdge
            val headerHitPlane = verticalDrag(headerEnabled, headerInteractions)
                .then(if (headerEnabled) Modifier else Modifier.blockOutsideTap())
            val baseLens = LocalGlassBackdrop.current
            val controlLens = if (LocalComponentGlassAppearance.current.usesRefraction) {
                remember(baseLens, scope) { DesktopSheetLens(baseLens, scope) }
            } else null
            val bodyContent: @Composable ColumnScope.() -> Unit = {
                val body = this
                CompositionLocalProvider(
                    LocalDesktopSheetLens provides controlLens,
                    LocalOverscrollFactory provides contentOverscroll,
                ) { content.invoke(body) }
            }
            DesktopSheetSurface(
                modifier.offset { IntOffset(frame.visibleLeft.roundToInt(), frame.visibleTop.roundToInt()) }
                    .width(panelWidth)
                    .then(if (fullScreen) Modifier.height(panelHeight) else Modifier.heightIn(max = panelHeight))
                    .blockOutsideTap(),
                backdrop, shape = platterStyle.shape, opticalRadius = platterStyle.radius, glassFraction = glass.value,
                directBackplate = contentBackground == null && topBarBlurProgress <= .001f,
                contentBackground = contentBackground,
                controlLens = controlLens,
            ) {
                val navigationInsets = contentNavigationBarInsets()
                val contentInsets = if (fullScreen) {
                    val horizontal = maxOf(insets.getLeft(density, direction), insets.getRight(density, direction))
                    navigationInsets.union(WindowInsets(horizontal, insets.getTop(density), horizontal, insets.getBottom(density)))
                } else navigationInsets
                Column(
                    Modifier.fillMaxWidth().windowInsetsPadding(contentInsets)
                        .onSizeChanged {
                            if (contentSized && it.height > 0 && (fitHeight == 0 || !sheetState.isDragging)) {
                                val naturalHeight = layout.fittedNaturalHeight(it.height, frame.scale)
                                if (naturalHeight != fitHeight) fitHeight = naturalHeight
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val expanded = sheetState.currentValue == GlasmioSheetValue.Large
                    val label = glasmioString(if (expanded && sheetState.hasMediumDetent) "collapse" else "expand")
                    if (!fullScreen) Box(
                        Modifier.fillMaxWidth().heightIn(min = 24.dp)
                            .then(verticalDrag(visible, gripInteractions))
                            .semantics { contentDescription = label }
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    if (expanded && sheetState.hasMediumDetent) sheetState.partialExpand() else sheetState.expand()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(60.dp, 4.dp).background(
                            LocalGlassColors.current.tertiaryContent.copy(alpha = .55f), ConvexCapsule,
                        ))
                    }
                    val nested = if (fullScreen) Modifier else Modifier.desktopSheetScrollInput(scrollConnection).nestedScroll(scrollConnection)
                    if (topBar != null && !contentSized) {
                        DesktopSheetScrollingBody(topBar, topBarBlurProgress, headerHitPlane, nested, rebound,
                            hasCustomBackground = contentBackground != null, content = bodyContent)
                    } else {
                        if (topBar != null) {
                            val blurProgress = topBarBlurProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                            val sheet = LocalDesktopSheetMaterial.current
                            val chromeBackdrop = sheet?.chromePlate?.takeIf { sheet.vibrancy > 0f }
                            Box(Modifier.fillMaxWidth()) {
                                Box(Modifier.matchParentSize().then(headerHitPlane))
                                if (blurProgress > .001f) GlassSurface(
                                    Modifier.matchParentSize(), chromeBackdrop ?: backdrop, NavigationGlassMaterial.RegularMedium,
                                    cornerRadius = 0.dp, tint = LocalGlassColors.current.elevatedBackground.copy(alpha = .26f * blurProgress),
                                    sampleBackdrop = chromeBackdrop != null,
                                ) {}
                                GlasmioBackdropProvider(chromeBackdrop ?: emptyBackdrop()) {
                                    CompositionLocalProvider(LocalDesktopSheetLens provides null) { topBar() }
                                }
                            }
                        } else if (showDefaultTitle && title.isNotEmpty()) {
                            Text(title, Modifier.padding(bottom = 8.dp), style = IosTypography.headline)
                        }
                        Column(Modifier.fillMaxWidth().then(nested), content = bodyContent)
                    }
                }
            }
            if (windowOverlay != null) {
                val parent = this
                CompositionLocalProvider(LocalDesktopSheetLens provides controlLens) {
                    windowOverlay.invoke(parent)
                }
            }
        }
    }
}

@Composable
private fun DesktopSheetScrollingBody(
    topBar: @Composable () -> Unit,
    progress: Float,
    headerHitPlane: Modifier,
    nested: Modifier,
    rebound: DesktopSheetContentOverscroll,
    hasCustomBackground: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    var measuredHeaderPx by remember(density.density) { mutableIntStateOf(with(density) { 46.dp.roundToPx() }) }
    val header = with(density) { measuredHeaderPx.toDp() }
    val reveal = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val sheet = LocalDesktopSheetMaterial.current
    val chrome = sheet?.chromePlate?.takeIf { sheet.vibrancy > 0f }
    // The large detent is opaque behind the sheet, not between the toolbar and
    // its own rows. Reconstruct the solid base inside this bounded strip; do
    // not turn the underlying window capture or a full-size buffer back on.
    val plainOpaqueBase = if (chrome == null && sheet != null && !hasCustomBackground &&
        LocalComponentGlassAppearance.current.usesRefraction) desktopSheetPlateColor(sheet.dark, 0f) else null
    val band = if ((chrome != null || plainOpaqueBase != null) && reveal > .001f && header > 0.dp)
        rememberSheetScrollBand(rebound) else null
    Box(Modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalGlasmioSheetContentPadding provides PaddingValues(top = header)) {
            Column(Modifier.fillMaxWidth().heightIn(min = header)
                .then(if (band != null) Modifier.desktopSheetScrollEdge(band, chrome, header, reveal, plainOpaqueBase)
                    else Modifier).then(nested), content = content)
        }
        Box(Modifier.fillMaxWidth().onSizeChanged { if (it.height > 0) measuredHeaderPx = it.height }) {
            Box(Modifier.matchParentSize().then(headerHitPlane))
            if (reveal > .001f) {
                val surface = Modifier.matchParentSize()
                val fill = LocalGlassColors.current.elevatedBackground
                Box(surface.background(if (band == null) fill.copy(alpha = reveal) else fill.copy(alpha = .26f * reveal)))
            }
            GlasmioBackdropProvider(band?.chromeBackdrop ?: chrome ?: emptyBackdrop()) {
                CompositionLocalProvider(LocalDesktopSheetLens provides null) { topBar() }
            }
        }
    }
}

@Composable
fun GlasmioSheetCardGroups(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun GlasmioSheetCardList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlasmioSheetCardGroups(modifier.verticalScroll(rememberScrollState()), content)
}

@Composable
fun GlasmioSheetCardList(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: LazyListScope.() -> Unit,
) = LazyColumn(modifier.fillMaxWidth(), state = state, contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing), content = content)

@Composable
fun GlasmioActionSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    actions: List<GlasmioAlertButtonSpec>,
    modifier: Modifier = Modifier,
) {
    GlasmioBottomSheet(onDismissRequest, modifier, visible = visible, fitContent = true, title = title) {
        GlasmioActionSheetContent(actions)
    }
}

@Composable
fun GlasmioActionSheetContent(actions: List<GlasmioAlertButtonSpec>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEach { item ->
            GlasmioAlertButton(item.label, item.onClick, Modifier.fillMaxWidth(), item.role, item.enabled)
        }
    }
}

/** Sheet header and grouped action rows from Glasmio c0c1950 (Apache-2.0). */
@Composable
fun GlasmioActionSheetContent(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    showHandle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colors.content) {
        Column(
            modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .padding(top = if (showHandle) 4.dp else 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showHandle) {
                Box(Modifier.fillMaxWidth().height(12.dp), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.size(58.dp, 4.dp).background(colors.tertiaryContent.copy(alpha = .55f), ConvexCapsule))
                }
            }
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text(title, style = IosTypography.headline, color = colors.content)
                if (message != null) {
                    Text(message, Modifier.padding(top = 3.dp), style = IosTypography.subheadline, color = colors.secondaryContent)
                }
            }
            GlasmioGroupedList(content = content)
        }
    }
}

@Composable
fun GlasmioSheetTopToolbar(
    title: String, modifier: Modifier = Modifier,
    navigation: @Composable () -> Unit = {}, actions: @Composable () -> Unit = {},
) = GlasmioTopBar(
    title = title,
    modifier = modifier.offset(y = (-5).dp),
    navigation = { navigation() },
    actions = { actions() },
)

@Composable
fun GlasmioSheetButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) = GlasmioButton(onClick, modifier, enabled = enabled, content = content)

@Composable
fun GlasmioSheetToolbarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) = GlasmioIconButton(onClick = onClick, modifier = modifier, enabled = enabled,
    onLongClick = onLongClick, nativeNavigationFlex = true, content = content)


// Material detent policy and tints adapted from Glasmio c0c1950, Apache-2.0.
internal fun desktopSheetGlassTarget(expansion: Float, visible: Boolean, notClosing: Boolean): Float =
    if (expansion > .5f && visible && notClosing) 0f else 1f

internal fun desktopSheetPlateColor(dark: Boolean, glassFraction: Float): Color {
    val glass = glassFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    return if (dark) Color(0xFF1C1C1E).copy(alpha = 1f - glass)
    else lerp(Color(0xFFF5F5F4), Color(0xFFE2E2E7), glass).copy(alpha = 1f - glass * .45f)
}
