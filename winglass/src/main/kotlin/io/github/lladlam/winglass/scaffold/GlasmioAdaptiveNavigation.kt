package io.github.lladlam.winglass.scaffold

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.LayoutDirection
import kotlin.coroutines.coroutineContext
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.ui.GlasmioSidebarMorphSurface
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.glasmioString
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioNavigationBar
import io.github.lladlam.winglass.ui.GlasmioNavigationBarContent
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.core.LocalGlassDimensions
import io.github.lladlam.winglass.ui.GlasmioNavigationBarStyle
import io.github.lladlam.winglass.ui.GlasmioSidebar
import io.github.lladlam.winglass.ui.DesktopNavigationCapsule
import io.github.lladlam.winglass.ui.GlasmioSidebarRow
import io.github.lladlam.winglass.ui.GlasmioTabItem
import kotlin.math.roundToInt

enum class GlasmioNavigationLayout { BottomBar, TopTabs }
enum class GlasmioSidebarTransition { Automatic, SplitView }

@Composable
fun glasmioNavigationLayout(): GlasmioNavigationLayout {
    val window = LocalWindowInfo.current.containerDpSize
    return adaptiveNavigationLayout(window.width.value.roundToInt(), window.height.value.roundToInt())
}

@Composable
fun glasmioNavigationBarStyle(): GlasmioNavigationBarStyle {
    val window = LocalWindowInfo.current.containerDpSize
    return adaptiveNavigationBarStyle(window.width.value.roundToInt(), window.height.value.roundToInt())
}

internal fun adaptiveNavigationBarStyle(widthDp: Int, heightDp: Int): GlasmioNavigationBarStyle =
    if (widthDp > heightDp && heightDp in 1 until 600) GlasmioNavigationBarStyle.Horizontal
    else GlasmioNavigationBarStyle.Portrait

internal fun adaptiveNavigationLayout(widthDp: Int, heightDp: Int): GlasmioNavigationLayout =
    if (widthDp > heightDp && heightDp >= 600) GlasmioNavigationLayout.TopTabs else GlasmioNavigationLayout.BottomBar

internal fun adaptiveSidebarWidth(widthDp: Float, heightDp: Float) =
    (widthDp * .3125f).coerceIn(280f, if (widthDp < heightDp) 320f else 400f).dp

@Stable
class GlasmioAdaptiveNavigationState internal constructor(expanded: Boolean) {
    var sidebarExpanded by mutableStateOf(expanded)
    val tabBarBounds = mutableStateOf<Rect?>(null)
    fun toggleSidebar() { sidebarExpanded = !sidebarExpanded }
}

@Composable
fun rememberGlasmioAdaptiveNavigationState(initiallyExpanded: Boolean = false): GlasmioAdaptiveNavigationState =
    rememberSaveable(saver = Saver(
        save = { it.sidebarExpanded },
        restore = { GlasmioAdaptiveNavigationState(it) },
    )) { GlasmioAdaptiveNavigationState(initiallyExpanded) }

val LocalGlasmioNavigationLayout = staticCompositionLocalOf { GlasmioNavigationLayout.BottomBar }
val LocalGlasmioTabBarBounds = staticCompositionLocalOf<State<Rect?>> { mutableStateOf(null) }
val LocalGlasmioSidebarExpanded = staticCompositionLocalOf { false }

/** Optional chrome drawn above the measured content with the same clean adaptive backdrop. */
val LocalGlasmioAdaptiveContentOverlay = staticCompositionLocalOf<(@Composable BoxScope.(PaddingValues) -> Unit)?> { null }


@Composable
fun Modifier.glasmioAdaptiveContent(): Modifier = windowInsetsPadding(LocalGlasmioSidebarInsets.current)

