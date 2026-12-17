package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassButton
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.segmentedControlBackground
import io.github.lladlam.winglass.core.swipeBackExcluded
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.glass.GlassControlLens
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.desktopControlLift
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon

@Composable
fun GlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onTintColor: Color = Color.Unspecified,
) = DesktopGlasmioSwitch(checked, onCheckedChange, modifier, enabled, backdrop, onTintColor)

@Composable
fun GlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onValueChangeFinished: (() -> Unit)? = null,
) = DesktopGlasmioSlider(value, onValueChange, modifier, valueRange, enabled, backdrop, onValueChangeFinished)

/** Calibration slider with Glasmio's marked optical track, scoped to Liquid Glass. */
@Composable
fun GlasmioDiffusionSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = DesktopGlasmioSlider(
    io.github.lladlam.winglass.core.normalizeGlassDiffusion(value), onValueChange,
    modifier, enabled = enabled, diffusionStyle = true,
)

// Preserve the original WinGlass binary entry point; new callers use the full API.
@Deprecated("Use the adaptive slider with discrete and thumbContent", level = DeprecationLevel.HIDDEN)
@Composable
fun GlasmioAdaptiveSlider(
    value: Float?, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, deferSelection: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null, backdrop: Backdrop = LocalGlassBackdrop.current,
    showLabels: Boolean = false, labels: List<String> = listOf("0%", "50%", "100%"),
    captionOverride: String? = null,
) = GlasmioAdaptiveSlider(value, onValueChange, modifier, enabled, deferSelection, onValueChangeFinished,
    backdrop, showLabels, labels, captionOverride, discrete = false, thumbContent = null)

// Keep the earlier binary entry point while source callers use the full capsule API.
@Deprecated("Replaced by the volume capsule with completion callback", level = DeprecationLevel.HIDDEN)
@Composable
fun GlasmioVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = GlasmioVolumeSlider(value, onValueChange, modifier, enabled, onValueChangeFinished = null)

@Composable
fun GlasmioCard(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    GlassSurface(modifier.then(action), backdrop = backdrop, content = content)
}

@Composable
fun <T> GlasmioSegmentedControl(
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    label: @Composable (T) -> Unit,
) {
    if (options.isEmpty()) return
    GlasmioSegmentedControl(items = options.map { it to it.toString() }, selected = selected,
        onSelected = onSelected, modifier = modifier, enabled = enabled, backdrop = backdrop,
        itemContent = { item, _ -> label(item) })
}
