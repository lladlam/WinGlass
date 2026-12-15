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
import io.github.lladlam.winglass.GlassButtonSize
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

enum class GlasmioButtonSize { Small, Medium, Large }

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
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val coreSize = when (size) {
        GlasmioButtonSize.Small -> GlassButtonSize.Small
        GlasmioButtonSize.Large -> GlassButtonSize.Large
        else -> GlassButtonSize.Medium
    }
    val dimensions = if (size == null) modifier.heightIn(min = GlasmioTheme.dimensions.controlHeight) else modifier
    val fill = if (destructive) colors.destructive else colors.accent
    if (!destructive && emphasis == GlassEmphasis.Regular) {
        val source = if (sampleBackdrop) backdrop else io.github.lladlam.winglass.glass.render.backdrops.emptyBackdrop()
        io.github.lladlam.winglass.glass.GlasmioBackdropProvider(source) {
            GlassButton(onClick, dimensions, enabled, coreSize, content)
        }
    } else {
        val tint = if (emphasis == GlassEmphasis.Prominent) fill.copy(alpha = .82f) else Color.Unspecified
        GlassSurface(
            modifier = dimensions.clickable(enabled, role = Role.Button, onClick = onClick),
            backdrop = backdrop, cornerRadius = 1000.dp, shape = ConvexCapsule, tint = tint,
            sampleBackdrop = sampleBackdrop,
        ) {
            Row(
                Modifier.align(Alignment.Center).heightIn(min = coreSize.height.dp).padding(horizontal = coreSize.horizontalPadding.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val text = if (emphasis == GlassEmphasis.Prominent) Color.White else fill
                ProvideTextStyle(IosTypography.headline.copy(color = text.copy(alpha = if (enabled) 1f else .4f)), content = { content() })
            }
        }
    }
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
) {
    val colors = LocalGlassColors.current
    GlassSurface(
        modifier = modifier.size(GlasmioTheme.dimensions.iconButtonSize).clickable(enabled, role = Role.Button, onClick = onClick),
        backdrop = backdrop, cornerRadius = 1000.dp, shape = ConvexCapsule,
        tint = if (emphasis == GlassEmphasis.Prominent) colors.prominentContainer else Color.Unspecified,
    ) {
        val color = if (emphasis == GlassEmphasis.Prominent) Color.White else colors.content
        SfIcon(systemName, contentDescription, Modifier.align(Alignment.Center), color.copy(alpha = if (enabled) 1f else .4f), 20.dp)
    }
}

@Composable
fun GlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onTintColor: Color = Color.Unspecified,
) {
    val colors = LocalGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val lift = desktopControlLift(interaction)
    val offset by animateDpAsState(if (checked) 24.dp else 3.dp, spring(dampingRatio = .8f, stiffness = 500f))
    val track = if (checked) {
        if (onTintColor != Color.Unspecified) onTintColor else Color(0xFF2CBF62)
    } else colors.segmentedControlBackground
    Box(
        modifier.size(51.dp, 31.dp)
            .toggleable(checked, interactionSource = interaction, indication = null,
                enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .alpha(if (enabled) 1f else .45f).background(track, ConvexCapsule),
        contentAlignment = Alignment.CenterStart,
    ) {
        GlassControlLens(NativeControlLensStyle.SwitchThumb, lift,
            Modifier.offset(x = offset).size(24.dp, 25.dp), backdrop, Color.White) {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    require(value.isFinite() && valueRange.start.isFinite() && valueRange.endInclusive.isFinite())
    require(valueRange.start < valueRange.endInclusive)
    val colors = LocalGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val lift = desktopControlLift(interaction)
    Slider(
        value.coerceIn(valueRange), onValueChange, modifier.swipeBackExcluded(), enabled = enabled,
        valueRange = valueRange, onValueChangeFinished = onValueChangeFinished,
        interactionSource = interaction,
        colors = SliderDefaults.colors(activeTrackColor = colors.accent, inactiveTrackColor = colors.segmentedControlBackground),
        thumb = {
            GlassControlLens(NativeControlLensStyle.SliderThumb, lift,
                Modifier.size(29.dp, 23.dp).alpha(if (enabled) 1f else .45f),
                backdrop, colors.elevatedBackground) {}
        },
    )
}

@Composable
fun GlasmioAdaptiveSlider(
    value: Float?,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    deferSelection: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    showLabels: Boolean = false,
    labels: List<String> = listOf("0%", "50%", "100%"),
    captionOverride: String? = null,
) {
    var draft by androidx.compose.runtime.remember(value) { androidx.compose.runtime.mutableStateOf(value ?: .5f) }
    Column(modifier) {
        GlasmioSlider(
            draft,
            onValueChange = { next -> draft = next; if (!deferSelection) onValueChange(next) },
            enabled = enabled, backdrop = backdrop,
            onValueChangeFinished = {
                if (deferSelection) onValueChange(draft)
                onValueChangeFinished?.invoke()
            },
        )
        if (showLabels) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEach { Text(it, style = IosTypography.caption) }
            }
        }
        captionOverride?.let { Text(it, style = IosTypography.footnote) }
    }
}

@Composable
fun GlasmioVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SfIcon("speaker", null, size = 16.dp)
        GlasmioSlider(value, onValueChange, Modifier.weight(1f), enabled = enabled)
        SfIcon("speaker.wave.3", null, size = 19.dp)
    }
}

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
    Row(
        modifier.selectableGroup().clip(ConvexCapsule).background(LocalGlassColors.current.segmentedControlBackground)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val chosen = option == selected
            val interaction = remember(option) { MutableInteractionSource() }
            val lift = desktopControlLift(interaction)
            val item = Modifier.weight(1f).heightIn(min = 33.dp)
                .clip(ConvexCapsule).selectable(chosen, interactionSource = interaction, indication = null,
                    enabled = enabled, role = Role.Tab) { onSelected(option) }
            if (chosen) {
                GlassControlLens(NativeControlLensStyle.SegmentedIndicator, lift, item, backdrop,
                    LocalGlassColors.current.elevatedBackground.copy(alpha = .22f)) { Box(Modifier.align(Alignment.Center).padding(horizontal = 10.dp)) { label(option) } }
            } else Box(item.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { label(option) }
        }
    }
}
