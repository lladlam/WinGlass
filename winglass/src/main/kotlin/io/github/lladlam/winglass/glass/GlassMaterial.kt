package io.github.lladlam.winglass.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.GlassBackdropHostWithTrackedSource
import io.github.lladlam.winglass.OpticalGlassSurface
import io.github.lladlam.winglass.ui.DesktopControlLensSource
import io.github.lladlam.winglass.ui.LocalDesktopSheetLens
import io.github.lladlam.winglass.DesktopMaterialSpec
import io.github.lladlam.winglass.LocalBackdropFrame
import io.github.lladlam.winglass.glass.render.LocalPortableBackdrop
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
) = GlassBackdropHostWithTrackedSource(modifier, {}, { Box(Modifier.matchParentSize().background(sampledColor)) }, overlayContent)

@Composable
fun GlasmioBackdropProvider(backdrop: Backdrop, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalBackdropFrame provides backdrop.frame,
        LocalPortableBackdrop provides backdrop.takeIf { it.portable },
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
    CompositionLocalProvider(
        LocalBackdropFrame provides (if (sampleBackdrop) backdrop.frame else null),
        LocalPortableBackdrop provides backdrop.takeIf { sampleBackdrop && it.portable },
    ) {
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

/** A clickable material surface retaining its optical recipe through press, drag and release. */
@Composable
fun GlasmioMaterialButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    material: NavigationGlassMaterial = NavigationGlassMaterial.RegularSmall,
    cornerRadius: Dp = GlasmioTheme.dimensions.regularCornerRadius,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    content: @Composable BoxScope.() -> Unit,
) {
    io.github.lladlam.winglass.DesktopButtonSurface(
        onClick = onClick, modifier = modifier, enabled = enabled, backdrop = backdrop,
        shape = ContinuousRoundedRectangle(cornerRadius), tint = Color.Unspecified,
        contentColor = LocalGlassColors.current.content, material = material, cornerRadius = cornerRadius,
        content = content,
    )
}

/** Shared press/drag springs preserve platform input and accessibility semantics. */
@Composable
internal fun desktopControlLift(interaction: InteractionSource): Float {
    val pressed by interaction.collectIsPressedAsState()
    val dragged by interaction.collectIsDraggedAsState()
    val lift by animateFloatAsState(if (pressed || dragged) 1f else 0f,
        spring(dampingRatio = .75f, stiffness = 720f), label = "WinGlass lens lift")
    return lift
}

/** Desktop control lens. Fixed lift is also useful for device-parity fixtures. */
@Composable
fun GlassControlLens(
    style: NativeControlLensStyle,
    lift: Float,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    restingColor: Color = Color.Transparent,
    content: @Composable BoxScope.() -> Unit,
) = desktopGlassControlLens(style, lift, modifier, backdrop, restingColor, null, content = content)

@Composable
internal fun desktopGlassControlLens(
    style: NativeControlLensStyle,
    lift: Float,
    modifier: Modifier,
    backdrop: Backdrop,
    restingColor: Color,
    bottomSources: DesktopBottomLensSources?,
    liftedLabels: Backdrop? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { DesktopControlLensSource() }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val explicitSource = source.backdrop(backdrop)
    val sheetLens = LocalDesktopSheetLens.current?.takeIf {
        bottomSources == null && appearance.usesRefraction && backdrop === it.base
    }
    DisposableEffect(sheetLens) {
        val detach = sheetLens?.attach()
        onDispose { detach?.invoke() }
    }
    val effectiveBackdrop = bottomSources?.materialSource ?:
        if (explicitSource !== backdrop) explicitSource else sheetLens ?: backdrop
    val t = if (appearance.liquidGlassEnabled && lift.isFinite()) lift.coerceIn(0f, 1f) else 0f
    val coating = restingColor.copy(alpha = restingColor.alpha * (1f - .88f * t))
    CompositionLocalProvider(
        LocalBackdropFrame provides effectiveBackdrop.frame,
        LocalPortableBackdrop provides effectiveBackdrop.takeIf { it.portable },
    ) {
        OpticalGlassSurface(
            modifier = modifier.then(source.modifier),
            cornerRadius = 1000.dp,
            blurRadius = 0.dp,
            refraction = Dp.Unspecified,
            tint = coating,
            shape = ConvexCapsule,
            fallbackColor = restingColor.compositeOver(colors.elevatedBackground),
            magnification = 1f,
            sampleTarget = null,
            adaptiveAppearance = false,
            spec = DesktopMaterialSpec(NavigationGlassMaterial.Clear, colors.isDark,
                appearance.resolvedGlassDiffusion, false, style, lift),
            bottomSources = bottomSources,
            liftedLabels = liftedLabels,
            content = content,
        )
    }
}
