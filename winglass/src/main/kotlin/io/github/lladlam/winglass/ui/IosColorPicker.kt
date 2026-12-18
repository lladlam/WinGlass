// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.ui

import io.github.lladlam.winglass.core.*
import io.github.lladlam.winglass.glass.*
import io.github.lladlam.winglass.glass.render.backdrops.emptyBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.rememberCanvasBackdrop
import io.github.lladlam.winglass.icons.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Localizable labels for the color picker. */
@androidx.compose.runtime.Immutable
data class GlasmioColorPickerLabels(
    val grid: String = "Grid",
    val spectrum: String = "Spectrum",
    val sliders: String = "Sliders",
    val opacity: String = "Opacity",
)

private val ColorPickerSwatchShape = ContinuousRoundedRectangle(16.dp)

internal fun colorPickerHexLabel(color: Color): String =
    "#" + (color.toArgb() and 0x00FF_FFFF).toString(16).uppercase().padStart(6, '0')

/** The painted color alone carries no accessible name. Normalize the label to opaque RGB. */
private fun Modifier.colorPickerChoice(color: Color, isSelected: Boolean): Modifier = semantics {
    contentDescription = colorPickerHexLabel(color)
    role = Role.RadioButton
    selected = isSelected
}

private val IosColorGrid = listOf(
    listOf(0xFFFEFFFE, 0xFFEBEBEB, 0xFFD6D6D6, 0xFFC2C2C2, 0xFFADADAD, 0xFF999999, 0xFF858585, 0xFF707070, 0xFF5C5C5C, 0xFF474747, 0xFF333333, 0xFF000000),
    listOf(0xFF00374A, 0xFF011D57, 0xFF11053B, 0xFF2E063D, 0xFF3C071B, 0xFF5C0701, 0xFF5A1C00, 0xFF583300, 0xFF563D00, 0xFF666100, 0xFF4F5504, 0xFF263E0F),
    listOf(0xFF004D65, 0xFF012F7B, 0xFF1A0A52, 0xFF450D59, 0xFF551029, 0xFF831100, 0xFF7B2900, 0xFF7A4A00, 0xFF785800, 0xFF8D8602, 0xFF6F760A, 0xFF38571A),
    listOf(0xFF016E8F, 0xFF0042A9, 0xFF2C0977, 0xFF61187C, 0xFF791A3D, 0xFFB51A00, 0xFFAD3E00, 0xFFA96800, 0xFFA67B01, 0xFFC4BC00, 0xFF9BA50E, 0xFF4E7A27),
    listOf(0xFF008CB4, 0xFF0056D6, 0xFF371A94, 0xFF7A219E, 0xFF99244F, 0xFFE22400, 0xFFDA5100, 0xFFD38301, 0xFFD19D01, 0xFFF5EC00, 0xFFC3D117, 0xFF669D34),
    listOf(0xFF00A1D8, 0xFF0061FD, 0xFF4D22B2, 0xFF982ABC, 0xFFB92D5D, 0xFFFF4015, 0xFFFF6A00, 0xFFFFAB01, 0xFFFCC700, 0xFFFEFB41, 0xFFD9EC37, 0xFF76BB40),
    listOf(0xFF01C7FC, 0xFF3A87FD, 0xFF5E30EB, 0xFFBE38F3, 0xFFE63B7A, 0xFFFE6250, 0xFFFE8648, 0xFFFEB43F, 0xFFFECB3E, 0xFFFFF76B, 0xFFE4EF65, 0xFF96D35F),
    listOf(0xFF52D6FC, 0xFF74A7FF, 0xFF864FFD, 0xFFD357FE, 0xFFEE719E, 0xFFFF8C82, 0xFFFEA57D, 0xFFFEC777, 0xFFFED977, 0xFFFFF994, 0xFFEAF28F, 0xFFB1DD8B),
    listOf(0xFF93E3FC, 0xFFA7C6FF, 0xFFB18CFE, 0xFFE292FE, 0xFFF4A4C0, 0xFFFFB5AF, 0xFFFFC5AB, 0xFFFED9A8, 0xFFFDE4A8, 0xFFFFFBB9, 0xFFF1F7B7, 0xFFCDE8B5),
    listOf(0xFFCBF0FF, 0xFFD2E2FE, 0xFFD8C9FE, 0xFFEFCafe, 0xFFF9D3E0, 0xFFFFDAD8, 0xFFFFE2D6, 0xFFFEecd4, 0xFFFEF1D5, 0xFFFDFBDD, 0xFFF6FADB, 0xFFDEEED4),
).map { row -> row.map(::Color) }

