package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.preference.GlasmioEditTextPreference
import io.github.lladlam.winglass.preference.GlasmioListPreference
import io.github.lladlam.winglass.preference.GlasmioSwitchPreference
import io.github.lladlam.winglass.ui.GlasmioAdaptiveAudioGlyph
import io.github.lladlam.winglass.ui.GlasmioAdaptiveSlider
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioButtonSize
import io.github.lladlam.winglass.ui.GlasmioCard
import io.github.lladlam.winglass.ui.GlasmioCardTitle
import io.github.lladlam.winglass.ui.GlasmioColorPicker
import io.github.lladlam.winglass.ui.GlasmioGroupedList
import io.github.lladlam.winglass.ui.GlasmioListRow
import io.github.lladlam.winglass.ui.GlasmioSegmentedControl
import io.github.lladlam.winglass.ui.GlasmioSlider
import io.github.lladlam.winglass.ui.GlasmioStepper
import io.github.lladlam.winglass.ui.GlasmioSwitch
import io.github.lladlam.winglass.ui.GlasmioTextField
import io.github.lladlam.winglass.ui.GlasmioVolumeSlider
import java.io.File

private val NoiseLabels = listOf("More Noise", "Default", "Less Noise")
private val VolumeLabels = listOf("Muted", "Low", "Medium", "High")

// Disabled by default; physical desktop regression records the real catalog callbacks.
private val traceAdaptiveCatalog = java.lang.Boolean.getBoolean("winglass.sample.traceAdaptive")
private fun adaptiveCatalogTrace(event: String) {
    if (traceAdaptiveCatalog) println("ADAPTIVE_CATALOG $event")
}

