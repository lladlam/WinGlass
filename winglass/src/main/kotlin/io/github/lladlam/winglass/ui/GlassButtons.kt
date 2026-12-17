// Glasmio button metrics and appearance, c0c1950, Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import io.github.lladlam.winglass.glass.resolvedToolbarInk
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.DesktopButtonSurface
import io.github.lladlam.winglass.retainMenuAnchorForeground
import io.github.lladlam.winglass.core.GlassDimensions
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon

enum class GlasmioButtonSize { Small, Medium, Large }

object GlasmioButtonDefaults {
    val SmallHeight = 28.dp
    val MediumHeight = 34.dp
    val LargeHeight = 50.dp

    fun height(size: GlasmioButtonSize?, dimensions: GlassDimensions): Dp = when (size) {
        GlasmioButtonSize.Small -> SmallHeight
        GlasmioButtonSize.Medium -> MediumHeight
        GlasmioButtonSize.Large -> LargeHeight
        null -> dimensions.controlHeight
    }
}

private fun buttonContainerTint(
    available: Boolean, prominent: Boolean, explicit: Color?, emphasisColor: Color, multiplier: Float,
): Color = when {
    !available -> Color.Unspecified
    explicit != null && explicit != Color.Unspecified -> explicit.copy(
        alpha = (explicit.alpha * (multiplier.takeIf { it.isFinite() } ?: 1.25f)).coerceIn(0f, 1f),
    )
    prominent -> emphasisColor
    else -> Color.Unspecified
}

@Composable
fun GlasmioButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    enabled: Boolean = true,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    sampleBackdrop: Boolean = true,
    size: GlasmioButtonSize? = null,
    destructive: Boolean = false,
    navigationSurfaceColor: Color? = null,
    navigationSurfaceAlphaMultiplier: Float = 1.25f,
    onLongClick: (() -> Unit)? = null,
    nativeNavigationFlex: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val prominent = enabled && emphasis == GlassEmphasis.Prominent
    val tint = buttonContainerTint(enabled, prominent, navigationSurfaceColor,
        if (destructive) colors.destructive else colors.prominentContainer, navigationSurfaceAlphaMultiplier)
    val foreground = when {
        !enabled -> if (colors.isDark) Color(0xFF404040) else Color(0xFFBFBFBF)
        prominent -> if (tint.luminance() > .42f) Color.Black else Color.White
        destructive -> colors.destructive
        else -> resolvedToolbarInk(colors, backdrop, tint == Color.Unspecified && sampleBackdrop).content
    }
    val padding = when (size) {
        GlasmioButtonSize.Small -> 10.dp
        GlasmioButtonSize.Medium -> 12.dp
        GlasmioButtonSize.Large -> 20.dp
        null -> 16.dp
    }
    DesktopButtonSurface(
        onClick, modifier.height(GlasmioButtonDefaults.height(size, GlasmioTheme.dimensions)),
        enabled, backdrop, ConvexCapsule, tint, foreground, sampleBackdrop, onLongClick, nativeNavigationFlex,
    ) {
        val style = MaterialTheme.typography.labelLarge.copy(color = foreground)
        Row(Modifier.padding(horizontal = padding).retainMenuAnchorForeground(),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (size == null) ProvideTextStyle(style) { content() }
            else ProvideTextStyle(style.copy(
                fontSize = if (size == GlasmioButtonSize.Small) 15.sp else 17.sp,
                lineHeight = 18.sp, letterSpacing = GlasmioTheme.letterSpacing(0.sp), fontWeight = FontWeight(510),
            )) { content() }
        }
    }
}

@Composable
fun GlasmioIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    enabled: Boolean = true,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    sampleBackdrop: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    nativeNavigationFlex: Boolean = false,
    size: Dp? = null,
    navigationSurfaceColor: Color? = null,
    navigationSurfaceAlphaMultiplier: Float = 1.25f,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val prominent = enabled && emphasis == GlassEmphasis.Prominent
    val tint = buttonContainerTint(enabled, prominent, navigationSurfaceColor,
        colors.prominentContainer, navigationSurfaceAlphaMultiplier)
    val foreground = when {
        !enabled -> if (colors.isDark) Color(0xFF404040) else Color(0xFFBFBFBF)
        prominent -> if (tint.luminance() > .42f) Color.Black else Color.White
        else -> resolvedToolbarInk(colors, backdrop, tint == Color.Unspecified && sampleBackdrop).content
    }
    DesktopButtonSurface(
        onClick, modifier.size(size ?: GlasmioTheme.dimensions.iconButtonSize), enabled, backdrop,
        CircleShape, tint, foreground, sampleBackdrop, onLongClick, nativeNavigationFlex,
    ) { Box(Modifier.fillMaxSize().retainMenuAnchorForeground(), contentAlignment = Alignment.Center, content = content) }
}

@Composable
fun GlasmioIconButton(
    systemName: String,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    enabled: Boolean = true,
    emphasis: GlassEmphasis = GlassEmphasis.Regular,
    onLongClick: (() -> Unit)? = null,
    nativeNavigationFlex: Boolean = false,
) = GlasmioIconButton(onClick, modifier, backdrop, enabled, emphasis,
    onLongClick = onLongClick, nativeNavigationFlex = nativeNavigationFlex) {
    SfIcon(systemName, contentDescription, Modifier.align(Alignment.Center), LocalContentColor.current, 20.dp)
}
