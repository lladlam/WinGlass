package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.scaffold.GlasmioAdaptiveNavigationScaffold
import io.github.lladlam.winglass.scaffold.LocalGlasmioExtendContentUnderSidebar
import io.github.lladlam.winglass.scaffold.LocalGlasmioTabBarBounds
import io.github.lladlam.winglass.scaffold.rememberGlasmioAdaptiveNavigationState
import io.github.lladlam.winglass.scaffold.rememberGlasmioSearchTransition
import io.github.lladlam.winglass.ui.GlasmioTabItem

internal class SidebarExtensionInput {
    var palette by mutableStateOf(false)
        private set
    var searching by mutableStateOf(false)
        private set
    var toggle: (() -> Unit)? = null
    fun dispatch(event: KeyEvent): Boolean = if (event.type != KeyEventType.KeyDown) false else when (event.key) {
        Key.B -> { toggle?.invoke(); true }
        Key.C -> { palette = !palette; true }
        Key.S -> { searching = !searching; true }
        else -> false
    }
}

/** Window fixture. The stripe pixels are emitted only inside the actual page content. */
@Composable internal fun SidebarExtensionFixture(
    dark: Boolean, rtl: Boolean, reduced: Boolean, extend: Boolean, inputs: SidebarExtensionInput,
    topTabLensFixture: Boolean = false,
    topTabMarker: Boolean = true,
) {
    val state = rememberGlasmioAdaptiveNavigationState()
    val search = if (topTabLensFixture) rememberGlasmioSearchTransition(inputs.searching) else null
    DisposableEffect(state, inputs) {
        inputs.toggle = state::toggleSidebar
        onDispose { inputs.toggle = null }
    }
    var selected by remember { mutableStateOf("Library") }
    val items = remember {
        listOf(
            GlasmioTabItem("Library", "Library", SfSymbol.House),
            GlasmioTabItem("Materials", "Materials", SfSymbol.Sparkles),
            GlasmioTabItem("Search", "Search", SfSymbol.Search),
        )
    }
    GlasmioTheme(isDark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalGlasmioExtendContentUnderSidebar provides extend,
        ) {
            val ink = LocalGlassColors.current.content
            GlasmioAdaptiveNavigationScaffold(items, selected, { selected = it },
                state = state, separateNavigationItem = true, searchTransition = search,
                onItemBoundsChanged = if (topTabLensFixture) ({ key, bounds ->
                    println("TOP_TAB_ITEM name=$key bounds=$bounds")
                }) else null,
            ) { inset ->
                if (System.getProperty("winglass.qa.traceTabBounds") == "true") {
                    val visibleBounds = LocalGlasmioTabBarBounds.current
                    LaunchedEffect(visibleBounds, state) {
                        snapshotFlow { Triple(state.sidebarExpanded, visibleBounds.value, selected) }.collect {
                            println("SIDEBAR_QA requested=${it.first} bounds=${it.second} selected=${it.third}")
                        }
                    }
                }
                if (topTabLensFixture && topTabMarker) Canvas(Modifier.fillMaxSize()) {
                    // Deliberately app-painted: no desktop pixels enter any plane.
                    val palette = if (inputs.palette) listOf(Color(0xFFFFB600), Color(0xFF382DCE), Color(0xFF24C8A8))
                        else listOf(Color(0xFFEF385C), Color(0xFF19CAE7), Color(0xFF7521BE))
                    val step = 12.dp.toPx()
                    repeat(17) { n ->
                        val x = size.width / 2f - 8 * step + n * step
                        drawRect(palette[n % palette.size], Offset(x, 14.dp.toPx()), Size(step, 31.dp.toPx()))
                    }
                }
                Box(Modifier.fillMaxSize().padding(inset)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val band = minOf(size.width, 114.dp.toPx())
                        val x = if (rtl) size.width - band else 0f
                        val colors = if (inputs.palette) listOf(Color(0xFF10AFEC), Color(0xFF792EE0), Color(0xFFFFAE21))
                            else listOf(Color(0xFFFA3F36), Color(0xFF02B77A), Color(0xFF116FE5))
                        if (System.getProperty("winglass.qa.sidebarToolbarSwatch") == "true") {
                            drawRect(colors[0], Offset(x, 22.dp.toPx()), Size(band, 59.dp.toPx()))
                        }
                        colors.forEachIndexed { i, color ->
                            val y = size.height * (.41f + i * .18f)
                            drawRect(color, Offset(x, y), Size(band, size.height * .15f))
                        }
                    }
                    Text(selected, Modifier.align(Alignment.Center).padding(16.dp), color = ink, style = IosTypography.largeTitle)
                }
            }
        }
    }
}
