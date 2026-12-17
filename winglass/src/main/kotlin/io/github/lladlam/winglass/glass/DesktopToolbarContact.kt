// Destination-space toolbar contacts use the pinned Glasmio continuous field rule (Apache-2.0).
package io.github.lladlam.winglass.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import io.github.lladlam.winglass.glass.render.DesktopLuminanceProbe
import io.github.lladlam.winglass.glass.render.LocalGlassAdaptiveLuminanceRange
import io.github.lladlam.winglass.glass.render.adaptiveDarkTarget
import io.github.lladlam.winglass.glass.render.adaptiveDesktopInk
import io.github.lladlam.winglass.core.GlassColors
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
import androidx.compose.ui.geometry.Offset
import io.github.lladlam.winglass.DesktopToolbarAffine
import kotlin.math.ceil
import io.github.lladlam.winglass.desktopToolbarContactOptics
import io.github.lladlam.winglass.DesktopToolbarGroup
import io.github.lladlam.winglass.ToolbarContactPress
import io.github.lladlam.winglass.strongestToolbarPress
import io.github.lladlam.winglass.DesktopToolbarUnion
import io.github.lladlam.winglass.LocalDesktopToolbarGroup
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.drawGlass
import io.github.lladlam.winglass.glass.render.Backdrop

private val LocalToolbarTone = staticCompositionLocalOf<State<Float>?> { null }

/** Only untinted members of the group share its foreground scheme. */
@Composable
internal fun resolvedToolbarInk(colors: GlassColors, backdrop: Backdrop, sharesMaterial: Boolean): GlassColors {
    if (!sharesMaterial || LocalDesktopBottomContact.current != null ||
        LocalDesktopToolbarGroup.current?.backdrop !== backdrop || !LocalGlassAppearance.current.adaptiveColorScheme
    ) return colors
    val tone = LocalToolbarTone.current ?: return colors
    return adaptiveDesktopInk(colors, tone.value)
}

internal fun toolbarLuminanceBounds(runs: List<List<Rect>>): Rect? =
    runs.asSequence().flatten().filterNot { it.isEmpty }.fold(null as Rect?) { previous, rect ->
        if (previous == null) rect else Rect(minOf(previous.left, rect.left), minOf(previous.top, rect.top),
            maxOf(previous.right, rect.right), maxOf(previous.bottom, rect.bottom))
    }

internal val LocalFusedToolbarMenuGroup = staticCompositionLocalOf<DesktopToolbarGroup?> { null }
internal val LocalDesktopBottomContact = staticCompositionLocalOf<DesktopToolbarGroup?> { null }
internal val LocalBottomControlContactMemberActive = staticCompositionLocalOf<() -> Boolean> { { true } }

@Composable
internal fun Modifier.bottomContactMember(
    group: DesktopToolbarGroup, liveMotion: () -> Float = { 0f },
    press: () -> ToolbarContactPress? = { null },
    visualScale: () -> Float = { 1f },
): Modifier {
    val key = remember { Any() }
    val active = rememberUpdatedState(LocalBottomControlContactMemberActive.current)
    val motion = rememberUpdatedState(liveMotion)
    val highlight = rememberUpdatedState(press)
    val visual = rememberUpdatedState(visualScale)
    DisposableEffect(group, key) { onDispose { group.release(key) } }
    return onGloballyPositioned { group.place(key, it, { motion.value() }, { active.value() }, { highlight.value() }, { visual.value() }) }
}

internal fun bottomContactSmoothness(full: Float, mergedProgress: Float?): Float =
    full * (mergedProgress?.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 1f)

// Avoid running the union shader over empty space at the settled detached endpoint.
internal fun bottomContactRuns(bounds: List<Rect>, reach: Float): List<List<Rect>> =
    bottomContactMemberRuns(bounds, reach) { it }

internal fun <T> bottomContactMemberRuns(items: List<T>, reach: Float, rect: (T) -> Rect): List<List<T>> {
    val runs = mutableListOf<MutableList<T>>()
    for (item in items.sortedBy { rect(it).left }) {
        val b = rect(item)
        val run = runs.lastOrNull()
        if (run != null && run.size < io.github.lladlam.winglass.MaxToolbarCapsules &&
            run.any { r -> rect(r).let { b.left <= it.right + reach && b.top <= it.bottom + reach && b.bottom >= it.top - reach } }
        ) run.add(item) else runs.add(mutableListOf(item))
    }
    return runs
}

const val ToolbarDetachProgress = .8f

