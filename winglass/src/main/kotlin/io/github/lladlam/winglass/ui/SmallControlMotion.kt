// Ported from Glasmio (c0c1950), copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.lladlam.winglass.core.DefaultGlassDiffusion
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.core.normalizeGlassDiffusion
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.swipeBackExcluded
import io.github.lladlam.winglass.glass.*
import io.github.lladlam.winglass.glass.render.Backdrop
import kotlin.math.roundToInt

/** Resize the rendered lens while retaining its resting layout and input bounds. */
internal fun Modifier.desktopControlLensGeometry(
    style: NativeControlLensStyle,
    horizontalProgress: () -> Float,
    verticalProgress: () -> Float = horizontalProgress,
): Modifier = layout { measurable, constraints ->
    val restingWidth = constraints.maxWidth
    val restingHeight = constraints.maxHeight
    val horizontal = horizontalProgress()
    val vertical = verticalProgress()
    val width = when (style) {
        NativeControlLensStyle.SwitchThumb -> restingWidth * (1f + (58f / 37f - 1f) * horizontal)
        NativeControlLensStyle.SliderThumb -> restingWidth * (1f + .55f * horizontal)
        NativeControlLensStyle.SegmentedIndicator -> restingWidth + 24.dp.toPx() * horizontal
        NativeControlLensStyle.TabBarIndicator -> restingWidth + 16.dp.toPx() * horizontal
    }.roundToInt().coerceAtLeast(1)
    val height = when (style) {
        NativeControlLensStyle.SwitchThumb -> restingHeight * (1f + (38.333333f / 24f - 1f) * vertical)
        NativeControlLensStyle.SliderThumb -> restingHeight * (1f + .55f * vertical)
        NativeControlLensStyle.SegmentedIndicator,
        NativeControlLensStyle.TabBarIndicator -> restingHeight + 16.dp.toPx() * vertical
    }.roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(restingWidth, restingHeight) {
        placeable.place((restingWidth - width) / 2, (restingHeight - height) / 2)
    }
}

@Composable
internal fun DesktopGlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onTintColor: Color = Color.Unspecified,
) {
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val rowContentAlpha = LocalOptionRowContentAlpha.current
    val onColor = if (onTintColor == Color.Unspecified) {
        if (colors.isDark) Color(0xFF30D158) else Color(0xFF34C759)
    } else onTintColor
    val track = if (colors.isDark) Color(0xFF59595E) else Color(0xFFC5C5C7)
    val density = LocalDensity.current
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val travelPx = with(density) { 22.dp.toPx() }
    val scope = rememberCoroutineScope()
    val currentEnabled by rememberUpdatedState(enabled)
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val animation = remember(scope, travelPx, ltr) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {},
            onDragStopped = {
                if (!currentEnabled) return@DampedDragAnimation
                fraction = switchReleaseTarget(fraction, didDrag, currentChecked)
                didDrag = false
                updateValue(fraction)
                currentOnCheckedChange(fraction == 1f)
            },
            onDrag = { _, dragAmount ->
                if (!currentEnabled) return@DampedDragAnimation
                didDrag = didDrag || dragAmount.x != 0f
                val delta = dragAmount.x / travelPx
                fraction = if (ltr) (fraction + delta).coerceIn(0f, 1f)
                else (fraction - delta).coerceIn(0f, 1f)
                updateValue(fraction)
            },
            consumeGestures = true,
            horizontalDragOnly = true,
            onDragCancelled = {
                didDrag = false
                fraction = if (currentChecked) 1f else 0f
                updateValue(fraction)
            },
            lensStyle = NativeControlLensStyle.SwitchThumb,
        )
    }
    LaunchedEffect(checked, enabled, animation) {
        didDrag = false
        val target = if (checked) 1f else 0f
        if (target != fraction || target != animation.targetValue) {
            fraction = target
            // Restored preferences and parent-row changes are not thumb presses.
            animation.animateToValue(target, animatePress = false)
        }
    }

    val isLifted by remember(animation) { derivedStateOf { animation.pressProgress > 0.0001f } }
    Box(
        modifier = Modifier.offset(x = if (LocalOptionTrailing.current) 2.dp else 0.dp).then(modifier)
            .swipeBackExcluded(enabled)
            .alpha(if (enabled || rowContentAlpha < 1f) 1f else 0.5f)
            .size(width = 63.dp, height = 28.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                if (!enabled) disabled()
                onClick {
                    if (currentEnabled) currentOnCheckedChange(!currentChecked)
                    currentEnabled
                }
            }
            .onKeyEvent { event ->
                if (!currentEnabled || event.type != KeyEventType.KeyDown ||
                    (event.key != Key.Spacebar && event.key != Key.Enter)) return@onKeyEvent false
                currentOnCheckedChange(!currentChecked)
                true
            }
            .focusable(enabled)
            .then(if (enabled) animation.modifier else Modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .drawWithCache {
                    val outline = ConvexCapsule.createOutline(size, layoutDirection, this)
                    onDrawBehind { drawOutline(outline, colorLerp(track, onColor, animation.value)) }
                }
                .size(width = 63.dp, height = 28.dp),
        )
        val thumb = Modifier.align(Alignment.CenterStart)
            .graphicsLayer {
                val padding = 2.dp.toPx()
                translationX = (padding + travelPx * animation.value) * (if (ltr) 1 else -1)
                val velocity = animation.velocity / 50f
                val stretch = switchThumbStretch(velocity)
                scaleX = stretch.x
                scaleY = stretch.y
            }
            .size(37.dp, 24.dp)
        if (appearance.usesRefraction && isLifted) {
            GlassControlLens(NativeControlLensStyle.SwitchThumb, animation.pressProgress,
                thumb.desktopControlLensGeometry(NativeControlLensStyle.SwitchThumb, { animation.pressProgress }), backdrop, Color.White) {}
        } else Box(thumb.background(Color.White, ConvexCapsule))
    }
}

