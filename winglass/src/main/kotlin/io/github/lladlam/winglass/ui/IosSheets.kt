package io.github.lladlam.winglass.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.LocalGlassAppearance
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.glasmioString
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlasmioBackdropProvider
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.desktopRasterPlane
import io.github.lladlam.winglass.glass.rememberDesktopRasterPlane
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.emptyBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val GlasmioModalSheetShape = ContinuousRoundedRectangle(34.dp)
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
) = DesktopSheetSurface(modifier, backdrop, shape, glassFraction, directBackplate = false, content = content)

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
    glassFraction: Float,
    directBackplate: Boolean,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val fraction = if (LocalGlassAppearance.current.reduceTransparency) 0f
        else glassFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val dark = LocalGlassColors.current.isDark
    val fill = desktopSheetPlateColor(dark, fraction)
    val fractionState = rememberUpdatedState(fraction)
    val sampling = fraction > 0f
    val plate = rememberDesktopRasterPlane(traceTag = "SHEET_MATERIAL", active = sampling)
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
        }.desktopRasterPlane(plate) else background
        // Compose the explicit background once, together with the base glass. The
        // grabber, header and body are siblings after this pass, never source pixels.
        Box(liveBackground) {
            if (sampling) GlassSurface(Modifier.matchParentSize(), backdrop, NavigationGlassMaterial.RegularLarge,
                cornerRadius = 34.dp, shape = shape, tint = fill) {}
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
    GlasmioOverlay(
        dismiss = { if (visible) dismiss() },
        pane = title,
        dismissOnEscape = dismissOnBackPress,
        dismissOnOutsideClick = dismissOnClickOutside,
        dim = Color.Black.copy(alpha = (if (dark) .48f else .20f) * sheetState.presentationProgress.coerceIn(0f, 1f)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (constraints.maxWidth <= 0 || constraints.maxHeight <= 0) return@BoxWithConstraints
            var fitHeight by remember { mutableIntStateOf(0) }
            val layout = IosSheetLayout.page(
                constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
                insets.getTop(density).toFloat(), insets.getLeft(density, direction).toFloat(),
                insets.getBottom(density).toFloat(), insets.getRight(density, direction).toFloat(),
                0f, density.density, !skipPartiallyExpanded && !fitContent, edgeAttachedInCompactHeight,
            )
            val anchors = layout.anchors(skipPartiallyExpanded || fitContent,
                if (fitContent && fitHeight > 0) fitHeight.toFloat() else null)
            SideEffect { sheetState.updateAnchors(anchors, density.density, layout.fullTop) }
            val first = anchors.medium ?: anchors.large
            val offset = if (sheetState.hasAnchors) sheetState.offset else anchors.hidden
            val frame = layout.frame(offset, first, fullHeightDetentAvailable = !fitContent)
            val glass = remember(sheetState) { Animatable(1f) }
            val glassTarget = desktopSheetGlassTarget(frame.expansionProgress, sheetState.isVisible,
                visible && sheetState.targetValue != GlasmioSheetValue.Hidden)
            LaunchedEffect(glassTarget) {
                glass.animateTo(glassTarget, if (sheetState.controllerPresentationInFlight) IosSheetPresentationMotion
                    else IosSheetMotion.materialSpringSpec())
            }
            val panelWidth = with(density) { frame.visibleWidth.coerceAtLeast(1f).toDp() }
            val panelHeight = with(density) { frame.visibleHeight.coerceAtLeast(1f).toDp() }
            val drag = rememberDraggableState { amount -> sheetState.dragBy(amount) }
            val largest by rememberUpdatedState(anchors.large)
            val onScrollHidden by rememberUpdatedState<(()->Unit)> { if (visible) dismiss() }
            val scrollConnection = remember(sheetState, scope) {
                DesktopSheetScrollConnection(sheetState, scope, { largest }, { onScrollHidden() })
            }
            DisposableEffect(scrollConnection, prefersScrollingExpandsWhenScrolledToEdge) {
                onDispose { scrollConnection.dispose() }
            }
            DesktopSheetSurface(
                modifier.offset { IntOffset(frame.visibleLeft.roundToInt(), frame.visibleTop.roundToInt()) }
                    .width(panelWidth).heightIn(max = panelHeight).blockOutsideTap(),
                backdrop, glassFraction = glass.value,
                directBackplate = contentBackground == null && topBarBlurProgress <= .001f,
                contentBackground = contentBackground,
            ) {
                Column(
                    Modifier.fillMaxWidth().windowInsetsPadding(contentNavigationBarInsets())
                        .onSizeChanged { if (it.height > 0 && (fitHeight == 0 || !sheetState.isDragging)) fitHeight = it.height },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val expanded = sheetState.currentValue == GlasmioSheetValue.Large
                    val label = glasmioString(if (expanded && sheetState.hasMediumDetent) "collapse" else "expand")
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 24.dp)
                            .draggable(
                                drag, Orientation.Vertical,
                                onDragStarted = { scrollConnection.handOffToHandle(); sheetState.beginDrag() },
                                onDragStopped = { speed ->
                                    sheetState.endDrag(speed)
                                    if (sheetState.currentValue == GlasmioSheetValue.Hidden && visible) dismiss()
                                },
                            )
                            .semantics { contentDescription = label }
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    if (expanded && sheetState.hasMediumDetent) sheetState.partialExpand() else sheetState.expand()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp, 5.dp).background(LocalGlassColors.current.tertiaryContent, ConvexCapsule))
                    }
                    if (topBar != null) {
                        val blurProgress = topBarBlurProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                        val sheet = LocalDesktopSheetMaterial.current
                        val chromeBackdrop = sheet?.chromePlate?.takeIf { sheet.vibrancy > 0f }
                        Box(Modifier.fillMaxWidth()) {
                            if (blurProgress > .001f) GlassSurface(
                                Modifier.matchParentSize(), chromeBackdrop ?: backdrop, NavigationGlassMaterial.RegularMedium,
                                cornerRadius = 0.dp, tint = LocalGlassColors.current.elevatedBackground.copy(alpha = .26f * blurProgress),
                                sampleBackdrop = chromeBackdrop != null,
                            ) {}
                            GlasmioBackdropProvider(chromeBackdrop ?: emptyBackdrop()) { topBar() }
                        }
                    } else if (title.isNotEmpty()) Text(title, Modifier.padding(bottom = 8.dp), style = IosTypography.headline)
                    Column(Modifier.fillMaxWidth().then(
                        if (prefersScrollingExpandsWhenScrolledToEdge) Modifier.nestedScroll(scrollConnection) else Modifier,
                    ), content = content)
                }
            }
            windowOverlay?.invoke(this)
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
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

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

@Composable
fun GlasmioSheetTopToolbar(
    title: String, modifier: Modifier = Modifier,
    navigation: @Composable () -> Unit = {}, actions: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        navigation()
        Text(title, Modifier.weight(1f), style = IosTypography.headline)
        actions()
    }
}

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
