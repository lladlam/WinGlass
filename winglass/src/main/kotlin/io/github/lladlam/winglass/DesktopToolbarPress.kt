// Shared press highlight follows the Glasmio c0c1950 BottomNavigationContact (Apache-2.0).
package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import org.jetbrains.skia.RuntimeShaderBuilder

internal data class ToolbarContactPress(
    val point: Offset, val progress: Float, val dissipation: Float,
    val localTo: LayoutCoordinates? = null,
)

internal data class ToolbarContactFrame(
    val key: Any, val bounds: Rect, val originalSize: Size, val axes: Offset,
    val pressCenter: Offset, val press: ToolbarContactPress?,
)

internal data class ToolbarSharedPress(
    val center: Offset, val radius: Offset, val opacity: Offset, val gain: Float,
    val washBounds: Rect, val roundWash: Boolean,
)

/** Like the upstream contact host, select one light, not a blend of one light per control. */
internal fun strongestToolbarPress(run: List<ToolbarContactFrame>, density: Float, dark: Boolean): ToolbarSharedPress? {
    if (run.size < 2) return null
    return selectToolbarPress(run, density, dark)
}

internal fun standaloneToolbarPress(
    size: Size, point: Offset, progress: Float, dissipation: Float, density: Float, dark: Boolean,
): ToolbarSharedPress? = selectToolbarPress(
    listOf(ToolbarContactFrame(Unit, Rect(Offset.Zero, size), size, Offset(1f, 1f), point,
        ToolbarContactPress(point, progress, dissipation))), density, dark,
)?.relativeTo(Offset(size.width / 2f, size.height / 2f))

private fun selectToolbarPress(run: List<ToolbarContactFrame>, density: Float, dark: Boolean): ToolbarSharedPress? {
    if (!density.isFinite() || density <= 0f) return null
    val active = run.filter { it.pressCenter.isValid() && it.press?.progress?.isFinite() == true }
        .maxByOrNull { it.press?.progress ?: 0f } ?: return null
    val press = active.press ?: return null
    val opacity = press.progress.coerceIn(0f, 1f)
    if (opacity <= .001f) return null
    val factor = desktopButtonSizeProgress(active.originalSize, density)
    val compact = active.originalSize.maxDimension / density < 120f
    val expansion = 1f + 3f * (press.dissipation.takeIf(Float::isFinite) ?: 0f).coerceIn(0f, 1f)
    val radius = minOf(active.originalSize.minDimension * .75f, 80f * density) * expansion
    val bounds = active.bounds
    return ToolbarSharedPress(
        Offset(active.pressCenter.x.coerceIn(bounds.left, bounds.right), active.pressCenter.y.coerceIn(bounds.top, bounds.bottom)),
        Offset(radius * active.axes.x, radius * active.axes.y),
        Offset(opacity * (1f - factor), opacity * if (compact) 1f else .3f - .1f * factor),
        desktopButtonDodgeGain(dark, null), bounds,
        active.originalSize.width == active.originalSize.height,
    )
}

internal fun RuntimeShaderBuilder.bindToolbarPress(press: ToolbarSharedPress) {
    uniform("pressCenter", press.center.x, press.center.y)
    uniform("pressRadius", press.radius.x, press.radius.y)
    uniform("pressOpacity", press.opacity.x, press.opacity.y)
    uniform("pressDodgeGain", press.gain)
    val b = press.washBounds
    uniform("pressBounds", b.left, b.top, b.right, b.bottom)
    uniform("pressRoundBounds", if (press.roundWash) 1f else 0f)
}

internal const val DesktopToolbarPressFunctions = NativeVibrantColorMatrixTransferFunctions +
    NativePressGlowApplyFunctions + NativePressMaskStart + NativePressMaskEnd + """
uniform float4 pressBounds;
uniform float pressRoundBounds;
float sharedPressWash(float2 p) {
    if (pressRoundBounds > .5) {
        float2 extent = max((pressBounds.zw - pressBounds.xy) * .5, float2(.0001));
        float2 local = (p - pressBounds.xy - extent) / extent;
        return clamp(.5 + (1.0 - length(local)) * min(extent.x, extent.y), 0.0, 1.0);
    }
    return step(pressBounds.x, p.x) * step(pressBounds.y, p.y)
        * step(p.x, pressBounds.z) * step(p.y, pressBounds.w);
}
half4 applySharedToolbarPress(half4 face, float2 p) {
    return nativeApplyPressGlow(face, pressOpacity.x * sharedPressWash(p),
        pressOpacity.y * nativePressShadow(p), pressDodgeGain);
}
"""

internal fun ToolbarSharedPress.relativeTo(pivot: Offset) =
    copy(center = center - pivot, washBounds = washBounds.translate(-pivot))

/** One pressed owner crosses into the overlay. Fade only forwards even if the morph reverses. */
internal class ToolbarMenuOpeningLight {
    private var retained: ToolbarSharedPress? = null
    private var acquired = false
    private var remaining = 1f

    fun project(
        menu: DesktopMenuGeometry, standaloneSize: Size? = null, capture: () -> ToolbarSharedPress?,
    ): ToolbarSharedPress? {
        val bounds = menu.outgoing?.takeUnless { it.isEmpty } ?: return null
        if (!acquired) {
            retained = capture()
            acquired = true
        }
        val light = retained ?: return null
        remaining = minOf(remaining,
            if (standaloneSize == null) menu.toolbarMix else menu.frame.sourceOpacity.coerceIn(0f, 1f))
        if (remaining <= .001f) {
            retained = null
            return null
        }
        val scale = if (standaloneSize == null) menu.toolbarScale ?: return null
            else Offset(bounds.width / standaloneSize.width, bounds.height / standaloneSize.height)
        if (!scale.isValid() || scale.x <= 0f || scale.y <= 0f) return null
        val center = bounds.center
        fun scalePoint(p: Offset) = Offset(p.x * scale.x, p.y * scale.y)
        return light.copy(center = center + scalePoint(light.center), radius = scalePoint(light.radius),
            opacity = light.opacity * remaining, washBounds = Rect(
                center + scalePoint(light.washBounds.topLeft),
                center + scalePoint(light.washBounds.bottomRight),
            ))
    }
}