/** Figma nodes 3147:15989 and 3147:15999. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlasmioColorPicker(
    visible: Boolean,
    selectedColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit,
    title: String,
    labels: GlasmioColorPickerLabels = GlasmioColorPickerLabels(),
) {
    var mode by remember { mutableIntStateOf(0) }
    var opacity by remember { mutableFloatStateOf(selectedColor.alpha) }
    var color by remember { mutableStateOf(selectedColor) }
    val scrollState = rememberScrollState()
    val modeFocus = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) {
            mode = 0
            color = selectedColor
            opacity = selectedColor.alpha
            scrollState.scrollTo(0)
        }
    }

    val quickColors = listOf(0xFF34C759, 0xFFFFCC00, 0xFFFF8D28, 0xFFFF383C, 0xFFCB30E0, 0xFF0088FF, 0xFF6155F5, 0xFFFF2D55, 0xFFAC7F5E).map(::Color)

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        fitContent = true,
        visible = visible,
        title = title,
        topBar = {
            val appearance = LocalGlassAppearance.current
            val protectTitle = LocalGlassColors.current.isDark && appearance.usesBackdrop && !appearance.reduceTransparency
            CompositionLocalProvider(LocalDesktopToolbarTitleVeil provides protectTitle) {
                GlasmioSheetTopToolbar(
                    title = title,
                    navigation = {
                        GlasmioSheetToolbarButton(onClick = onDismiss) { SfIcon("xmark", "Close") }
                    },
                )
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(LocalGlasmioSheetContentPadding.current)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            GlasmioSegmentedControl(
                options = listOf(0, 1, 2),
                selected = mode,
                onSelected = { next ->
                    // Removing a focused RGB thumb otherwise hands Escape back to the page.
                    // Move focus to the persistent mode group before replacing its content.
                    if (mode == 2 && next != mode) modeFocus.requestFocus()
                    mode = next
                },
                modifier = Modifier.fillMaxWidth().focusRequester(modeFocus),
            ) { Text(listOf(labels.grid, labels.spectrum, labels.sliders)[it]) }
            Spacer(Modifier.height(16.dp))
            // Keep fit-content sheet geometry stable across picker modes.
            Box(Modifier.fillMaxWidth().height(296.dp)) {
                when (mode) {
                    0 -> Column(Modifier.fillMaxSize().clip(ColorPickerSwatchShape)) {
                        IosColorGrid.forEach { row ->
                            Row(Modifier.fillMaxWidth().weight(1f)) {
                                row.forEach { swatch ->
                                    val chosen = swatch.toArgb() == color.copy(alpha = 1f).toArgb()
                                    Box(
                                        Modifier.weight(1f).fillMaxSize().background(swatch)
                                            .colorPickerChoice(swatch, chosen).clickable {
                                            color = swatch.copy(alpha = opacity)
                                            onColorSelected(color)
                                        },
                                    ) {
                                        if (chosen) {
                                            Box(Modifier.fillMaxSize().border(3.dp, Color.White))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> SpectrumPicker(color) { next ->
                        color = next.copy(alpha = opacity)
                        onColorSelected(color)
                    }
                    else -> SliderPicker(color) { channel, next ->
                        // Read the current picker value at input time. An adjacent row can
                        // update its channel before this callback has been recomposed.
                        color = channel.replace(color, next)
                        onColorSelected(color)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                labels.opacity.uppercase(),
                style = IosTypography.caption,
                color = LocalGlassColors.current.secondaryContent,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IosOpacitySlider(
                    value = opacity,
                    color = color.copy(alpha = 1f),
                    label = labels.opacity,
                    onValueChange = { next ->
                        opacity = next
                        color = color.copy(alpha = next)
                        onColorSelected(color)
                    },
                    modifier = Modifier.weight(1f),
                )
                val percentageStyle = IosTypography.headline.copy(fontFeatureSettings = "'tnum' 1")
                val textMeasurer = rememberTextMeasurer()
                val percentageWidth = with(LocalDensity.current) {
                    textMeasurer.measure("100%", style = percentageStyle, maxLines = 1).size.width.toDp() + 28.dp
                }
                Box(
                    Modifier
                        .width(maxOf(72.dp, percentageWidth))
                        .background(LocalGlassColors.current.elevatedBackground, CircleShape)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${(opacity * 100).roundToInt()}%", style = percentageStyle, maxLines = 1)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(LocalGlassColors.current.separator))
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(30.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier.size(75.dp).clip(ColorPickerSwatchShape).drawWithCache {
                        val upperLeft = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(0f, size.height)
                            close()
                        }
                        onDrawBehind {
                            drawRect(Color.White)
                            drawPath(upperLeft, Color.Black)
                            drawRect(color.copy(alpha = opacity))
                        }
                    },
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    quickColors.chunked(5).forEach { swatches ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            swatches.forEach { swatch ->
                                ColorDot(swatch, color, opacity) { next ->
                                    color = next
                                    onColorSelected(next)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IosOpacitySlider(
    value: Float,
    color: Color,
    label: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = LocalGlassAppearance.current
    val accent = LocalGlassColors.current.accent
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val density = LocalDensity.current
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val cursor = remember { OpacitySliderCursor(value) }
    SideEffect { cursor.sync(value) }
    val currentChange by rememberUpdatedState(onValueChange)
    val update: (Float) -> Boolean = { next ->
        if (cursor.update(next)) {
            currentChange(cursor.value)
            true
        } else false
    }
    val currentUpdate by rememberUpdatedState(update)
    val scope = rememberCoroutineScope()
    val animation = remember(scope, appearance.usesRefraction) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = value,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.55f,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> },
            lensStyle = NativeControlLensStyle.SliderThumb,
        )
    }
    val lifted = appearance.usesRefraction && animation.pressProgress > 0f
    val gradient = remember(color, ltr) {
        val stops = listOf(color.copy(alpha = 0f), color)
        Brush.horizontalGradient(if (ltr) stops else stops.asReversed())
    }
    BoxWithConstraints(
        modifier.swipeBackExcluded()
            .height(34.dp)
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val next = cursor.target(ltr, event.key) ?: return@onKeyEvent false
                update(next)
                true
            }
            .focusable()
            .progressSemantics(value)
            .semantics {
                contentDescription = label
                setProgress(action = update)
            },
    ) {
        val width = constraints.maxWidth
        val knob = with(density) { 34.dp.roundToPx() }.coerceAtMost(width)
        val travel = width - knob
        // Replay only the local track and the existing sheet plate inside the lifted lens.
        // Alpha changes move the thumb and update the swatch without rebuilding this RGB gradient.
        val paint: DrawScope.() -> Unit = remember(gradient) {
            {
                val cell = size.height / 3f
                if (cell > 0f) {
                    val columns = ceil(size.width / cell).toInt()
                    val cellSize = Size(cell, cell)
                    for (row in 0 until 3) for (column in 0 until columns) {
                        drawRect(if ((row + column) % 2 == 0) Color.White else Color.Black,
                            topLeft = Offset(column * cell, row * cell), size = cellSize)
                    }
                    drawRect(gradient)
                }
            }
        }
        val scene = LocalGlassBackdrop.current
        val sheet = LocalDesktopSheetLens.current?.takeIf { it.base === scene && appearance.usesRefraction }
        val fallback = rememberCanvasBackdrop(LocalGlassColors.current.groupedBackground)
        val plate = if (appearance.usesRefraction) {
            rememberDesktopControlLensPlate(sheet ?: if (scene === emptyBackdrop()) fallback else scene, CircleShape, paint)
        } else null
        Box(Modifier.fillMaxSize().then(plate?.anchor ?: Modifier)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).drawBehind(paint))
            if (focused) Box(Modifier.fillMaxSize().border(1.dp, accent, CircleShape))
            val thumb = Modifier.align(Alignment.CenterStart)
                .offset { IntOffset((travel * value).roundToInt(), 0) }
                .size(with(density) { knob.toDp() })
            if (lifted && plate != null) {
                // Pass the already-located plate as the first-frame source. Waiting for
                // a mounted lens to discover it through a modifier local can leave a
                // repeated hold on the sheet's opaque fallback.
                DisposableEffect(sheet) {
                    val detach = sheet?.attach()
                    onDispose { detach?.invoke() }
                }
                GlassControlLens(
                    NativeControlLensStyle.SliderThumb, animation.pressProgress,
                    thumb.desktopControlLensGeometry(NativeControlLensStyle.SliderThumb, { animation.pressProgress }),
                    backdrop = plate.backdrop,
                    restingColor = Color.White,
                ) {}
            } else Box(thumb.shadow(2.dp, CircleShape).background(Color.White, CircleShape))
        }
        Box(Modifier.fillMaxSize().pointerInput(width, knob, ltr, animation, appearance.usesRefraction) {
            fun logicalX(x: Float) = if (ltr) x else width - x
            fun submit(x: Float) { if (travel > 0) currentUpdate(sliderTrackFraction(x, width, knob)) }
            awaitEachGesture {
                val down = awaitFirstDown()
                if (travel <= 0) return@awaitEachGesture
                focus.requestFocus()
                val center = travel * cursor.value + knob / 2f
                val grab = logicalX(down.position.x) - center
                val startsOnThumb = abs(grab) <= knob / 2f
                if (appearance.usesRefraction && startsOnThumb) animation.press()
                var dragging = false
                try {
                    awaitHorizontalControlGesture(
                        down,
                        onTap = { up -> if (!startsOnThumb) submit(logicalX(up.position.x)) },
                        onDrag = { _, position, _ ->
                            if (!dragging) {
                                dragging = true
                                if (appearance.usesRefraction && !startsOnThumb) animation.press()
                            }
                            submit(logicalX(position.x) - if (startsOnThumb) grab else 0f)
                        },
                    )
                } finally {
                    if (appearance.usesRefraction && (startsOnThumb || dragging)) animation.release()
                }
            }
        })
    }
}

/** Keep input events cumulative even when the parent hasn't recomposed yet. */
internal class OpacitySliderCursor(initial: Float) {
    var value = initial
        private set