/** ControlsDemo from Glasmio c0c1950 (Apache-2.0), hosted in the desktop sample's page scroller. */
@Composable
internal fun GlasmioControlsDemo() {
    var enabled by rememberSaveable { mutableStateOf(true) }
    var checked by rememberSaveable { mutableStateOf(true) }
    var value by rememberSaveable { mutableFloatStateOf(.45f) }
    var step by rememberSaveable { mutableIntStateOf(3) }
    var text by rememberSaveable { mutableStateOf("") }
    var segment by rememberSaveable { mutableIntStateOf(0) }
    var iconSegment by rememberSaveable { mutableIntStateOf(1) }
    var adaptivePosition by rememberSaveable { mutableFloatStateOf(.5f) }
    var adaptiveMode by rememberSaveable { mutableIntStateOf(ListeningMode.Adaptive.ordinal) }
    var groupedAdaptivePosition by rememberSaveable { mutableFloatStateOf(.4f) }
    var colorArgb by rememberSaveable { mutableIntStateOf(0xFF0088FF.toInt()) }
    var colorPicker by rememberSaveable { mutableStateOf(false) }
    var preferenceChecked by rememberSaveable { mutableStateOf(false) }
    var preferenceName by rememberSaveable { mutableStateOf("Glasmio") }
    var preferenceChoice by rememberSaveable { mutableStateOf("System") }
    val color = Color(colorArgb)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        GlasmioGroupedList {
            GlasmioListRow("Enabled", showTopSeparator = false, trailing = { GlasmioSwitch(enabled, { enabled = it }) })
            GlasmioListRow("Switch", trailing = { GlasmioSwitch(checked, { checked = it }, enabled = enabled) })
            GlasmioListRow("Stepper", trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$step", style = IosTypography.body, color = LocalGlassColors.current.secondaryContent)
                    GlasmioStepper(step, { step = it }, range = 0..10, enabled = enabled)
                }
            })
            GlasmioTextField(text, { text = it }, placeholder = "Text Field", enabled = enabled)
        }
        Column {
            GlasmioCardTitle("Slider")
            GlasmioCard(Modifier.fillMaxWidth()) {
                GlasmioListRow(
                    title = "${(value * 100).toInt()}%", enabled = enabled, showTopSeparator = false,
                    adjustment = { GlasmioSlider(value, { value = it }, Modifier.fillMaxWidth(), enabled = enabled) },
                )
            }
        }
        ControlsSection("Volume Slider") {
            GlasmioVolumeSlider(value, { value = it }, Modifier.fillMaxWidth(), enabled = enabled)
        }
        ControlsSection("Adaptive Slider") {
            GlasmioAdaptiveSlider(
                adaptivePosition, { adaptivePosition = it }, Modifier.fillMaxWidth(),
                enabled = enabled, showLabels = true, labels = NoiseLabels,
            )
        }
        ControlsSection("Segmented Control") {
            val days = listOf("Day", "Week", "Month")
            GlasmioSegmentedControl(days.indices.toList(), segment, { segment = it }, Modifier.fillMaxWidth()) {
                Text(days[it])
            }
        }
        ControlsSection("Icon Segmented Control") {
            GlasmioSegmentedControl(
                VolumeLabels.indices.toList(), iconSegment, { iconSegment = it }, Modifier.fillMaxWidth(), enabled = enabled,
            ) { index ->
                Box(Modifier.heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
                    DesktopVolumeGlyph(index, VolumeLabels[index])
                }
            }
        }
        ControlsSection("Adaptive Segmented Control") {
            val selected = ListeningMode.entries[adaptiveMode]
            DesktopListeningModes(
                selected = selected, value = groupedAdaptivePosition, enabled = enabled,
                onSelected = { next ->
                    if (next == ListeningMode.Adaptive && selected != next) groupedAdaptivePosition = .5f
                    adaptiveMode = next.ordinal
                    adaptiveCatalogTrace("mode ${next.name}")
                },
                onValueChange = { groupedAdaptivePosition = it; adaptiveCatalogTrace("value $it") },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GlasmioButton(onClick = { colorPicker = true }, enabled = enabled, size = GlasmioButtonSize.Medium) { Text("Color Picker") }
            Box(Modifier.size(34.dp).background(color, ConvexCapsule))
        }
        // Preserve natural button width, alignment and focus order when the desktop window narrows.
        // Unlike a horizontal scroll row, reflow keeps every sample reachable by ordinary scrolling.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlasmioButton(onClick = {}, enabled = enabled, emphasis = GlassEmphasis.Prominent, size = GlasmioButtonSize.Large) { Text("Continue") }
            GlasmioButton(onClick = {}, enabled = false, size = GlasmioButtonSize.Large) { Text("Disabled") }
        }
        ControlsSection("Buttons", spacing = 12.dp) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                GlasmioButtonSize.entries.forEach { size ->
                    GlasmioButton(onClick = {}, size = size, enabled = enabled) { Text(size.name) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlasmioButton(onClick = {}, size = GlasmioButtonSize.Large, destructive = true, enabled = enabled) { Text("Delete") }
                GlasmioButton(onClick = {}, size = GlasmioButtonSize.Large, emphasis = GlassEmphasis.Prominent, destructive = true, enabled = enabled) { Text("Delete") }
            }
        }
        Column {
            GlasmioCardTitle("Preference Rows")
            GlasmioGroupedList {
                GlasmioSwitchPreference(
                    title = { Text("Switch Preference") }, switchContentDescription = "Switch Preference",
                    checked = preferenceChecked, onCheckedChange = { preferenceChecked = it },
                    isEnabled = enabled, showTopSeparator = false,
                )
                GlasmioEditTextPreference(
                    title = { Text("Name") }, value = preferenceName,
                    onValueChange = { preferenceName = it }, isEnabled = enabled,
                )
                GlasmioListPreference(
                    title = { Text("Appearance Choice") }, selectedValue = preferenceChoice,
                    values = listOf("System", "Light", "Dark"), valueText = { it },
                    onValueSelected = { preferenceChoice = it }, isEnabled = enabled,
                )
                GlasmioSwitchPreference(
                    title = { Text("Disabled Preference") }, switchContentDescription = "Disabled Preference",
                    checked = true, onCheckedChange = {}, isEnabled = false,
                )
            }
        }
    }
    GlasmioColorPicker(colorPicker, color, { colorArgb = it.toArgb() }, { colorPicker = false }, "Colors")
}

@Composable
private fun ControlsSection(title: String, spacing: Dp = 8.dp, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        GlasmioCardTitle(title)
        content()
    }
}