/**
 * iOS 27 liquid slider with immediate local drag feedback.
 * The caller owns [value]; use local preview state when persisting changes asynchronously.
 */
@Composable
internal fun DesktopGlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onValueChangeFinished: (() -> Unit)? = null,
    diffusionStyle: Boolean = false,
    unitKeyboardFocus: Boolean = false,
) {
    require(!unitKeyboardFocus || valueRange == (0f..1f))
    require(value.isFinite()) { "Slider value must be finite." }
    require(valueRange.start.isFinite() && valueRange.endInclusive.isFinite() &&
        valueRange.start < valueRange.endInclusive &&
        (valueRange.endInclusive - valueRange.start).isFinite()) {
        "Slider range must have finite, increasing bounds and a finite span."
    }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val light = !colors.isDark
    val accent = colors.accent
    val track = (if (light) {
        Color(0xFF787878).copy(alpha = 0.20f)
    } else {
        Color(0xFF787880).copy(alpha = 0.36f)
    }).let {
        if (appearance.reduceTransparency) it.compositeOver(colors.elevatedBackground) else it
    }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentValue by rememberUpdatedState(value.coerceIn(valueRange))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    var dragValue by remember(valueRange, enabled) {
        mutableFloatStateOf(value.coerceIn(valueRange))
    }
    var dragging by remember(valueRange, enabled) { mutableStateOf(false) }
    val displayedValue = if (dragging) dragValue else currentValue
    val ownsKeyboardCursor = diffusionStyle || unitKeyboardFocus
    val keyCursor = if (ownsKeyboardCursor) remember(diffusionStyle) {
        UnitSliderKeyboardCursor(displayedValue, snapsToDiffusionDefault = diffusionStyle)
    } else null
    if (keyCursor != null) SideEffect { keyCursor.sync(displayedValue) }
    val updateValue by rememberUpdatedState<(Float) -> Unit> { next ->
        val target = if (diffusionStyle) snapDesktopDiffusion(next) else next.coerceIn(valueRange)
        val previous = if (dragging) dragValue else currentValue
        if (dragging) dragValue = target
        keyCursor?.sync(target)
        if (target != previous) currentOnValueChange(target)
    }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val progress = {
        (displayedValue - valueRange.start) / (valueRange.endInclusive - valueRange.start)
    }

    BoxWithConstraints(
        modifier
            .swipeBackExcluded(enabled)
            .fillMaxWidth()
            .height(if (diffusionStyle) 52.dp else 40.dp)
            .then(if (ownsKeyboardCursor) Modifier.focusRequester(focus) else Modifier)
            .then(if (unitKeyboardFocus) Modifier.onFocusChanged { focused = it.isFocused } else Modifier)
            .onKeyEvent { event ->
                if (!currentEnabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (keyCursor != null) {
                    // A burst of keys can arrive before the caller's next
                    // composition. Advance from the last accepted key, not
                    // the value captured by the previous frame.
                    val before = keyCursor.value
                    val next = keyCursor.advance(keyboardLtr, event.key) ?: return@onKeyEvent false
                    if (next != before) {
                        if (dragging) dragValue = next
                        currentOnValueChange(next)
                        currentOnValueChangeFinished?.invoke()
                    }
                    return@onKeyEvent true
                }
                val direction = keyboardLtr
                val fraction = sliderKeyboardFraction(progress(), direction, event.key) ?: return@onKeyEvent false
                val target = lerp(valueRange.start, valueRange.endInclusive, fraction)
                if (target != displayedValue) {
                    updateValue(target)
                    currentOnValueChangeFinished?.invoke()
                }
                true
            }
            .focusable(enabled)
            .progressSemantics(displayedValue, valueRange)
            .semantics {
                if (!enabled) disabled()
                setProgress { requested ->
                    if (!enabled || !requested.isFinite()) {
                        false
                    } else {
                        val target = if (diffusionStyle) snapDesktopDiffusion(requested) else requested.coerceIn(valueRange)
                        if (target == displayedValue) {
                            false
                        } else {
                            updateValue(target)
                            currentOnValueChangeFinished?.invoke()
                            true
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth
        val thumbWidthPx = with(LocalDensity.current) { 37.dp.roundToPx() }.coerceAtMost(trackWidth)
        val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val currentTrackWidth by rememberUpdatedState(trackWidth)
        val currentThumbWidth by rememberUpdatedState(thumbWidthPx)
        val currentLtr by rememberUpdatedState(ltr)
        val scope = rememberCoroutineScope()
        val animation = remember(scope, valueRange, enabled) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = value.coerceIn(valueRange),
                valueRange = valueRange,
                visibilityThreshold = (valueRange.endInclusive - valueRange.start) / 1000f,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> },
                lensStyle = NativeControlLensStyle.SliderThumb,
            )
        }
        val updateFromPosition by rememberUpdatedState<(Float) -> Unit> { x ->
            val fraction = sliderTrackFraction(x, currentTrackWidth, currentThumbWidth)
            updateValue(
                if (currentLtr) lerp(valueRange.start, valueRange.endInclusive, fraction)
                else lerp(valueRange.endInclusive, valueRange.start, fraction),
            )
        }
        val finishGesture by rememberUpdatedState {
            if (currentEnabled) currentOnValueChangeFinished?.invoke()
            dragging = false
            animation.release()
        }
        val lifted = appearance.usesRefraction && animation.pressProgress > 0f
        val localTrack = if (diffusionStyle && lifted) rememberDesktopRasterPlane("DIFFUSION_TRACK") else null
        if (diffusionStyle) {
            val trackSurface = if (localTrack != null) Modifier.desktopRasterPlane(localTrack)
                .background(colors.elevatedBackground) else Modifier
            Canvas(Modifier.fillMaxSize().then(trackSurface)) {
                drawDiffusionTrack(track, accent, progress(), thumbWidthPx, ltr)
            }
        } else Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .background(track, ConvexCapsule)
                    .height(6.dp)
                    .fillMaxWidth(),
            )
            Box(
                Modifier
                    .background(accent, ConvexCapsule)
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * progress()).roundToInt()
                        layout(width, placeable.height) { placeable.placeRelative(0, 0) }
                    },
            )
        }
        val thumb = Modifier.align(Alignment.CenterStart)
            .offset { IntOffset(((trackWidth - thumbWidthPx) * progress()).roundToInt(), 0) }
            .alpha(if (enabled) 1f else .45f)
            .size(37.dp, 24.dp)
        if (lifted) {
            GlassControlLens(NativeControlLensStyle.SliderThumb, animation.pressProgress,
                thumb.desktopControlLensGeometry(NativeControlLensStyle.SliderThumb, { animation.pressProgress }),
                localTrack?.sceneBackdrop ?: backdrop, Color.White) {}
        } else Box(thumb.background(Color.White, ConvexCapsule)
            .border(1.dp, if (unitKeyboardFocus && focused && enabled) accent
                else Color.Black.copy(alpha = .12f), ConvexCapsule))
        // Use a stationary input surface. Measuring deltas in the translated thumb's
        // coordinates subtracts its own movement and makes dragging feel damped.
        Box(
            Modifier.fillMaxSize()
                .pointerInput(enabled, valueRange, animation, ownsKeyboardCursor) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (ownsKeyboardCursor) focus.requestFocus()
                        animation.press()
                        try {
                            awaitHorizontalControlGesture(
                                down,
                                onTap = { up ->
                                    updateFromPosition(up.position.x)
                                    currentOnValueChangeFinished?.invoke()
                                },
                                onDrag = { _, position, _ ->
                                    if (!dragging) {
                                        dragValue = currentValue
                                        dragging = true
                                    }
                                    updateFromPosition(position.x)
                                },
                            )
                        } finally {
                            if (dragging) finishGesture() else animation.release()
                        }
                    }
                },
        )
    }
}

