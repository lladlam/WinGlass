// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.scaffold

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.BottomNavigationContact
import io.github.lladlam.winglass.glass.LocalBottomControlContactMemberActive
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.ui.DesktopNavigationCapsule
import io.github.lladlam.winglass.ui.desktopBottomCompactSize
import io.github.lladlam.winglass.ui.normalizedBottomCompact
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.lladlam.winglass.core.IosTypography
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.SearchResultsBackdrop
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioNavigationBarStyle
import io.github.lladlam.winglass.core.LocalGlassDimensions
import io.github.lladlam.winglass.ui.GlasmioSearchToolbar
import io.github.lladlam.winglass.ui.GlasmioTabItem

/**
 * A caller-owned search route with persistent landing content and a spring-expanded search bar.
 * Desktop Escape closes the active field; there is no Android window or IME policy mutation.
 */
@Composable
fun GlasmioFloatingSearch(
    active: Boolean,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String,
    cancelLabel: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    extraBottomSpacing: Dp = 0.dp,
    resultsBottomSpacing: Dp = 52.dp,
    handleBack: Boolean = false,
    transition: GlasmioSearchTransition? = null,
    sourceBoundsInWindow: Rect? = null,
    topAligned: Boolean = false,
    results: @Composable BoxScope.(PaddingValues) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val motion = transition ?: rememberGlasmioSearchTransition(active)
    val resultsLive = active && query.text.isNotEmpty()
    val resultsOpacity = animateFloatAsState(
        if (resultsLive) 1f else 0f,
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "SearchResultsOpacity",
    )
    val resultsFading by remember(resultsOpacity) { derivedStateOf { resultsOpacity.value > .001f } }
    val resultLayer = if (active || resultsFading) rememberGraphicsLayer() else null
    val attachResults = remember { !java.lang.Boolean.getBoolean("winglass.qa.disableSearchResultsBackdrop") }
    val resultBackdrop = if (resultLayer != null && attachResults) {
        remember(resultLayer, backdrop, resultsOpacity) { SearchResultsBackdrop(backdrop, resultLayer, resultsOpacity) }
    } else null
    val show = active || motion.progress > 0f
    // Keep one editor. Freeze the anchor across reversals in the same window
    // geometry; a resize/layout switch must not reuse the old rectangle.
    val capture = remember(show, LocalWindowInfo.current.containerSize, topAligned) { SearchAnchor() }
    val trace = remember { java.lang.Boolean.getBoolean("winglass.qa.traceSearchBounds") }
    if (capture.bounds == null && show) capture.bounds = sourceBoundsInWindow
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val controlHeight = LocalGlassDimensions.current.iconButtonSize
    val manager = LocalFocusManager.current
    val openingFocus = remember { FocusRequester() }
    LaunchedEffect(active, handleBack) {
        if (active && handleBack && motion.progress <= .65f) openingFocus.requestFocus()
    }
    val dismiss = {
        manager.clearFocus()
        if (query.text.isNotEmpty()) onQueryChange(TextFieldValue())
        onDismiss()
    }
    val bottom = extraBottomSpacing + 14.dp
    Box(modifier.fillMaxSize().onPreviewKeyEvent {
        if (active && handleBack && it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
            dismiss()
            true
        } else false
    }) {
        content()
        val occupied = bottom + resultsBottomSpacing
        if (resultLayer != null) DesktopSearchResultsPlane(
            active, resultsLive, resultsOpacity, resultLayer, resultBackdrop,
        ) {
            results(if (topAligned) PaddingValues(top = occupied) else PaddingValues(bottom = occupied))
        }
        if (show) {
            val host = remember { SearchAnchor() }
            Layout(
                modifier = Modifier.fillMaxSize().onGloballyPositioned {
                    host.origin = it.positionInWindow()
                }.then(if (active && handleBack) Modifier.focusRequester(openingFocus).focusable() else Modifier),
                content = {
                    GlasmioSearchToolbar(
                        query, onQueryChange, onSearch, dismiss, cancelLabel, placeholder,
                        modifier = Modifier.fillMaxSize(), backdrop = resultBackdrop ?: backdrop,
                        enabled = active, autoFocus = autoFocus && motion.progress > .65f,
                        morphProgress = motion.progress, leadFromCenter = true,
                    )
                },
            ) { measurables, constraints ->
                val w = constraints.maxWidth
                val h = constraints.maxHeight
                val source = capture.bounds?.translate(-host.origin)
                val progress = motion.progress
                val frame = desktopSearchBounds(w, h, 14.dp.roundToPx(), bottom.roundToPx(),
                    controlHeight.roundToPx(), source, progress, topAligned, ltr)
                if (trace) println("WG_SEARCH_BOUNDS size=${w}x${h} top=$topAligned active=$active progress=$progress source=$source frame=$frame")
                val child = measurables.single().measure(Constraints.fixed(
                    frame.width.roundToInt(), frame.height.roundToInt()))
                layout(w, h) { child.place(frame.left.roundToInt(), frame.top.roundToInt()) }
            }
        }
    }
}