private fun toolbarContactSmoothnessDp(separation: Float): Float =
    36f * (1f - ((separation.takeIf(Float::isFinite) ?: 0f) / ToolbarDetachProgress).coerceIn(0f, 1f))

@Composable
internal fun DesktopToolbarContactHost(
    modifier: Modifier,
    backdrop: Backdrop,
    enabled: Boolean = true,
    separation: () -> Float,
    bottom: Boolean = false,
    lensSourceScale: ((Float) -> Offset)? = null,
    content: @Composable () -> Unit,
) {
    val appearance = LocalGlassAppearance.current
    val colors = LocalGlassColors.current
    val diffusion = appearance.resolvedGlassDiffusion
    val layer = if (bottom) rememberGraphicsLayer() else null
    val frame = backdrop.frame
    val participating = enabled && !appearance.reduceTransparency && frame != null
    val reach = rememberUpdatedState<() -> Float> {
        if (bottom && participating && appearance.usesRefraction) bottomContactSmoothness(6f, separation()) else 0f
    }
    val resolvedLensScale = rememberUpdatedState(lensSourceScale)
    val resolvedSeparation = rememberUpdatedState(separation)
    val resolvedRefracting = rememberUpdatedState { participating && appearance.usesRefraction }
    val group = remember(backdrop, layer) {
        DesktopToolbarGroup(backdrop, layer?.let { DesktopBottomLensSources(backdrop, it) { lift ->
            resolvedLensScale.value?.invoke(lift)
        } },
            bottomPressReachDp = { reach.value() },
            menuSmoothnessDp = {
                if (resolvedRefracting.value()) toolbarContactSmoothnessDp(resolvedSeparation.value()) else 0f
            })
    }
    DisposableEffect(group) { onDispose { group.clear() } }
    val adaptive = !bottom && participating && appearance.adaptiveColorScheme &&
        !java.lang.Boolean.getBoolean("winglass.qa.disableAdaptiveToolbar")
    val range = LocalGlassAdaptiveLuminanceRange.current
    var animated by remember { mutableStateOf(false) }
    if (adaptive) LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]
        snapshotFlow { (scale?.scaleFactor ?: 1f) > 0f }.collect { animated = it }
    }
    val probe = if (adaptive && animated) remember(frame) { DesktopLuminanceProbe() } else null
    val probePose = remember(probe) { mutableStateOf(Offset.Unspecified) }
    val probeFrame = remember(probe) { mutableLongStateOf(0L) }
    if (probe != null) DisposableEffect(probe, frame) {
        var revision = 0L
        val detach = frame?.observeHostFrame { probeFrame.longValue = ++revision }
        onDispose { detach?.invoke(); probe.close() }
    }
    var darkTarget by remember(colors.isDark, range, probe) { mutableStateOf(colors.isDark) }
    val tone = if (probe == null) null else animateFloatAsState(
        if (darkTarget) 1f else 0f, spring(dampingRatio = 1f, stiffness = 157.91367f, visibilityThreshold = .001f),
        label = "DesktopAdaptiveToolbar",
    )
    SideEffect { group.adaptiveTone = tone }
    val traceTone = remember { java.lang.Boolean.getBoolean("winglass.qa.traceAdaptiveToolbar") }
    val pulse = remember { DesktopToolbarPulse() }.takeIf { participating && !bottom }
    val tracePress = remember { java.lang.Boolean.getBoolean("winglass.qa.traceTopTabOptics") }
    // The source frame publishes from its own draw. Isolate this consumer's repaint
    // so its state change cannot redraw, republish and sample the background in a loop.
    val adaptiveLayer = if (probe != null) Modifier.graphicsLayer() else Modifier
    Box(modifier.onGloballyPositioned {
        group.host = it
        if (probe != null) probePose.value = it.localToWindow(Offset.Zero)
        group.bottomLens?.materialCoordinates = it
    }.then(adaptiveLayer).drawWithContent {
        val paintShared: DrawScope.(DesktopToolbarAffine?) -> Unit = { affine ->
            val host = group.host?.takeIf { it.isAttached }
            val source = frame?.sourceCoordinates?.takeIf { it.isAttached }
            val sampled = frame?.shader
            if (participating && host != null && source != null && sampled != null) {
                val t = separation().takeIf { it.isFinite() } ?: 0f
                val smoothing = when {
                    !appearance.usesRefraction -> 0f
                    bottom -> bottomContactSmoothness(6.dp.toPx(), t)
                    else -> toolbarContactSmoothnessDp(t) * density
                }
                val bottomRuns = if (bottom) group.bottomRuns(smoothing) else emptyList()
                val topRuns = if (bottom) emptyList() else group.keyedGroups(8.dp.toPx(), density)
                val runs = if (bottom) bottomRuns.map { run -> run.map { it.bounds } } else topRuns.map { run -> run.map { it.bounds } }
                if (probe != null) {
                    probePose.value
                    probeFrame.longValue
                    toolbarLuminanceBounds(runs)?.let { region ->
                        probe.sample(frame, host, region)?.let { value ->
                            darkTarget = adaptiveDarkTarget(value, darkTarget, colors.isDark, range)
                            if (traceTone) println("WG_TOOLBAR_TONE sample=$value dark=$darkTarget count=${probe.sampledCount} width=${region.width} height=${region.height}")
                        }
                    }
                }
                val fraction = tone?.value
                val dark = fraction?.let { it >= .5f } ?: colors.isDark
                for ((index, run) in runs.withIndex()) {
                    if (!bottom && group.hidesMenuMaterial(topRuns[index])) continue
                    val highlight = if (smoothing > 0f && run.size > 1) {
                        if (bottom) strongestToolbarPress(bottomRuns[index], density, dark)
                        else group.topPress(topRuns[index], density, dark)
                    } else null
                    if (tracePress && highlight != null && affine == null) println(
                        "${if (bottom) "BOTTOM" else "TOP"}_SHARED_PRESS ${highlight.center.x} ${highlight.center.y} " +
                            "${highlight.opacity.x} ${highlight.opacity.y} ${run.size}"
                    )
                    val thickness = run.minOf { it.height }
                    val pose = pulse?.pose((run.maxOf { it.right } - run.minOf { it.left }) / density, thickness / density)
                        ?: DesktopToolbarContour()
                    val rim = desktopToolbarPulseRects(run, pose, density, layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl)
                    val optics = desktopToolbarContactOptics(thickness, density, dark, diffusion, appearance.usesRefraction, fraction)
                    val fill = when (fraction) {
                        null -> regularGlassDiffusionFaceFill(dark, diffusion)
                        0f -> regularGlassDiffusionFaceFill(false, diffusion)
                        1f -> regularGlassDiffusionFaceFill(true, diffusion)
                        else -> lerp(regularGlassDiffusionFaceFill(false, diffusion), regularGlassDiffusionFaceFill(true, diffusion), fraction)
                    }
                    drawGlass(sampled, source, host, 0f, 0f, 0f, fill,
                        optics = optics, allowOuterStroke = true, frame = frame,
                        toolbar = DesktopToolbarUnion(rim, if (rim.size > 1) smoothing else 0f,
                            if (affine == null) highlight else highlight?.let(affine::highlight), affine))
                }
            }
        }
        if (layer != null && group.bottomLens?.capturing == true && size.width >= 1f && size.height >= 1f) {
            // Copy density values before recording; the outer Compose draw scope otherwise
            // delegates back into itself as its context is installed on the recording layer.
            val pose = group.bottomLens.affine()
            if (tracePress && pose != null) println("BOTTOM_LENS_AFFINE ${pose.pivot.x} ${pose.pivot.y} " +
                "${pose.scale.x} ${pose.scale.y} ${pose.reference.x} ${pose.reference.y}")
            layer.record(Density(density, fontScale), layoutDirection,
                IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) { paintShared(pose) }
            if (pose == null) drawLayer(layer) else paintShared(null)
        } else paintShared(null)
        drawContent()
    }) {
        if (bottom) CompositionLocalProvider(LocalDesktopBottomContact provides group.takeIf { participating }, content = content)
        else CompositionLocalProvider(
            LocalDesktopToolbarGroup provides group.takeIf { participating },
            LocalFusedToolbarMenuGroup provides group.takeIf { participating && appearance.usesRefraction && separation() < ToolbarDetachProgress },
            LocalDesktopToolbarPulse provides pulse,
            LocalToolbarTone provides tone,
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
) = BottomNavigationContact(backdrop, modifier, mergedProgress, null, content)

/** Supply a common scale only for the independently painted, lifted lens source. */
@Composable
fun BottomNavigationContact(
    backdrop: Backdrop,
    modifier: Modifier,
    mergedProgress: State<Float>?,
    lensSourceScale: ((lift: Float) -> Offset)?,
    content: @Composable RowScope.() -> Unit,
) = DesktopToolbarContactHost(modifier, backdrop, separation = { mergedProgress?.value ?: 1f },
    bottom = true, lensSourceScale = lensSourceScale) {
    Row(Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically, content = content)
}
