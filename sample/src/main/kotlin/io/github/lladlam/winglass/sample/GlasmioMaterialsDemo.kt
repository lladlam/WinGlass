// Adapted from Glasmio's sample, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.glass.render.LocalGlassAdaptiveLuminanceRange
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.swipeBackExcluded
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlasmioMaterialButton
import io.github.lladlam.winglass.glass.GlasmioToolbarContactRow
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioButtonSize
import io.github.lladlam.winglass.ui.GlasmioGroupedList
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioListRow
import io.github.lladlam.winglass.ui.GlasmioMenu
import io.github.lladlam.winglass.ui.GlasmioMenuItem
import io.github.lladlam.winglass.ui.GlasmioMenuSeparator
import io.github.lladlam.winglass.ui.GlasmioPopover
import io.github.lladlam.winglass.ui.GlasmioSwitch
import io.github.lladlam.winglass.ui.GlasmioToolbarActionGroup
import io.github.lladlam.winglass.scaffold.GlasmioToolbarActionStyle
import io.github.lladlam.winglass.scaffold.GlasmioPinnedListPage
import io.github.lladlam.winglass.scaffold.LocalGlasmioExternalPinnedTitle
import io.github.lladlam.winglass.scaffold.LocalGlasmioSharedTopTabs
import io.github.lladlam.winglass.core.IosPageHorizontalPadding
import io.github.lladlam.winglass.ui.glasmioGroupedListClip
import io.github.lladlam.winglass.ui.glasmioGroupedListRowBackground
import io.github.lladlam.winglass.ui.glasmioMenuGesture
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Interactive Materials catalog and a static-background Adaptive Glass fixture. */
@Composable
internal fun GlasmioMaterialsDemo(onAdaptive: () -> Unit, onBack: () -> Unit) {
    var separated by rememberSaveable { mutableStateOf(false) }
    var fusion by rememberSaveable { mutableStateOf(false) }
    var favorite by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val pageActive = LocalPortHeaderActionBinding.current?.active != false
    val currentPageActive by rememberUpdatedState(pageActive)
    LaunchedEffect(pageActive) { if (!pageActive) menuExpanded = false }
    val scroll = rememberLazyListState()
    val dark = LocalGlassColors.current.isDark
    val wallpaper = remember(dark) {
        // Original palette, not the pinned sample's proprietary bitmap. A fixed
        // multicolour source makes the four material recipes optically observable.
        Brush.linearGradient(if (dark) listOf(Color(0xff171e47), Color(0xff4c375d), Color(0xff395971))
            else listOf(Color(0xffb2d8f2), Color(0xffd9b7e5), Color(0xffedc4ac)))
    }
    GlasmioPinnedListPage(
        "Materials", modifier = Modifier.portObservedScroll(scroll).testTag("pinned-materials-demo"),
        listState = scroll, onNavigateBack = onBack,
        verticalArrangement = Arrangement.spacedBy(20.dp), backgroundBrush = wallpaper,
        showScrollBar = true, bodyOverBackdrop = true,
    ) {
        item(key = "adaptive-glass") {
            GlasmioGroupedList {
                GlasmioListRow(
                    title = "Adaptive Glass",
                    subtitle = "Drag a surface through light and shade",
                    onClick = onAdaptive,
                    showTopSeparator = false,
                )
            }
        }
        items(NavigationGlassMaterial.entries, key = { it.name }) { material ->
            val (title, description) = when (material) {
                NavigationGlassMaterial.RegularSmall -> "Regular Small" to "Compact surfaces"
                NavigationGlassMaterial.RegularMedium -> "Regular Medium" to "Floating controls"
                NavigationGlassMaterial.RegularLarge -> "Regular Large" to "Large surfaces"
                NavigationGlassMaterial.Clear -> "Clear" to "Minimal diffusion"
            }
            GlasmioMaterialButton(
                onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = 148.dp),
                cornerRadius = 32.dp, material = material,
            ) {
                Column(
                    Modifier.align(Alignment.CenterStart).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(title, style = IosTypography.title2)
                    Text(description, style = IosTypography.subheadline, color = LocalGlassColors.current.secondaryContent)
                }
            }
        }
        item(key = "material-buttons") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlasmioButton({}, Modifier.fillMaxWidth(), size = GlasmioButtonSize.Large) { Text("Glass") }
                GlasmioButton(
                    {}, Modifier.fillMaxWidth(), emphasis = GlassEmphasis.Prominent, size = GlasmioButtonSize.Large,
                ) { Text("Glass Prominent") }
            }
        }
        item(key = "material-toolbar") {
            // The liquid menu shares this focus tree; the ordinary Popup has its own.
            // Restore only after the outgoing menu is gone and the same launcher is live.
            val menuFocus = remember { FocusRequester() }
            val menuScope = rememberCoroutineScope()
            var focusVisit by remember { mutableStateOf<Any?>(null) }
            val openMenu: () -> Unit = {
                if (currentPageActive && !menuExpanded) {
                    focusVisit = Any()
                    menuExpanded = true
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GlasmioGroupedList(modifier = Modifier.glasmioGroupedListClip(), framed = false) {
                    GlasmioListRow(
                        "Separate Actions", modifier = Modifier.glasmioGroupedListRowBackground(), showTopSeparator = false,
                        trailing = { GlasmioSwitch(separated, { separated = it }) },
                    )
                    GlasmioListRow("Glass Fusion", modifier = Modifier.glasmioGroupedListRowBackground(),
                        trailing = { GlasmioSwitch(fusion, { fusion = it }) })
                }
                GlasmioToolbarContactRow(enabled = fusion) {
                    GlasmioToolbarActionGroup(
                        style = if (separated) GlasmioToolbarActionStyle.Separated else GlasmioToolbarActionStyle.Merged,
                    ) {
                        GlasmioIconButton(onClick = {}) { SfIcon("plus", "Add") }
                        GlasmioIconButton(onClick = { favorite = false }) { SfIcon("arrow.counterclockwise", "Reset") }
                        GlasmioIconButton(onClick = { favorite = !favorite }) {
                            SfIcon(if (favorite) "heart.fill" else "heart", if (favorite) "Unlike" else "Like")
                        }
                    }
                    GlasmioMenu(
                        expanded = menuExpanded,
                        onExpandedChange = { if (it) openMenu() else menuExpanded = false },
                        itemCount = 3,
                        onClosed = {
                            val closedVisit = focusVisit
                            if (!menuExpanded && closedVisit != null) menuScope.launch {
                                withFrameNanos { }
                                if (focusVisit === closedVisit && currentPageActive && !menuExpanded) {
                                    focusVisit = null
                                    menuFocus.requestFocus()
                                }
                            }
                        },
                        anchor = {
                            GlasmioIconButton(
                                onClick = openMenu,
                                modifier = Modifier.focusRequester(menuFocus)
                                    .glasmioMenuGesture(openMenu, mouseLongPress = true),
                            ) { SfIcon("ellipsis", "Example menu") }
                        },
                    ) { backdrop, close ->
                        GlasmioMenuItem(
                            title = "Merge Actions", onClick = { separated = !separated; close() },
                            checked = !separated, systemName = "circle.on.square.merge", backdrop = backdrop,
                        )
                        GlasmioMenuSeparator()
                        GlasmioMenuItem(
                            if (favorite) "Unlike" else "Like", { favorite = !favorite; close() },
                            systemName = if (favorite) "heart.fill" else "heart", backdrop = backdrop, checked = false,
                        )
                        GlasmioMenuItem(
                            "Reset", { favorite = false; separated = false; close() },
                            systemName = "arrow.counterclockwise", backdrop = backdrop, checked = false,
                        )
                    }
                }
            }
        }
        item(key = "materials-popover") {
            var popoverVisible by remember { mutableStateOf(false) }
            GlasmioPopover(
                visible = popoverVisible,
                onDismissRequest = { popoverVisible = false },
                adaptToSheet = false,
                anchor = { GlasmioButton({ popoverVisible = true }, size = GlasmioButtonSize.Medium) { Text("Popover") } },
            ) {
                Text("Glass picks up the colors behind it.")
            }
        }
    }
}