/**
 * Keep a paint-only frame during dismissal, not the caller's interactive results.
 * The caller may clear its query in the same event that closes the editor.
 */
@Composable
private fun DesktopSearchResultsPlane(
    active: Boolean,
    live: Boolean,
    alpha: State<Float>,
    layer: GraphicsLayer,
    source: SearchResultsBackdrop?,
    drawResults: @Composable BoxScope.() -> Unit,
) {
    val paint = remember(layer) { SearchResultsPaint() }
    val trace = remember { java.lang.Boolean.getBoolean("winglass.qa.traceSearchResults") }
    if (active && !live) SideEffect {
        paint.size = IntSize.Zero
        source?.clear()
    }
    if (live || !active) {
        Box(Modifier.fillMaxSize()
            .then(if (source != null) Modifier.onGloballyPositioned(source::position) else Modifier)
            // Alpha changes composite the retained list; they do not re-record it.
            .graphicsLayer { this.alpha = alpha.value.coerceIn(0f, 1f) }
            .drawWithContent {
                val measured = IntSize(size.width.roundToInt(), size.height.roundToInt())
                if (live && measured.width > 0 && measured.height > 0) {
                    layer.record { this@drawWithContent.drawContent() }
                    paint.size = measured
                    source?.record(measured)
                    if (trace) println("WG_SEARCH_RESULTS record=$measured")
                }
                if (paint.size == measured && measured.width > 0 && measured.height > 0) {
                    drawLayer(layer)
                    if (!live && trace) println("WG_SEARCH_RESULTS replay=$measured")
                }
            },
        ) {
            if (live) drawResults()
        }
    }
}

private class SearchResultsPaint(var size: IntSize = IntSize.Zero)

private class SearchAnchor {
    var bounds: Rect? by androidx.compose.runtime.mutableStateOf(null)
    var origin by androidx.compose.runtime.mutableStateOf(Offset.Zero)
}

internal fun desktopSearchBounds(
    width: Int, height: Int, margin: Int, edge: Int, control: Int,
    source: Rect?, progress: Float, top: Boolean, ltr: Boolean,
): Rect {
    val w = width.coerceAtLeast(0).toFloat()
    val h = height.coerceAtLeast(0).toFloat()
    val inset = margin.toFloat().coerceIn(0f, w / 2f)
    val barHeight = control.toFloat().coerceIn(0f, h)
    val y = (if (top) edge.toFloat() else h - barHeight - edge).coerceIn(0f, h - barHeight)
    val target = Rect(inset, y, w - inset, y + barHeight)
    val d = barHeight.coerceAtMost(w)
    val x = if (ltr) (w - inset - d).coerceAtLeast(0f) else inset.coerceAtMost(w - d)
    val origin = source?.takeIf { it.width > 0f && it.height > 0f &&
        listOf(it.left, it.top, it.right, it.bottom).all(Float::isFinite) &&
        it.right > 0f && it.left < w && it.bottom > 0f && it.top < h }
        ?: Rect(x, y, x + d, y + barHeight)
    val t = progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
    fun mix(a: Float, b: Float, limit: Float) = (a + (b - a) * t).coerceIn(0f, limit).roundToInt().toFloat()
    return Rect(mix(origin.left, target.left, w), mix(origin.top, target.top, h),
        mix(origin.right, target.right, w), mix(origin.bottom, target.bottom, h))
}

@Composable
fun GlasmioFloatingSearchButton(
    compactProgress: State<Float>,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
) {
    GlasmioIconButton("magnifyingglass", contentDescription, onClick,
        modifier.size(52.dp - 8.dp * compactProgress.value.coerceIn(0f, 1f)), backdrop)
}