@Composable
fun <T> GlasmioAdaptiveNavigationScaffold(
    items: List<GlasmioTabItem<T>>, selected: T, onSelected: (T) -> Unit,
    modifier: Modifier = Modifier, state: GlasmioAdaptiveNavigationState = rememberGlasmioAdaptiveNavigationState(),
    compact: Boolean = false,
    sidebarTransition: GlasmioSidebarTransition = GlasmioSidebarTransition.Automatic,
    alwaysExpandNavigationBar: Boolean = false,
    separateNavigationItem: Boolean = false,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    onReselect: ((T) -> Unit)? = null,
    searchTransition: GlasmioSearchTransition? = null,
    navigationScroll: GlasmioNavigationScrollState? = null,
    foreground: @Composable BoxScope.(GlasmioNavigationLayout) -> Unit = {},
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val layout = glasmioNavigationLayout()
    val top = layout == GlasmioNavigationLayout.TopTabs
    val viewport = LocalWindowInfo.current.containerDpSize
    val width = viewport.width
    val canShowSidebar = top && width >= 640.dp
    val side = canShowSidebar && state.sidebarExpanded
    val preferMorph = canShowSidebar && sidebarTransition == GlasmioSidebarTransition.Automatic
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val requestedWidth = adaptiveSidebarWidth(width.value, viewport.height.value)
    val animatedWidth by animateDpAsState(if (side) requestedWidth else 0.dp, spring(dampingRatio = .82f, stiffness = 340f))
    val density = LocalDensity.current
    val motion = remember(state) { TabSidebarMotion(side) }
    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var tabsBounds by remember { mutableStateOf<Rect?>(null) }
    var measuredSidebar by remember { mutableStateOf<Rect?>(null) }
    val tabPreview = rememberGraphicsLayer()
    val sidebarPreview = rememberGraphicsLayer()
    val tabsDestination = tabsBounds?.translate(-hostOrigin)
    val sideDestination = measuredSidebar?.translate(-hostOrigin)

    LaunchedEffect(preferMorph, tabsDestination, sideDestination, side, density.density) {
        if (!preferMorph || tabsDestination == null || sideDestination == null) {
            if (!preferMorph) motion.snapTo(side)
            return@LaunchedEffect
        }
        motion.updateGeometry(tabsDestination, sideDestination, density.density)
        motion.retarget(side)
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) motion.snapTo(side)
        var last = withFrameNanos { it }
        while (motion.running) {
            val current = withFrameNanos { it }
            motion.advance(((current - last) / 1_000_000_000.0).toFloat() / scale)
            last = current
        }
    }
    val running = preferMorph && motion.running
    // Hold the previous endpoint until the effect has initialized both measured destinations.
    // Rendering the requested target immediately can flash one full sidebar before the morph.
    val presentedSide = if (preferMorph && tabsDestination != null && sideDestination != null) motion.expanded else side
    val reserve = when {
        !canShowSidebar -> 0.dp
        preferMorph && running -> requestedWidth * motion.contentInsetProgress
        preferMorph -> if (presentedSide) requestedWidth else 0.dp
        else -> animatedWidth
    }
    var expandedOnDetail by remember(compact, top, alwaysExpandNavigationBar) { mutableStateOf(false) }
    val compactBar = (navigationScroll?.isCompact ?: (compact && !expandedOnDetail)) && !top && !alwaysExpandNavigationBar
    val manualCompact = animateFloatAsState(
        if (compactBar && navigationScroll == null) 1f else 0f, spring(dampingRatio = .82f, stiffness = 340f),
        label = "AdaptiveNavigationCompact",
    )
    val compactFraction = if (top || alwaysExpandNavigationBar) manualCompact
        else navigationScroll?.compactProgress ?: manualCompact
    val barStyle = if (top) GlasmioNavigationBarStyle.Horizontal else glasmioNavigationBarStyle()
    val inset = if (top) PaddingValues(start = reserve, top = 64.dp * if (preferMorph && running) 1f - motion.contentInsetProgress else if (presentedSide) 0f else 1f)
        else PaddingValues(bottom = barStyle.surfaceHeight + 18.dp)
    val searchProgress = searchTransition?.progress ?: 0f
    val navAlpha = (1f - searchProgress * 5f).coerceIn(0f, 1f)
    val dispatch: (T) -> Unit = { if (searchProgress < .12f) onSelected(it) }
    val reselect: (T) -> Unit = { if (searchProgress < .12f) onReselect?.invoke(it) }
    val hiddenForSearch = if (navAlpha <= 0f) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier
    val colors = LocalGlassColors.current

    CompositionLocalProvider(
        LocalGlasmioNavigationLayout provides layout,
        LocalGlasmioTabBarBounds provides state.tabBarBounds,
        LocalGlasmioSidebarExpanded provides presentedSide,
        LocalGlasmioSidebarInsets provides if (ltr) WindowInsets(left = reserve) else WindowInsets(right = reserve),
    ) {
        GlasmioBackdropHost(
            modifier.fillMaxSize().onGloballyPositioned { hostOrigin = it.positionInWindow() },
            sampledContent = {
                Box(Modifier.fillMaxSize().background(colors.groupedBackground)) { content(inset) }
            },
            overlayContent = {
                val backdrop = LocalGlassBackdrop.current
                LocalGlasmioAdaptiveContentOverlay.current?.invoke(this, inset)
                // Endpoints stay measured while the hosted controls are visible only at rest.
                // State changes can therefore retarget a moving spring without waiting for layout.
                if (preferMorph) {
                    Box(
                        Modifier.align(Alignment.CenterStart).padding(8.dp)
                            .width(requestedWidth - 16.dp).fillMaxHeight()
                            .onGloballyPositioned { measuredSidebar = it.boundsInWindow() },
                    )
                }
                val showSide = if (preferMorph) presentedSide && !running else side
                val showTabs = if (preferMorph) !presentedSide && !running else !side
                val keepSide = showSide || (preferMorph && running)
                val keepTabs = showTabs || (preferMorph && (running || tabsBounds == null))

                if (keepSide) {
                    val panel = Modifier.align(Alignment.CenterStart).padding(8.dp).width(requestedWidth - 16.dp)
                        .fillMaxHeight().then(hiddenForSearch).graphicsLayer { alpha = navAlpha }
                    val sidebarItems: @Composable ColumnScope.() -> Unit = {
                        GlasmioIconButton("rectangle", glasmioString("collapse"), state::toggleSidebar, enabled = showSide && navAlpha > .5f)
                        items.forEach { item ->
                            GlasmioSidebarRow(item.label, item.symbol.systemName, selected == item.key,
                                { dispatch(item.key) }, modifier = Modifier.onGloballyPositioned {
                                    if (showSide) onItemBoundsChanged?.invoke(item.key, it.boundsInWindow())
                                }, enabled = showSide && navAlpha > .5f)
                        }
                    }
                    if (showSide) {
                        GlasmioSidebar(panel.verticalScroll(rememberScrollState()), sidebarItems)
                    } else {
                        // Capture only the inside of the panel. The separate morph surface supplies
                        // its background, otherwise the endpoint's curved outline gets drawn twice.
                        Column(
                            panel.clearAndSetSemantics { hideFromAccessibility() }
                                .adaptiveEndpointLayer(sidebarPreview, false)
                                .padding(12.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            content = sidebarItems,
                        )
                    }
                }
                if (keepTabs) {
                    Row(
                        Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter).padding(8.dp)
                            .then(if (!showTabs) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)
                            .onGloballyPositioned { tabsBounds = it.boundsInWindow() }
                            .then(hiddenForSearch).graphicsLayer { alpha = navAlpha }
                            .adaptiveEndpointLayer(tabPreview, showTabs),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (canShowSidebar) {
                            if (showTabs) GlasmioIconButton("rectangle", glasmioString("expand"), state::toggleSidebar, enabled = navAlpha > .5f)
                            else Box(Modifier.size(LocalGlassDimensions.current.iconButtonSize), contentAlignment = Alignment.Center) {
                                SfIcon("rectangle", null, tint = colors.content, size = 20.dp)
                            }
                        }
                        val barModifier = Modifier.onGloballyPositioned {
                            if (showTabs) state.tabBarBounds.value = it.boundsInWindow()
                        }
                        if (showTabs && !top && items.size > 1) {
                            val trailing = items.last()
                            GlasmioNavigationBarWithTrailingItem(
                                items = items.dropLast(1), trailingItem = trailing, selectedKey = selected,
                                onSelected = { if (showTabs) dispatch(it) }, onExpand = { if (navigationScroll != null) navigationScroll.expand() else expandedOnDetail = true },
                                compactProgress = compactFraction,
                                modifier = if (navigationScroll == null || alwaysExpandNavigationBar) barModifier
                                    else barModifier.glasmioNavigationScrollHint(navigationScroll.scrollHintProgress),
                                style = barStyle,
                                detachTrailingItem = separateNavigationItem,
                                onItemBoundsChanged = onItemBoundsChanged,
                                onReselect = { if (compactFraction.value < .74f) reselect(it) },
                            )
                        } else if (showTabs && top && separateNavigationItem && items.size > 1) {
                            val trailing = items.last()
                            DesktopNavigationCapsule(items.dropLast(1), selected, dispatch, barModifier, barStyle, false, backdrop,
                                onItemBoundsChanged = onItemBoundsChanged, onReselect = reselect)
                            GlasmioIconButton(trailing.symbol.systemName, trailing.contentDescription, { dispatch(trailing.key) },
                                modifier = Modifier.onGloballyPositioned { onItemBoundsChanged?.invoke(trailing.key, it.boundsInWindow()) },
                                enabled = navAlpha > .5f,
                                emphasis = if (selected == trailing.key) io.github.lladlam.winglass.glass.GlassEmphasis.Prominent
                                    else io.github.lladlam.winglass.glass.GlassEmphasis.Regular)
                        } else if (showTabs) {
                            DesktopNavigationCapsule(items, selected, dispatch, barModifier, barStyle, compactBar, backdrop,
                                onItemBoundsChanged = onItemBoundsChanged, onReselect = reselect)
                        } else {
                            GlasmioNavigationBarContent(
                                items, selected, {}, barModifier, style = barStyle, compact = compactBar, backdrop = backdrop,
                            )
                        }
                    }
                }
                if (running) {
                    GlasmioSidebarMorphSurface(
                        backdrop = backdrop,
                        bounds = { motion.bounds },
                        cornerRadius = { motion.cornerRadius },
                        sidebarMaterialProgress = { motion.materialProgress },
                    )
                    TabSidebarContentPreview(tabPreview, { motion.bounds }, { motion.cornerRadius }, { motion.tabsPreviewProgress })
                    TabSidebarContentPreview(sidebarPreview, { motion.bounds }, { motion.cornerRadius }, { motion.sidebarPreviewProgress })
                }
                foreground(layout)
            },
        )
    }
}
