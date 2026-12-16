// Destination-space toolbar contacts use the pinned Glasmio continuous field rule (Apache-2.0).
package io.github.lladlam.winglass.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import io.github.lladlam.winglass.DesktopOptics
import io.github.lladlam.winglass.DesktopToolbarGroup
import io.github.lladlam.winglass.DesktopToolbarUnion
import io.github.lladlam.winglass.LocalDesktopToolbarGroup
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.drawGlass
import io.github.lladlam.winglass.glass.render.Backdrop

internal val LocalDesktopBottomContact = staticCompositionLocalOf<DesktopToolbarGroup?> { null }
internal val LocalBottomControlContactMemberActive = staticCompositionLocalOf<() -> Boolean> { { true } }

@Composable
internal fun Modifier.bottomContactMember(group: DesktopToolbarGroup, liveMotion: () -> Float = { 0f }): Modifier {
    val key = remember { Any() }
    val active = rememberUpdatedState(LocalBottomControlContactMemberActive.current)
    val motion = rememberUpdatedState(liveMotion)
    DisposableEffect(group, key) { onDispose { group.release(key) } }
    return onGloballyPositioned { group.place(key, it, { motion.value() }, { active.value() }) }
}

internal fun bottomContactSmoothness(full: Float, mergedProgress: Float?): Float =
    full * (mergedProgress?.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 1f)

// Avoid running the union shader over empty space at the settled detached endpoint.
internal fun bottomContactRuns(bounds: List<Rect>, reach: Float): List<List<Rect>> {
    val runs = mutableListOf<MutableList<Rect>>()
    for (rect in bounds.sortedBy { it.left }) {
        val run = runs.lastOrNull()
        if (run != null && run.size < io.github.lladlam.winglass.MaxToolbarCapsules &&
            run.any { rect.left <= it.right + reach && rect.top <= it.bottom + reach && rect.bottom >= it.top - reach }
        ) run.add(rect) else runs.add(mutableListOf(rect))
    }
    return runs
}

const val ToolbarDetachProgress = .8f

@Composable
internal fun DesktopToolbarContactHost(
    modifier: Modifier,
    backdrop: Backdrop,
    enabled: Boolean = true,
    separation: () -> Float,
    bottom: Boolean = false,
    content: @Composable () -> Unit,
) {
    val appearance = LocalGlassAppearance.current
    val colors = LocalGlassColors.current
    val diffusion = appearance.resolvedGlassDiffusion
    val layer = if (bottom) rememberGraphicsLayer() else null
    val group = remember(backdrop, layer) {
        DesktopToolbarGroup(backdrop, layer?.let { DesktopBottomLensSources(backdrop, it) })
    }
    DisposableEffect(group) { onDispose { group.clear() } }
    val frame = backdrop.frame
    val participating = enabled && !appearance.reduceTransparency && frame != null
    val pulse = remember { DesktopToolbarPulse() }.takeIf { participating && !bottom }
    Box(modifier.onGloballyPositioned {
        group.host = it
        group.bottomLens?.materialCoordinates = it
    }.drawWithContent {
        val paintShared: DrawScope.() -> Unit = {
            val host = group.host?.takeIf { it.isAttached }
            val source = frame?.sourceCoordinates?.takeIf { it.isAttached }
            val sampled = frame?.shader
            if (participating && host != null && source != null && sampled != null) {
                val t = separation().takeIf { it.isFinite() } ?: 0f
                val smoothing = when {
                    !appearance.usesRefraction -> 0f
                    bottom -> bottomContactSmoothness(6.dp.toPx(), t)
                    else -> 36.dp.toPx() * (1f - (t / ToolbarDetachProgress).coerceIn(0f, 1f))
                }
                val runs = if (bottom) bottomContactRuns(group.geometry(), smoothing) else group.groups(8.dp.toPx())
                for (run in runs) {
                    val thickness = run.minOf { it.height }
                    val pose = pulse?.pose((run.maxOf { it.right } - run.minOf { it.left }) / density, thickness / density)
                        ?: DesktopToolbarContour()
                    val rim = desktopToolbarPulseRects(run, pose, density, layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl)
                    val p = navigationGlassGeometryProfile(thickness / density, NavigationGlassMaterial.RegularSmall)
                    val dark = colors.isDark
                    val strength = if (appearance.usesRefraction) -p.innerAmount * density else 0f
                    val optics = DesktopOptics(p.innerHeight * density, strength, p.outerHeight * density,
                        p.outerAmount * density, if (strength != 0f) .6f else 0f,
                        p.mainBlurDistance0, p.mainBlurAlpha0, p.mainBlurAlpha1, p.blurRadius * density,
                        p.blurRadius * density * 1.6f, regularGlassDiffusionFillWeights(if (dark) 1f else 0f, 1f, diffusion),
                        if (dark) 1.3f else 1.2f, if (dark) .125f else .4f, if (dark) 1.125f else 1.03f,
                        if (dark) .4f else 0f, dark, false)
                    drawGlass(sampled, source, host, 0f, 0f, 0f, regularGlassDiffusionFaceFill(dark, diffusion),
                        optics = optics, allowOuterStroke = true, frame = frame,
                        toolbar = DesktopToolbarUnion(rim, if (rim.size > 1) smoothing else 0f))
                }
            }
        }
        if (layer != null && group.bottomLens?.capturing == true && size.width >= 1f && size.height >= 1f) {
            // Copy density values before recording; the outer Compose draw scope otherwise
            // delegates back into itself as its context is installed on the recording layer.
            layer.record(Density(density, fontScale), layoutDirection,
                IntSize(ceil(size.width).toInt(), ceil(size.height).toInt()), paintShared)
            drawLayer(layer)
        } else paintShared()
        drawContent()
    }) {
        if (bottom) CompositionLocalProvider(LocalDesktopBottomContact provides group.takeIf { participating }, content = content)
        else CompositionLocalProvider(
            LocalDesktopToolbarGroup provides group.takeIf { participating },
            LocalDesktopToolbarPulse provides pulse,
            content = content,
        )
    }
}

@Composable
fun GlasmioToolbarContactRow(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = GlasmioToolbarContactRow(modifier, backdrop, enabled, Arrangement.spacedBy(8.dp), content)

@Composable
fun GlasmioToolbarContactRow(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    enabled: Boolean = true,
    horizontalArrangement: Arrangement.Horizontal,
    content: @Composable RowScope.() -> Unit,
) = DesktopToolbarContactHost(modifier, backdrop, enabled, { 0f }) {
    Row(horizontalArrangement = horizontalArrangement, verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun BottomNavigationContact(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    mergedProgress: State<Float>? = null,
    content: @Composable RowScope.() -> Unit,
) = DesktopToolbarContactHost(modifier, backdrop, separation = { mergedProgress?.value ?: 1f }, bottom = true) {
    Row(Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically, content = content)
}