/** A responsive navigation bar with an independently selectable trailing desktop control. */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = 44.dp,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    onReselect: ((T) -> Unit)? = null,
    style: GlasmioNavigationBarStyle = GlasmioNavigationBarStyle.Portrait,
) {
    require(items.isNotEmpty() && items.none { it.key == trailingItem.key })
    val mainItems = remember(items, trailingItem, detachTrailingItem) {
        if (detachTrailingItem) items else items + trailingItem
    }
    val progress = { normalizedBottomCompact(compactProgress.value) }
    val density = LocalDensity.current
    val measureText = rememberTextMeasurer()
    val labelStyle = IosTypography.caption
    val horizontal = style == GlasmioNavigationBarStyle.Horizontal
    val horizontalLimit = if (horizontal) remember(measureText, labelStyle, mainItems, density) {
        with(density) {
            mainItems.sumOf { measureText.measure(AnnotatedString(it.label), labelStyle, maxLines = 1).size.width +
                46.dp.roundToPx() } + 8.dp.roundToPx()
        }
    } else Int.MAX_VALUE
    var platterExpandedPx by remember { mutableIntStateOf(0) }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    var hostOrigin by remember(layoutDirection, style) { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    var trailingArtwork by remember(layoutDirection, style, mainItems) { androidx.compose.runtime.mutableStateOf<Rect?>(null) }
    val active = { detachTrailingItem || progress() > 0f }
    val independentlySelectable = { detachTrailingItem || progress() >= .5f }
    val select: (T) -> Unit = { key ->
        if (key == selectedKey) onReselect?.invoke(key) else onSelected(key)
    }
    BottomNavigationContact(backdrop, modifier, mergedProgress = compactProgress.takeUnless { detachTrailingItem }) {
        Layout(
            modifier = Modifier.onGloballyPositioned { hostOrigin = it.localToWindow(Offset.Zero) },
            content = {
                DesktopNavigationCapsule(
                    mainItems, selectedKey, select, Modifier, style, compact = false, backdrop = backdrop,
                    onReselect = select,
                    distributePortraitItems = true,
                    onItemBoundsChanged = { key, bounds ->
                        if (key != trailingItem.key || !active()) onItemBoundsChanged?.invoke(key, bounds)
                    },
                    onItemIconBoundsChanged = if (!detachTrailingItem) ({ key, bounds ->
                        if (key == trailingItem.key && progress() == 0f) trailingArtwork = bounds
                    }) else null,
                    morphProgress = compactProgress,
                    platterCompactSize = compactSize,
                    platterExpandedWidth = { platterExpandedPx / density.density },
                    compactItemKey = if (selectedKey == trailingItem.key) items.first().key else selectedKey,
                    onExpand = onExpand,
                )
                CompositionLocalProvider(LocalBottomControlContactMemberActive provides active) {
                    val colors = LocalGlassColors.current
                    // Keep the owner and press state even while the merged dummy is unplaced.
                    GlasmioIconButton(
                        onClick = { if (independentlySelectable()) select(trailingItem.key) },
                        modifier = Modifier.graphicsLayer { alpha = if (detachTrailingItem) 1f else progress() }
                            .semantics {
                                if (independentlySelectable()) selected = selectedKey == trailingItem.key else hideFromAccessibility()
                            }
                            .onGloballyPositioned {
                                if (active()) onItemBoundsChanged?.invoke(trailingItem.key, it.boundsInWindow())
                            },
                        backdrop = backdrop,
                        nativeNavigationFlex = true,
                        size = style.surfaceHeight,
                    ) {
                        SfIcon(trailingItem.symbol, trailingItem.contentDescription,
                            modifier = if (detachTrailingItem) Modifier else Modifier.graphicsLayer {
                                val y = trailingArtwork?.center?.y?.minus(hostOrigin.y) ?: style.surfaceHeight.toPx() / 2f
                                translationY = (y - style.surfaceHeight.toPx() / 2f) * (1f - progress())
                            },
                            tint = if (selectedKey == trailingItem.key) colors.accent else colors.content,
                            size = style.iconSize)
                    }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val expandedHeight = style.surfaceHeight.roundToPx().coerceAtMost(constraints.maxHeight)
            val at = progress()
            val gap = 8.dp.roundToPx()
            val compactPx = compactSize.roundToPx().coerceIn(0, constraints.maxHeight)
            platterExpandedPx = desktopBottomCompactSize(width, expandedHeight, compactPx, gap,
                0f, detachTrailingItem, horizontalLimit).mainWidth
            val geometry = desktopBottomCompactSize(width, expandedHeight,
                compactPx, gap,
                at, detachTrailingItem, horizontalLimit)
            val height = constraints.constrainHeight(geometry.height)
            val main = measurables[0].measure(Constraints.fixed(geometry.mainWidth, height))
            val auxiliaryHeight = geometry.auxiliaryWidth.coerceAtMost(height)
            val auxiliary = measurables[1].measure(Constraints.fixed(geometry.auxiliaryWidth, auxiliaryHeight))
            layout(width, height) {
                val joined = (width - main.width) / 2
                val leading = if (!detachTrailingItem && horizontal) (joined * (1f - at)).roundToInt() else 0
                main.placeRelative(leading, 0, zIndex = 1f)
                val target = width - auxiliary.width
                val auxY = (height - auxiliary.height) / 2
                if (detachTrailingItem) auxiliary.placeRelative(target, auxY)
                else if (at > 0f && auxiliary.width > 0) {
                    // The auxiliary leaves its original expanded cell and travels independently
                    // of the main shell shrinking, preserving its click and material identity.
                    val startLimit = minOf(width, horizontalLimit)
                    val fallback = (if (horizontal) (width - startLimit) / 2f else 0f) +
                        startLimit * (1f - .5f / mainItems.size)
                    val artworkX = trailingArtwork?.center?.x?.minus(hostOrigin.x)
                    val logical = artworkX?.let { if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) it else width - it }
                        ?: fallback
                    val start = logical - auxiliary.width / 2f
                    auxiliary.placeRelative((start + (target - start) * at).roundToInt().coerceIn(0, target), auxY)
                }
            }
        }
    }
}
