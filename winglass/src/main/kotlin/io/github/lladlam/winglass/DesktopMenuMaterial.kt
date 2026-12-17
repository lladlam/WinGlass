// Ported handoff policy from Glasmio c0c1950 (Apache-2.0), copyright 2026 NEORUAA.
package io.github.lladlam.winglass

import io.github.lladlam.winglass.glass.NavigationGlassMaterial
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

internal fun DesktopMenuGeometry.menuFaceOptics(density: Float, dark: Boolean, diffusion: Float): DesktopOptics {
    val destination = navigationGlassGeometryProfile(incoming.size.minDimension / density, NavigationGlassMaterial.RegularMedium)
    val outline = toolbarOutline
    val t = menuMaterialProgress
    val source = if (hasToolbarMaterialSource && t < 1f && outline != null)
        desktopToolbarContactOptics(outline.capsules.minOf { it.height }, density, dark, diffusion)
    else null
    if (t <= 0f && source != null) return source

    fun fade(from: Float?, to: Float) = from?.let { materialMix(it, to, t) } ?: to
    val lens = extraMenuLensWeight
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
        source?.fillWeights ?: regularGlassDiffusionFillWeights(if (dark) 1f else 0f, 1f, diffusion),
        if (dark) 1.3f else 1.2f, if (dark) .125f else .4f, if (dark) 1.125f else 1.03f,
        fade(source?.luminanceRollOff, if (dark) .65f else 0f),
        dark, false,
    )
}