private fun DrawScope.drawDiffusionTrack(track: Color, accent: Color, progress: Float, thumbWidth: Int, ltr: Boolean) {
    val height = 6.dp.toPx()
    val top = (size.height - height) / 2f
    val radius = CornerRadius(height / 2f)
    drawRoundRect(track, Offset(0f, top), Size(size.width, height), radius)
    val fill = size.width * progress
    if (fill > 0f) {
        drawRoundRect(accent, Offset(if (ltr) 0f else size.width - fill, top), Size(fill, height), radius)
    }
    val dot = 1.5.dp.toPx()
    for (detent in diffusionDetents) {
        val center = diffusionMarkerCenter(size.width, thumbWidth.toFloat(), detent, ltr)
        drawCircle(track, dot, Offset(center, top + height + 4.dp.toPx() + dot))
    }
}
private val diffusionDetents = floatArrayOf(0f, .5f, 1f)

internal fun diffusionMarkerCenter(width: Float, thumbWidth: Float, value: Float, ltr: Boolean): Float {
    val distance = thumbWidth / 2f + (width - thumbWidth).coerceAtLeast(0f) * value
    return if (ltr) distance else width - distance
}

internal fun snapDesktopDiffusion(value: Float): Float {
    val normalized = normalizeGlassDiffusion(value)
    return if (kotlin.math.abs(normalized - DefaultGlassDiffusion) < .02f) DefaultGlassDiffusion else normalized
}

