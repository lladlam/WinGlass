// Ported handoff policy from Glasmio c0c1950 (Apache-2.0), copyright 2026 NEORUAA.
package io.github.lladlam.winglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.regularGlassDiffusionFaceFill
import io.github.lladlam.winglass.glass.navigationGlassGeometryProfile
import io.github.lladlam.winglass.glass.regularGlassDiffusionFillWeights

private fun materialMix(a: Float, b: Float, t: Float) = when {
    t <= 0f -> a
    t >= 1f -> b
    else -> a + (b - a) * t
}

/** The same live optics used by the original contact row and the first handed-off lobe. */
internal fun desktopToolbarContactOptics(
    thicknessPx: Float, density: Float, dark: Boolean, diffusion: Float, refracts: Boolean = true,
    adaptiveFraction: Float? = null,
): DesktopOptics {
    val p = navigationGlassGeometryProfile(thicknessPx / density, NavigationGlassMaterial.RegularSmall)
    val strength = if (refracts) -p.innerAmount * density else 0f
    val fraction = adaptiveFraction ?: if (dark) 1f else 0f
    fun blend(light: Float, dim: Float): Float = when (fraction) {
        0f -> light
        1f -> dim
        else -> materialMix(light, dim, fraction)
    }
    return DesktopOptics(p.innerHeight * density, strength, p.outerHeight * density,
        p.outerAmount * density, if (strength != 0f) .6f else 0f,
        p.mainBlurDistance0, p.mainBlurAlpha0, p.mainBlurAlpha1, p.blurRadius * density,
        p.blurRadius * density * 1.6f, regularGlassDiffusionFillWeights(fraction, 1f, diffusion),
        blend(1.2f, 1.3f), blend(.4f, .125f), blend(1.03f, 1.125f),
        blend(0f, .4f), dark, false, edgeDarkFraction = adaptiveFraction)
}

internal val DesktopMenuGeometry.hasToolbarMaterialSource: Boolean
    get() = toolbarOutline != null && outgoing?.isEmpty == false

/** Material follows the incoming menu, not the disappearing glyph's independent opacity. */
internal val DesktopMenuGeometry.menuMaterialProgress: Float
    get() = if (hasToolbarMaterialSource) frame.contentProgress.coerceIn(0f, 1f) else 1f

/** The large menu lens starts only after the first content appears. It also unwinds on reversal. */
internal val DesktopMenuGeometry.extraMenuLensWeight: Float
    get() = (menuMaterialProgress / .1f).coerceIn(0f, 1f)

internal fun DesktopMenuGeometry.menuOpticalDarkFraction(dark: Boolean): Float? {
    val source = toolbarOutline?.adaptiveToneAtAcquisition ?: return null
    if (!hasToolbarMaterialSource || menuMaterialProgress >= 1f) return null
    return materialMix(source, if (dark) 1f else 0f, extraMenuLensWeight)
}

internal fun DesktopMenuGeometry.menuFaceTint(dark: Boolean, diffusion: Float): Color {
    val target = regularGlassDiffusionFaceFill(dark, diffusion)
    val source = toolbarOutline?.adaptiveToneAtAcquisition ?: return target
    if (!hasToolbarMaterialSource || menuMaterialProgress >= 1f) return target
    val initial = when (source) {
        0f -> regularGlassDiffusionFaceFill(false, diffusion)
        1f -> regularGlassDiffusionFaceFill(true, diffusion)
        else -> lerp(regularGlassDiffusionFaceFill(false, diffusion), regularGlassDiffusionFaceFill(true, diffusion), source)
    }
    return if (menuMaterialProgress <= 0f) initial else lerp(initial, target, menuMaterialProgress)
}

internal fun DesktopMenuGeometry.menuFaceOptics(density: Float, dark: Boolean, diffusion: Float): DesktopOptics {
    val destination = navigationGlassGeometryProfile(incoming.size.minDimension / density, NavigationGlassMaterial.RegularMedium)
    val outline = toolbarOutline
    val t = menuMaterialProgress
    val source = if (hasToolbarMaterialSource && t < 1f && outline != null)
        desktopToolbarContactOptics(outline.capsules.minOf { it.height }, density,
            outline.adaptiveToneAtAcquisition?.let { it >= .5f } ?: dark, diffusion,
            adaptiveFraction = outline.adaptiveToneAtAcquisition)
    else null
    if (t <= 0f && source != null) return source

    fun fade(from: Float?, to: Float) = from?.let { materialMix(it, to, t) } ?: to
    val lens = extraMenuLensWeight
    val optical = menuOpticalDarkFraction(dark)
    val materialTone = outline?.adaptiveToneAtAcquisition?.takeIf { source != null }?.let {
        materialMix(it, if (dark) 1f else 0f, t)
    }
    fun tone(light: Float, dim: Float) = optical?.let { materialMix(light, dim, it) } ?: if (dark) dim else light
    return DesktopOptics(
        (fade(source?.innerHeight, destination.innerHeight * density) + frame.lensHeight * lens).coerceAtLeast(.001f),
        fade(source?.innerAmount, -destination.innerAmount * density) + frame.lensAmount * lens,
        fade(source?.outerHeight, destination.outerHeight * density),
        fade(source?.outerAmount, destination.outerAmount * density),
        .6f,
        fade(source?.blurDistance, destination.mainBlurDistance0),
        fade(source?.blurAlpha0, destination.mainBlurAlpha0),
        fade(source?.blurAlpha1, destination.mainBlurAlpha1),
        fade(source?.blurRadius, destination.blurRadius * density) + frame.portalBlur * lens,
        fade(source?.fillRadius, destination.blurRadius * density * 1.6f),
        if (materialTone != null) regularGlassDiffusionFillWeights(materialTone, 1f, diffusion)
        else source?.fillWeights ?: regularGlassDiffusionFillWeights(if (dark) 1f else 0f, 1f, diffusion),
        tone(1.2f, 1.3f), tone(.4f, .125f), tone(1.03f, 1.125f),
        fade(source?.luminanceRollOff, if (dark) .65f else 0f),
        dark, false, edgeDarkFraction = optical,
    )
}
