package io.github.lladlam.winglass.scaffold

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import io.github.lladlam.winglass.ui.GlasmioNavigationBarStyle
import io.github.lladlam.winglass.ui.GlasmioSidebar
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

@Composable
fun Modifier.glasmioAdaptiveContent(): Modifier = windowInsetsPadding(LocalGlasmioSidebarInsets.current)

@Composable
fun <T> GlasmioAdaptiveNavigationScaffold(
    items: List<GlasmioTabItem<T>>, selected: T, onSelected: (T) -> Unit,
    modifier: Modifier = Modifier, state: GlasmioAdaptiveNavigationState = rememberGlasmioAdaptiveNavigationState(),
    compact: Boolean = false,
    sidebarTransition: GlasmioSidebarTransition = GlasmioSidebarTransition.Automatic,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val layout = glasmioNavigationLayout()
    val top = layout == GlasmioNavigationLayout.TopTabs
    val width = LocalWindowInfo.current.containerDpSize.width
    val side = top && width >= 640.dp && state.sidebarExpanded
    val sideWidth = if (side) (width * .27f).coerceIn(230.dp, 360.dp) else 0.dp
    val animatedWidth by animateDpAsState(sideWidth, spring(dampingRatio = .82f, stiffness = 340f))
    val reserve = if (sidebarTransition == GlasmioSidebarTransition.SplitView) animatedWidth else sideWidth
    val barStyle = if (top) GlasmioNavigationBarStyle.Horizontal else glasmioNavigationBarStyle()
    val inset = if (side) PaddingValues(start = reserve + 10.dp)
        else if (top) PaddingValues(top = 64.dp) else PaddingValues(bottom = barStyle.surfaceHeight + 18.dp)
    val colors = LocalGlassColors.current
    CompositionLocalProvider(
        LocalGlasmioNavigationLayout provides layout,
        LocalGlasmioTabBarBounds provides state.tabBarBounds,
        LocalGlasmioSidebarExpanded provides side,
        LocalGlasmioSidebarInsets provides WindowInsets(left = reserve),
    ) {
        GlasmioBackdropHost(
            modifier.fillMaxSize(),
            sampledContent = {
                Box(Modifier.fillMaxSize().background(colors.groupedBackground)) { content(inset) }
            },
            overlayContent = {
                AnimatedVisibility(side, Modifier.align(Alignment.CenterStart)) {
                    GlasmioSidebar(
                        Modifier.padding(8.dp).width(sideWidth.coerceAtLeast(230.dp) - 16.dp)
                            .fillMaxHeight().verticalScroll(rememberScrollState()),
                    ) {
                        GlasmioIconButton("rectangle", glasmioString("collapse"), state::toggleSidebar)
                        items.forEach { item ->
                            GlasmioSidebarRow(item.label, item.symbol.systemName, selected == item.key, { onSelected(item.key) })
                        }
                    }
                }
                if (!side) {
                    Row(
                        Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (top && width >= 640.dp) {
                            GlasmioIconButton("rectangle", glasmioString("expand"), state::toggleSidebar)
                        }
                        GlasmioNavigationBar(
                            items, selected, onSelected,
                            Modifier.onGloballyPositioned { state.tabBarBounds.value = it.boundsInWindow() },
                            style = barStyle, compact = compact && !top,
                        )
                    }
                }
            },
        )
    }
}