internal class UnitSliderKeyboardCursor(initial: Float, private val snapsToDiffusionDefault: Boolean) {
    var value: Float = normalizeGlassDiffusion(initial)
        private set

    fun sync(value: Float) { this.value = normalizeGlassDiffusion(value) }

    fun advance(ltr: Boolean, key: Key): Float? = sliderKeyboardFraction(value, ltr, key)?.let {
        (if (snapsToDiffusionDefault) snapDesktopDiffusion(it) else it).also { next -> value = next }
    }
}

internal fun switchReleaseTarget(fraction: Float, dragged: Boolean, checked: Boolean): Float =
    if (dragged) { if (fraction >= .5f) 1f else 0f } else if (checked) 0f else 1f

internal fun switchThumbStretch(velocity: Float): Offset =
    Offset(1f / (1f - (velocity * .75f).coerceIn(-.2f, .2f)), 1f - (velocity * .25f).coerceIn(-.2f, .2f))

internal fun sliderTrackFraction(x: Float, trackWidth: Int, thumbWidth: Int): Float =
    ((x - thumbWidth / 2f) / (trackWidth - thumbWidth).coerceAtLeast(1)).coerceIn(0f, 1f)

internal fun sliderKeyboardFraction(progress: Float, ltr: Boolean, key: Key): Float? =
    volumeKeyTarget(progress, ltr, key)
