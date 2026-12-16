// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.scaffold

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal val LocalPageScrollBarState = compositionLocalOf<ScrollableState?> { null }

/** Keep the track at the safe trailing edge, independent of the list's horizontal item padding. */
@Composable
internal fun BoxScope.PageScrollBar(
    state: ScrollableState,
    contentPadding: PaddingValues,
    reverseScrolling: Boolean = false,
) {
    val track = remember(contentPadding) {
        object : PaddingValues by PaddingValues(0.dp) {
            override fun calculateTopPadding() = contentPadding.calculateTopPadding()
            override fun calculateBottomPadding() = contentPadding.calculateBottomPadding()
        }
    }
    GlasmioVerticalScrollBar(
        state = state,
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            .windowInsetsPadding(glasmioPageHorizontalInsets(includeSidebar = true)),
        trackPadding = track,
        reverseScrolling = reverseScrolling,
    )
}

/**
 * Measures caller-owned bars and supplies their occupied space to the body.
 * Apply [content]'s padding once, for example with [GlasmioListPage].
 */
@Composable
fun GlasmioScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets.glasmioPageSafeDrawing,
    containerColor: Color = LocalGlassColors.current.groupedBackground,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        contentWindowInsets = contentWindowInsets,
        containerColor = containerColor,
        contentColor = LocalGlassColors.current.content,
        content = content,
    )
}

/**
 * With [edgeBlur], the bars sample the body and [containerColor] through the desktop glass surface. A translucent or transparent container needs a provided glass backdrop
 * to sample the pixels behind it. Without one, the bars keep the page's original compositing.
 */
@Composable
fun GlasmioScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets.glasmioPageSafeDrawing,
    containerColor: Color = LocalGlassColors.current.groupedBackground,
    edgeBlur: Boolean,
    content: @Composable (PaddingValues) -> Unit,
) {
    // Desktop uses the same isolated sample/presentation layers as its optical surfaces.
    if (!edgeBlur || !LocalGlassAppearance.current.usesBackdrop) {
        GlasmioScaffold(modifier, topBar, bottomBar, contentWindowInsets, containerColor, content)
        return
    }
    var topHeight by remember { mutableIntStateOf(0) }
    var bottomHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    GlasmioBackdropHost(
        modifier = modifier.fillMaxSize(),
        sampledContent = {
            Box(Modifier.fillMaxSize().background(containerColor)) {
                content(
                    PaddingValues(
                        start = with(density) {
                            (if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) contentWindowInsets.getLeft(this, layoutDirection) else contentWindowInsets.getRight(this, layoutDirection)).toDp()
                        },
                        top = with(density) { maxOf(topHeight, contentWindowInsets.getTop(this)).toDp() },
                        end = with(density) {
                            (if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) contentWindowInsets.getRight(this, layoutDirection) else contentWindowInsets.getLeft(this, layoutDirection)).toDp()
                        },
                        bottom = with(density) { maxOf(bottomHeight, contentWindowInsets.getBottom(this)).toDp() },
                    ),
                )
            }
        },
        overlayContent = {
            GlassSurface(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().onSizeChanged { topHeight = it.height },
                cornerRadius = 0.dp,
            ) { topBar() }
            GlassSurface(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomHeight = it.height },
                cornerRadius = 0.dp,
            ) { bottomBar() }
        },
    )
}

/** A lazy body for [GlasmioScaffold] with a draggable scroll bar and bounce for short content. */
@Composable
fun GlasmioListPage(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        GlasmioOverscrollHost {
            LazyColumn(
                modifier = Modifier.fillMaxSize().consumeWindowInsets(contentPadding),
                state = state,
                flingBehavior = rememberGlasmioFlingBehavior(),
                contentPadding = contentPadding,
                content = content,
            )
        }
        if (LocalPageScrollBarState.current !== state) PageScrollBar(state, contentPadding)
    }
}