    fun sync(value: Float) { this.value = value }
    fun target(ltr: Boolean, key: Key): Float? = sliderKeyboardFraction(value, ltr, key)
    fun update(requested: Float): Boolean {
        if (!requested.isFinite()) return false
        val next = requested.coerceIn(0f, 1f)
        if (next == value) return false
        value = next
        return true
    }
}

@Composable
private fun ColorDot(
    swatch: Color,
    selectedColor: Color,
    opacity: Float,
    onSelected: (Color) -> Unit,
) {
    val selected = swatch.toArgb() == selectedColor.copy(alpha = 1f).toArgb()
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(swatch).colorPickerChoice(swatch, selected).clickable {
            onSelected(swatch.copy(alpha = opacity))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(22.dp).border(2.dp, Color.White, CircleShape))
    }
}

@Composable
private fun SpectrumPicker(selectedColor: Color, onColor: (Color) -> Unit) {
    val spectrum = listOf(0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00, 0xFF34C759, 0xFF00C7BE, 0xFF0088FF, 0xFF5856D6, 0xFFAF52DE, 0xFFFF2D55).map(::Color)
    Row(Modifier.fillMaxSize().clip(ColorPickerSwatchShape)) {
        spectrum.forEach { swatch ->
            val chosen = swatch.toArgb() == selectedColor.copy(alpha = 1f).toArgb()
            Box(Modifier.weight(1f).fillMaxSize().background(swatch)
                .colorPickerChoice(swatch, chosen).clickable { onColor(swatch) })
        }
    }
}

internal enum class ColorPickerChannel(val symbol: String, val labelKey: String) {
    Red("R", "colorRed"), Green("G", "colorGreen"), Blue("B", "colorBlue");

    fun read(color: Color): Float = when (this) {
        Red -> color.red
        Green -> color.green
        Blue -> color.blue
    }

    fun replace(color: Color, value: Float): Color = when (this) {
        Red -> color.copy(red = value)
        Green -> color.copy(green = value)
        Blue -> color.copy(blue = value)
    }
}

@Composable
private fun SliderPicker(color: Color, onChannelChange: (ColorPickerChannel, Float) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        ColorPickerChannel.entries.forEach { channel ->
            val label = glasmioString(channel.labelKey)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(channel.symbol, style = IosTypography.headline, modifier = Modifier.width(24.dp))
                DesktopGlasmioSlider(
                    value = channel.read(color),
                    onValueChange = { onChannelChange(channel, it) },
                    modifier = Modifier.weight(1f).semantics { contentDescription = label },
                    unitKeyboardFocus = true,
                )
            }
        }
    }
}