private enum class ListeningMode(val label: String, val symbol: String, val assetName: String) {
    Off("Off", "speaker.slash.fill", "glasmio_listening_off.png"),
    Transparency("Transparency", "speaker.wave.1.fill", "glasmio_listening_transparency.png"),
    Adaptive("Adaptive", "waveform", "glasmio_adaptive_audio.png"),
    NoiseCancellation("Noise Cancellation", "speaker.wave.3.fill", "glasmio_listening_anc.png"),
}

/** Uses the same renderer and stationary gesture plane in both listening modes. */
@Composable
private fun DesktopListeningModes(
    selected: ListeningMode,
    value: Float,
    enabled: Boolean,
    onSelected: (ListeningMode) -> Unit,
    onValueChange: (Float) -> Unit,
) {
    GlasmioSegmentedControl(
        items = ListeningMode.entries.map { it to it.label },
        selected = selected, onSelected = onSelected,
        adaptiveItem = ListeningMode.Adaptive, adaptiveValue = value, onAdaptiveValueChange = onValueChange,
        onAdaptiveValueChangeFinished = { adaptiveCatalogTrace("finished") },
        modifier = Modifier.fillMaxWidth(), enabled = enabled,
        hiddenItems = if (selected == ListeningMode.Adaptive) setOf(ListeningMode.Off) else emptySet(),
        showLabels = true, adaptiveLabels = NoiseLabels,
        itemContent = { mode, _ -> ListeningModeIcon(mode) },
        thumbContent = { ListeningModeIcon(ListeningMode.Adaptive) },
    )
}

@Composable
private fun ListeningModeIcon(mode: ListeningMode) {
    // No Apple-derived artwork is distributed by the sample. For authorized art,
    // provide these filenames in a local directory with -Dwinglass.controls.iconDir=/path/to/art.
    val bitmap = remember(mode) { loadLocalListeningIcon(mode.assetName) }
    if (bitmap != null) Image(bitmap, contentDescription = mode.label, modifier = Modifier.size(30.dp))
    else when (mode) {
        ListeningMode.Off -> DesktopVolumeGlyph(0, mode.label)
        ListeningMode.Transparency -> DesktopVolumeGlyph(1, mode.label)
        ListeningMode.NoiseCancellation -> DesktopVolumeGlyph(3, mode.label)
        ListeningMode.Adaptive -> GlasmioAdaptiveAudioGlyph(description = mode.label)
    }
}

@Composable
private fun DesktopVolumeGlyph(level: Int, label: String) {
    val tint = LocalGlassColors.current.content
    Canvas(Modifier.size(25.dp).semantics { contentDescription = label }) {
        val w = size.width
        val h = size.height
        val speaker = Path().apply {
            moveTo(.12f * w, .40f * h)
            lineTo(.27f * w, .40f * h)
            lineTo(.48f * w, .23f * h)
            lineTo(.48f * w, .77f * h)
            lineTo(.27f * w, .60f * h)
            lineTo(.12f * w, .60f * h)
            close()
        }
        drawPath(speaker, tint)
        val pen = .055f * w
        if (level == 0) {
            drawLine(tint, Offset(.61f * w, .40f * h), Offset(.83f * w, .60f * h), pen, StrokeCap.Round)
            drawLine(tint, Offset(.83f * w, .40f * h), Offset(.61f * w, .60f * h), pen, StrokeCap.Round)
        } else {
            repeat(level) { index ->
                val rx = (.16f + .11f * index) * w
                val ry = (.16f + .11f * index) * h
                drawArc(tint, -48f, 96f, false, Offset(.49f * w - rx, .5f * h - ry),
                    Size(2f * rx, 2f * ry), style = Stroke(pen, cap = StrokeCap.Round))
            }
        }
    }
}

private fun loadLocalListeningIcon(name: String): ImageBitmap? = runCatching {
    val dir = System.getProperty("winglass.controls.iconDir") ?: return null
    val candidate = File(dir, name).takeIf { it.isFile && it.length() in 1..1_000_000 } ?: return null
    candidate.inputStream().buffered().use { loadImageBitmap(it) }
}.getOrNull()
