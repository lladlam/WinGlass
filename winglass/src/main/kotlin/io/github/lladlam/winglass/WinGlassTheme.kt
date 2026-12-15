package io.github.lladlam.winglass

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import io.github.lladlam.winglass.core.GlassAppearance as CoreGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassAppearance as LocalCoreGlassAppearance
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.defaultGlassColors

@Immutable
data class GlassAppearance(
    val liquidGlassEnabled: Boolean = true,
    val reduceTransparency: Boolean = false,
)

internal val LocalGlassAppearance = staticCompositionLocalOf { GlassAppearance() }

/** Installs Windows glass settings and Glasmio's typography roles using the host's font family. */
@Composable
fun WinGlassTheme(
    dark: Boolean = isSystemInDarkTheme(),
    appearance: GlassAppearance = GlassAppearance(),
    fontFamily: FontFamily = FontFamily.Default,
    dynamicTypeSize: IosDynamicTypeSize? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val type = remember(fontFamily, dynamicTypeSize, density, letterSpacing) {
        if (dynamicTypeSize == null) glasmioTextStyles(fontFamily, letterSpacing)
        else glasmioTextStyles(fontFamily, dynamicTypeSize, density, letterSpacing)
    }
    val typography = remember(type, fontFamily, dynamicTypeSize, letterSpacing) {
        val base = glasmioTypography(fontFamily)
        val sized = if (dynamicTypeSize == null) base else type.resizeMaterialTypography(base)
        sized.withLetterSpacing(letterSpacing)
    }
    val colorScheme = if (dark) {
        darkColorScheme(primary = Color(0xFF84BFFF), background = Color(0xFF17171A))
    } else {
        lightColorScheme(primary = Color(0xFF005BB5), background = Color(0xFFF2F2F6))
    }
    val colors = defaultGlassColors(dark, colorScheme.primary)
    CompositionLocalProvider(
        LocalGlassAppearance provides appearance,
        LocalCoreGlassAppearance provides CoreGlassAppearance(
            liquidGlassEnabled = appearance.liquidGlassEnabled, reduceTransparency = appearance.reduceTransparency,
        ),
        LocalGlassColors provides colors,
        LocalContentColor provides colors.content,
        LocalGlasmioTextStyles provides type,
        LocalGlasmioLetterSpacing provides letterSpacing,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
    }
}

/** Glasmio's mapping of semantic presets to Material roles (Copyright 2026 NEORUAA, Apache-2.0). */
fun glasmioTypography(fontFamily: FontFamily = FontFamily.Default): Typography {
    val text = glasmioTextStyles(fontFamily)
    return Typography(
        displayLarge = text[IosTextStyle.LargeTitle, IosTextVariant.Emphasized],
        displayMedium = text[IosTextStyle.Title1, IosTextVariant.Emphasized],
        displaySmall = text[IosTextStyle.Title2, IosTextVariant.Emphasized],
        headlineLarge = text[IosTextStyle.LargeTitle, IosTextVariant.Emphasized],
        headlineMedium = text[IosTextStyle.Title1, IosTextVariant.Emphasized],
        headlineSmall = text[IosTextStyle.Title2, IosTextVariant.Emphasized],
        titleLarge = text[IosTextStyle.Title3, IosTextVariant.Emphasized],
        titleMedium = text.headline,
        titleSmall = text[IosTextStyle.Subheadline, IosTextVariant.Emphasized],
        bodyLarge = text.body,
        bodyMedium = text.subheadline,
        bodySmall = text.footnote,
        labelLarge = text[IosTextStyle.Body, IosTextVariant.Emphasized],
        labelMedium = text.caption1,
        labelSmall = text.caption2,
    )
}
