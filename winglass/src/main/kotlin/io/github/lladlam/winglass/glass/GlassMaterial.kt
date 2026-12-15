package io.github.lladlam.winglass.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.OpticalGlassSurface
import io.github.lladlam.winglass.DesktopMaterialSpec
import io.github.lladlam.winglass.LocalBackdropFrame
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.emptyBackdrop

val LocalGlassBackdrop = staticCompositionLocalOf { emptyBackdrop() }
val LocalBlurBackdrop = staticCompositionLocalOf { emptyBackdrop() }
val ConvexCapsule: Shape = ContinuousRoundedRectangle(1000.dp)

enum class GlassEmphasis { Regular, Prominent }

@Composable
fun GlasmioBackdropHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) = GlassBackdropHost(modifier, sampledContent, overlayContent)

@Composable
fun GlasmioBackdropHost(
    sampledColor: Color,
    modifier: Modifier = Modifier,
    overlayContent: @Composable BoxScope.() -> Unit,
) = GlassBackdropHost(modifier, { Box(Modifier.matchParentSize().background(sampledColor)) }, overlayContent)

@Composable
fun GlasmioBackdropProvider(backdrop: Backdrop, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalBackdropFrame provides backdrop.frame,
        LocalGlassBackdrop provides backdrop,
        LocalBlurBackdrop provides backdrop,
        content = content,
    )
}

/** The desktop implementation of the measured Glasmio material variants. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    material: NavigationGlassMaterial = NavigationGlassMaterial.RegularSmall,
    cornerRadius: Dp = GlasmioTheme.dimensions.regularCornerRadius,
    shape: Shape = ContinuousRoundedRectangle(cornerRadius),
    tint: Color = Color.Unspecified,
    refraction: Dp = Dp.Unspecified,
    sampleBackdrop: Boolean = true,
    magnification: Float = 1f,
    sampleTarget: Offset? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val diffusion = appearance.resolvedGlassDiffusion
    val fill = if (tint != Color.Unspecified) tint else {
        val base = if (material == NavigationGlassMaterial.Clear) 0.14f else 0.30f
        colors.elevatedBackground.copy(alpha = base + (diffusion - 0.5f) * 0.24f)
    }
    val useNativeFace = tint == Color.Unspecified && !appearance.adaptiveColorScheme
    CompositionLocalProvider(LocalBackdropFrame provides (if (sampleBackdrop) backdrop.frame else null)) {
        OpticalGlassSurface(
            modifier = modifier,
            cornerRadius = cornerRadius,
            blurRadius = material.frostRadius * (0.65f + diffusion * 0.7f),
            refraction = refraction,
            tint = if (useNativeFace) {
                if (material == NavigationGlassMaterial.Clear) Color.Transparent
                else regularGlassDiffusionFaceFill(colors.isDark, diffusion)
            } else fill,
            spec = DesktopMaterialSpec(material, colors.isDark, diffusion, useNativeFace),
            shape = shape,
            fallbackColor = if (tint == Color.Unspecified) colors.elevatedBackground
                else tint.compositeOver(colors.elevatedBackground),
            adaptiveAppearance = appearance.adaptiveColorScheme && tint == Color.Unspecified,
            magnification = magnification,
            sampleTarget = sampleTarget,
            content = content,
        )
    }
}