@Composable
internal fun AdaptiveAppearanceFixture(dark: Boolean, reduced: Boolean) {
    GlasmioTheme(isDark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
        Column(Modifier.fillMaxSize().background(LocalGlassColors.current.groupedBackground).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlasmioIconButton(onClick = {}) { SfIcon("chevron.left", "Back to Materials") }
                Text("Adaptive Glass", style = IosTypography.title2)
            }
            Text("Drag the glass between light and shade, or use the arrow keys. Background: generated test artwork.")
            GlassBackdropHost(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                sampledContent = {
                    Canvas(Modifier.fillMaxSize()) {
                        val swatches = listOf(Color(0xff181818), Color(0xff555555), Color(0xffdadada))
                        val band = size.width / 3f
                        swatches.forEachIndexed { i, color ->
                            drawRect(color, topLeft = Offset(i * band, 0f), size = Size(band + 1f, size.height))
                        }
                    }
                },
                overlayContent = { AdaptiveMaterialsBlock(controlled = true) },
            )
        }
    }
}

@Composable
internal fun GlasmioAdaptiveMaterialsDemo() {
    val headerInsets = WindowInsets.statusBars.union(WindowInsets.captionBar.only(WindowInsetsSides.Top))
    val dark = LocalGlassColors.current.isDark
    val sharedTabs = LocalGlasmioSharedTopTabs.current
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = { AdaptiveFixtureArtwork() },
        overlayContent = {
            // The surface reads only the wallpaper, never its own prior frame
            // or the moving light/dark chrome.
            AdaptiveMaterialsBlock(Modifier.windowInsetsPadding(headerInsets).padding(
                start = IosPageHorizontalPadding, end = IosPageHorizontalPadding,
                top = if (sharedTabs) 108.dp else 72.dp, bottom = 20.dp,
            ))
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsPadding(headerInsets)
                .heightIn(min = if (sharedTabs) 128.dp else 72.dp).drawWithContent {
                    val edgeColor = if (dark) Color(0xff191a20).copy(alpha = .88f) else Color.White.copy(alpha = .68f)
                    drawRect(Brush.verticalGradient(listOf(edgeColor, Color.Transparent), endY = size.height))
                    drawContent()
                })
            if (sharedTabs) {
                Text("Adaptive Glass", style = IosTypography.headline,
                    modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(headerInsets)
                        .padding(start = IosPageHorizontalPadding, top = 62.dp))
            } else LocalGlasmioExternalPinnedTitle.current?.invoke("Adaptive Glass", null, { 1f },
                Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsPadding(headerInsets))
        },
    )
}

