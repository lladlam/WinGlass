// Safe top-tab placement adapted from Glasmio c0c1950 (NEORUAA, Apache-2.0).
package io.github.lladlam.winglass.scaffold

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosPageHorizontalPadding

/** Measured logical endpoint widths; these exclude the normal horizontal page margin. */
data class GlasmioTopNavigationSides(val leading: Dp, val trailing: Dp)

internal data class DesktopTopTabInterval(val start: Int, val end: Int) {
    val width: Int get() = end - start
    fun centeredOrigin(window: Int, child: Int): Int =
        clampedOrigin((window - child) / 2, child)
    fun clampedOrigin(origin: Int, child: Int): Int =
        origin.coerceIn(start, (end - child).coerceAtLeast(start))
}

internal fun desktopTopTabInterval(window: Int, leading: Int, trailing: Int, margin: Int, gap: Int): DesktopTopTabInterval {
    val start = (margin + leading + if (leading > 0) gap else 0).coerceIn(0, window)
    val end = (window - margin - trailing - if (trailing > 0) gap else 0).coerceIn(start, window)
    return DesktopTopTabInterval(start, end)
}

@Composable
internal fun DesktopTopNavigationSlot(
    sides: GlasmioTopNavigationSides,
    modifier: Modifier = Modifier,
    content: @Composable (Dp) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth().height(54.dp), contentAlignment = Alignment.CenterStart) {
        val density = LocalDensity.current
        val viewport = constraints.maxWidth
        val safe = with(density) {
            desktopTopTabInterval(viewport, sides.leading.roundToPx(), sides.trailing.roundToPx(),
                IosPageHorizontalPadding.roundToPx(), 8.dp.roundToPx())
        }
        val animatedWidth by animateDpAsState(with(density) { safe.width.toDp() },
            spring(dampingRatio = .82f, stiffness = 340f), label = "SharedTopTabsWidth")
        var measuredWidth by remember { mutableIntStateOf(0) }
        val center = safe.centeredOrigin(viewport, measuredWidth) + measuredWidth / 2
        val animatedCenter by animateDpAsState(with(density) { center.toDp() },
            spring(dampingRatio = .82f, stiffness = 340f), label = "SharedTopTabsCenter")
        if (safe.width >= with(density) { 44.dp.roundToPx() }) {
            androidx.compose.foundation.layout.Box(Modifier.layout { child, outer ->
                // A narrowing endpoint takes effect before its animation catches up. Without
                // this intersection a spring could paint or hit-test through a live side action.
                val cap = minOf(safe.width, animatedWidth.roundToPx().coerceAtLeast(1), outer.maxWidth)
                val row = child.measure(outer.copy(minWidth = 0, maxWidth = cap))
                val origin = safe.clampedOrigin(animatedCenter.roundToPx() - row.width / 2, row.width)
                layout(viewport, row.height) { row.placeRelative(origin, 0) }
            }) {
                androidx.compose.foundation.layout.Box(Modifier.onSizeChanged { measuredWidth = it.width }) { content(with(density) { safe.width.toDp() }) }
            }
        }
    }
}
