// From Glasmio (copyright 2026 NEORUAA, Apache-2.0).
package io.github.lladlam.winglass.icons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

enum class SfSymbol(
    val systemName: String,
    val codePoint: Int,
    val autoMirrored: Boolean = false,
) {
    House("house", 0x10039E),
    HouseFilled("house.fill", 0x10039F),
    MusicHouse("music.house", 0x1004BC),
    MusicHouseFilled("music.house.fill", 0x1004BD),
    SquareStack("square.stack", 0x10040B),
    SquareStackFilled("square.stack.fill", 0x10040C),
    Layers("square.3.layers.3d", 0x100BF0),
    InfoCircle("info.circle", 0x100174),
    Sparkles("sparkles", 0x1001BF),
    MusicNote("music.note", 0x10046A),
    MusicNoteSquareStackFilled("music.note.square.stack.fill", 0x10343A),
    RadioWaves("dot.radiowaves.left.and.right", 0x100319),
    RadioFilled("radio.fill", 0x100A95),
    Safari("safari", 0x1003AC),
    SafariFilled("safari.fill", 0x1003AD),
    MusicNoteList("music.note.list", 0x10046C),
    Microphone("mic", 0x1002B0),
    Heart("heart", 0x1002B4),
    Star("star", 0x1002C2),
    StarFilled("star.fill", 0x1002C3),
    Download("arrow.down.circle", 0x100078),
    DownloadFilled("arrow.down.circle.fill", 0x100079),
    Cloud("icloud", 0x10030B),
    CloudFilled("icloud.fill", 0x10030C),
    Clock("clock", 0x10042B),
    ClockFilled("clock.fill", 0x10042C),
    ArrowClockwise("arrow.clockwise", 0x100148),
    Warning("exclamationmark.triangle", 0x1001FE),
    Search("magnifyingglass", 0x1002AB),
    Settings("gear", 0x10035F),
    Gearshape("gearshape", 0x1008CB),
    PersonFilled("person.fill", 0x10026A),
    Waveform("waveform", 0x10066B),
    PlayFilled("play.fill", 0x100284),
    PauseFilled("pause.fill", 0x100286),
    ForwardFilled("forward.fill", 0x10028C),
    BackwardFilled("backward.fill", 0x10028A),
    Ellipsis("ellipsis", 0x100360),
    Close("xmark", 0x100184),
    ChevronBack("chevron.left", 0x100189, autoMirrored = true),
}

val LocalSfToolbarSymbols = staticCompositionLocalOf { false }
val LocalSfIconVariableWeight = compositionLocalOf<Float?> { null }
val LocalOptionTrailingIconInset = staticCompositionLocalOf { 0.dp }

@Composable
fun SfIcon(
    symbol: SfSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalGlasmioIconTint.current(),
    size: Dp = 24.dp,
    fontSize: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    mirrored: Boolean = false,
    fontFeatureSettings: String = "'ss16' 1",
    fitGlyphToBounds: Boolean = true,
    inkHeight: Dp? = null,
) = SfIcon(
    symbol.systemName, contentDescription, modifier, tint, size, fontSize, weight, mirrored && symbol.autoMirrored,
    fontFeatureSettings, fitGlyphToBounds, inkHeight,
)

@Composable
fun SfIcon(
    systemName: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalGlasmioIconTint.current(),
    size: Dp = 24.dp,
    fontSize: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    mirrored: Boolean = false,
    fontFeatureSettings: String = "'ss16' 1",
    fitGlyphToBounds: Boolean = true,
    inkHeight: Dp? = null,
) {
    val iconModifier = modifier.offset(x = -LocalOptionTrailingIconInset.current)
    val resolver = LocalGlasmioIconResolver.current
    val family = LocalGlasmioSymbolTypeface.current
    val codePoint = if (family == null) null else SfSymbolCatalog.codePointOrNull(systemName)
    if (family != null && codePoint != null && resolver === MaterialGlasmioIconResolver) {
        val glyph = String(Character.toChars(codePoint))
        val density = LocalDensity.current
        val wanted = if (fontSize.isSpecified) fontSize else with(density) { (inkHeight ?: size).toSp() }
        val inheritedWeight = LocalSfIconVariableWeight.current
        val style = TextStyle(
            color = tint, fontFamily = family, fontSize = wanted,
            fontWeight = weight ?: inheritedWeight?.let { FontWeight(it.toInt().coerceIn(1, 1000)) },
            fontFeatureSettings = fontFeatureSettings,
        )
        val fitted = if (fitGlyphToBounds && !LocalSfToolbarSymbols.current) {
            val measured = rememberTextMeasurer().measure(glyph, style).size
            val dimension = maxOf(measured.width, measured.height, 1)
            style.copy(fontSize = wanted * (with(density) { size.toPx() } / dimension).coerceAtMost(1f))
        } else style
        Box(
            iconModifier.size(size).then(
                if (contentDescription == null) Modifier else Modifier.semantics {
                    this.contentDescription = contentDescription
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            val flipped = mirrored && androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
            BasicText(glyph, modifier = if (flipped) Modifier.scale(-1f, 1f) else Modifier, style = fitted, maxLines = 1)
        }
    } else {
        val vector = resolver.resolve(systemName) ?: MaterialGlasmioIconResolver.resolve(systemName)
        val flipped = mirrored && androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
        GlasmioResolvedIcon(vector, contentDescription, iconModifier, tint, size, flipped, alignInkToStart = false)
    }
}

@Composable
fun SfLeadingCheckmark(size: Dp, weight: FontWeight, tint: Color, modifier: Modifier = Modifier) {
    if (LocalGlasmioSymbolTypeface.current == null) {
        val resolver = LocalGlasmioIconResolver.current
        val vector = resolver.resolve("checkmark") ?: MaterialGlasmioIconResolver.resolve("checkmark")
        GlasmioResolvedIcon(vector, null, modifier, tint, size, mirrored = false, alignInkToStart = true)
    } else {
        SfIcon("checkmark", null, modifier, tint, size, weight = weight)
    }
}

internal fun DrawScope.symbolInkCenterX(inkWidth: Float, alignInkToStart: Boolean): Float = when {
    !alignInkToStart -> center.x
    layoutDirection == LayoutDirection.Ltr -> inkWidth / 2f
    else -> size.width - inkWidth / 2f
}