@Composable
private fun AdaptiveMaterialsBlock(modifier: Modifier = Modifier, controlled: Boolean = false) {
    var x by rememberSaveable { mutableFloatStateOf(.5f) }
    var y by rememberSaveable { mutableFloatStateOf(.5f) }
    val appearance = LocalGlassAppearance.current
    val keyboardFocus = remember { FocusRequester() }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val width = minOf(180.dp, maxWidth)
        val height = minOf(132.dp, maxHeight)
        if (width <= 0.dp || height <= 0.dp) return@BoxWithConstraints
        val density = LocalDensity.current
        val horizontalTravel = with(density) { (maxWidth - width).toPx().coerceAtLeast(0f) }
        val verticalTravel = with(density) { (maxHeight - height).toPx().coerceAtLeast(0f) }
        CompositionLocalProvider(
            LocalGlassAppearance provides appearance.copy(adaptiveColorScheme = true),
            LocalGlassAdaptiveLuminanceRange provides (.2f.. .5f),
        ) {
            GlassSurface(
                modifier = Modifier.absoluteOffset {
                    IntOffset((x * horizontalTravel).roundToInt(), (y * verticalTravel).roundToInt())
                }.size(width, height)
                    .testTag("adaptive-glass-block")
                    .semantics { contentDescription = "Adaptive glass; move with arrow keys" }
                    .swipeBackExcluded()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                            Key.DirectionLeft -> { x = (x - .06f).coerceAtLeast(0f); true }
                            Key.DirectionRight -> { x = (x + .06f).coerceAtMost(1f); true }
                            Key.DirectionUp -> { y = (y - .06f).coerceAtLeast(0f); true }
                            Key.DirectionDown -> { y = (y + .06f).coerceAtMost(1f); true }
                            else -> false
                        }
                    }
                    .focusRequester(keyboardFocus)
                    .focusable()
                    .pointerInput(horizontalTravel, verticalTravel) {
                        detectDragGestures(onDragStart = { keyboardFocus.requestFocus() }) { change, amount ->
                            change.consume()
                            if (horizontalTravel > 0f) x = (x + amount.x / horizontalTravel).coerceIn(0f, 1f)
                            if (verticalTravel > 0f) y = (y + amount.y / verticalTravel).coerceIn(0f, 1f)
                        }
                    },
                cornerRadius = 32.dp,
                shape = ContinuousRoundedRectangle(32.dp),
                material = NavigationGlassMaterial.RegularMedium,
            ) {
                if (controlled) {
                    Column(Modifier.align(Alignment.Center).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Glass", style = IosTypography.headline)
                        Text("Secondary", color = LocalGlassColors.current.secondaryContent)
                        Text("Accent", color = Color(0xff29bb76))
                        Box(Modifier.size(20.dp).background(LocalContentColor.current))
                        Box(Modifier.size(12.dp).background(Color(0xff29bb76)))
                    }
                }
            }
        }
    }
}

/** Procedural bright/dark lanes instead of copying upstream wallpaper images. */
@Composable
private fun AdaptiveFixtureArtwork() {
    Canvas(Modifier.fillMaxSize()) {
        val middle = size.height / 2f
        drawRect(
            Brush.horizontalGradient(listOf(Color(0xFFE5F7FB), Color(0xFFFFC9A2), Color(0xFFFEF9D9))),
            size = Size(size.width, middle),
        )
        drawRect(
            Brush.horizontalGradient(listOf(Color(0xFF071A38), Color(0xFF301946), Color(0xFF062C36))),
            topLeft = Offset(0f, middle), size = Size(size.width, middle),
        )
        for (i in 0..5) {
            val cx = size.width * (i + .5f) / 6f
            drawCircle(Color(0xFFFFFFFF).copy(alpha = .45f), radius = middle * .20f, center = Offset(cx, middle * .68f))
            drawCircle(Color(0xFF42BFB0).copy(alpha = .38f), radius = middle * .12f, center = Offset(cx, middle * 1.45f))
        }
    }
}
