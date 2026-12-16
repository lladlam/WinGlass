// Bottom platter press equations from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs

internal fun desktopBottomPlatterScale(
    widthDp: Float, heightDp: Float, compactDp: Float, compact: Float, press: Float,
): Float {
    if (!widthDp.isFinite() || !heightDp.isFinite() || !compactDp.isFinite() ||
        !compact.isFinite() || !press.isFinite() || widthDp <= 0 || heightDp <= 0 || compactDp <= 0
    ) return 1f
    fun lift(short: Float, long: Float): Float =
        if (long < 120f) 16f else 16f - 12f * ((short - 44f) / 116f).coerceIn(0f, 1f)
    val long = maxOf(widthDp, heightDp)
    val t = compact.coerceIn(0f, 1f)
    val eased = t * t * (3f - 2f * t)
    val length = lerp(long, compactDp, compact).coerceAtLeast(1f)
    return 1f + lerp(lift(minOf(widthDp, heightDp), long), lift(compactDp, compactDp), eased) * press / length
}

internal fun desktopBottomPlatterSpring(lengthDp: Float, pressed: Boolean): SpringSpec<Float> {
    val n = if (lengthDp < 120f) 0f else ((lengthDp - 44f) / 116f).coerceIn(0f, 1f)
    val response = if (pressed) lerp(.262f, .314f, n) else lerp(.4f, .36f, n)
    val damping = if (pressed) .625f else lerp(.375f, .6f, n)
    return spring(damping, (4.0 * PI * PI / (response * response)).toFloat(), .001f)
}

internal fun desktopBottomPlatterLabelScale(distance: Float, panelScale: Float, lensWeight: Float): Float {
    val t = abs(distance).coerceIn(0f, 1f)
    val follow = t * t * (3f - 2f * t)
    return panelScale - (panelScale - 1f) * (1f - follow) * lensWeight.coerceIn(0f, 1f)
}
