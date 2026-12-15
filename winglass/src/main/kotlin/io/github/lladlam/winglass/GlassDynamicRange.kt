// Window policy adapted from Glasmio (c0c1950), Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface

/** The backing store, not the monitor or window output format. */
enum class GlassWorkingPrecision { Sdr8, ExtendedSrgbF16 }

enum class GlassPresentation {
    /** Skiko's ordinary Compose Desktop window submits SDR content, including on HDR monitors. */
    ComposeSdr,
}

/**
 * Requested brightness and the actual capabilities of this presentation path are tracked separately.
 * Headroom values are linear HDR/SDR luminance ratios; zero means platform automatic selection.
 */
@ConsistentCopyVisibility
data class GlassDynamicRangeState internal constructor(
    val hdrRequested: Boolean,
    val desiredHeadroom: Float?,
    val workingPrecision: GlassWorkingPrecision,
    val presentation: GlassPresentation,
    val appliedHeadroom: Float?,
    val displaySupportsHdr: Boolean?,
    val availableDisplayHeadroom: Float?,
)

internal fun desktopGlassDynamicRange(hdrEnabled: Boolean, desiredHeadroom: Float): GlassDynamicRangeState {
    require(desiredHeadroom.isFinite() && (desiredHeadroom == 0f || desiredHeadroom in 1f..10_000f)) {
        "Desired HDR headroom must be zero (automatic) or finite and in [1, 10000]."
    }
    return GlassDynamicRangeState(
        hdrRequested = hdrEnabled,
        desiredHeadroom = desiredHeadroom.takeIf { hdrEnabled },
        workingPrecision = if (hdrEnabled) GlassWorkingPrecision.ExtendedSrgbF16 else GlassWorkingPrecision.Sdr8,
        presentation = GlassPresentation.ComposeSdr,
        // Skiko does not currently expose HDR swapchain negotiation or display headroom.
        appliedHeadroom = null,
        displaySupportsHdr = null,
        availableDisplayHeadroom = null,
    )
}

internal val LocalGlassDynamicRange = staticCompositionLocalOf { desktopGlassDynamicRange(false, 0f) }

/**
 * Applies a range request to the backdrop hosts beneath [content]. Opt-in retains out-of-range
 * RGB through intermediate sampling. It cannot change an ordinary Compose Desktop window's
 * presentation mode, and does not force the display into HDR.
 */
@Composable
fun ProvideGlassDynamicRange(
    hdrEnabled: Boolean,
    desiredHeadroom: Float = 0f,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalGlassDynamicRange provides desktopGlassDynamicRange(hdrEnabled, desiredHeadroom),
        content = content)
}

@Composable
@ReadOnlyComposable
fun currentGlassDynamicRange(): GlassDynamicRangeState = LocalGlassDynamicRange.current

internal fun GlassWorkingPrecision.makeSurface(width: Int, height: Int): Surface = when (this) {
    GlassWorkingPrecision.Sdr8 -> Surface.makeRasterN32Premul(width, height)
    GlassWorkingPrecision.ExtendedSrgbF16 -> {
        // Use full float range, NOT RGBA_F16NORM. Optical coefficients and diffusion are
        // authored in gamma sRGB; preserve that transfer function rather than treating F16
        // storage as a request to interpolate in linear light.
        Surface.makeRaster(ImageInfo(width, height, ColorType.RGBA_F16,
            ColorAlphaType.PREMUL, ColorSpace.sRGB))
    }
}
