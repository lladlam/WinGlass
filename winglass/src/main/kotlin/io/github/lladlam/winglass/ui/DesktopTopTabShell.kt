// Panel response and edge excursion adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import io.github.lladlam.winglass.drawDesktopButtonGlow
import io.github.lladlam.winglass.glass.ConvexCapsule
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sign

internal data class TopTabShellSpring(val damping: Float, val stiffness: Float)

internal fun topTabShellSpring(widthDp: Float, pressed: Boolean): TopTabShellSpring {
    val length = widthDp.coerceAtLeast(44f)
    val factor = if (length < 120f) 0f else ((length - 44f) / 116f).coerceIn(0f, 1f)
    val response = if (pressed) .262 + (.314 - .262) * factor else .4 + (.36 - .4) * factor
    val damping = if (pressed) .625f else .375f + .225f * factor
    return TopTabShellSpring(damping, (4.0 * PI * PI / (response * response)).toFloat())
}

internal fun topTabShellScale(widthDp: Float, progress: Float): Float =
    1f + 16f * progress.coerceIn(0f, 1.16f) / widthDp.coerceAtLeast(44f)

internal fun topTabShellOffset(widthPx: Float, paddingPx: Float, displacement: Float): Float {
    if (widthPx <= 0f || !widthPx.isFinite() || !displacement.isFinite()) return 0f
    val fraction = (displacement / widthPx).coerceIn(-1f, 1f)
    return paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
}

internal class TopTabShellPointer {
    private var start by mutableStateOf<Float?>(null)
    var displacement by mutableFloatStateOf(0f)
        private set
    val pressed: Boolean get() = start != null

    fun onPress(point: Offset?) {
        start = point?.x
        displacement = 0f
    }

    fun move(localX: Float) { start?.let { displacement = localX - it } }
}

internal data class TopTabShellVisual(val puff: () -> Float, val excursion: () -> Float)

@Composable
internal fun rememberTopTabShellVisual(state: TopTabShellPointer, widthPx: Int, paddingPx: Float): TopTabShellVisual {
    val density = LocalDensity.current.density
    val widthDp = widthPx.coerceAtLeast(1) / density
    val pressed = state.pressed
    val spec = remember(widthDp, pressed) { topTabShellSpring(widthDp, pressed) }
    val puff = animateFloatAsState(if (pressed) 1f else 0f,
        spring(dampingRatio = spec.damping, stiffness = spec.stiffness, visibilityThreshold = .001f),
        label = "Adaptive top capsule press")
    val excursion = animateFloatAsState(topTabShellOffset(widthPx.toFloat(), paddingPx, state.displacement),
        spring(dampingRatio = .82f, stiffness = 440f, visibilityThreshold = .035f),
        label = "Adaptive top capsule excursion")
    return remember(puff, excursion) { TopTabShellVisual({ puff.value }, { excursion.value }) }
}

/** This canvas transform is deliberately after measuring the real pointer targets. */
internal fun Modifier.topTabShellPose(visual: TopTabShellVisual): Modifier = drawWithContent {
    val amount = visual.puff().takeIf { it > .001f } ?: 0f
    val x = visual.excursion().takeIf { abs(it) > .04f } ?: 0f
    if (amount == 0f && x == 0f) drawContent()
    else {
        val factor = topTabShellScale(size.width / density, amount)
        translate(left = x) { scale(factor, factor, pivot = center) { this@drawWithContent.drawContent() } }
    }
}

/** Paint on the track only. Never put the foreground labels into this layer. */
internal fun Modifier.topTabShellHighlight(
    visual: TopTabShellVisual, dark: Boolean, centerX: () -> Float,
): Modifier = drawWithCache {
    val mask = Path()
    when (val outline = ConvexCapsule.createOutline(size, layoutDirection, this)) {
        is Outline.Generic -> mask.addPath(outline.path)
        is Outline.Rounded -> mask.addRoundRect(outline.roundRect)
        is Outline.Rectangle -> mask.addRect(outline.rect)
    }
    onDrawWithContent {
        drawContent()
        val p = visual.puff().coerceIn(0f, 1f)
        if (p > .001f) {
            clipPath(mask) {
                drawDesktopButtonGlow(Offset(centerX().coerceIn(0f, size.width), size.height * .5f), p, 0f, dark, null)
            }
        }
    }
}
