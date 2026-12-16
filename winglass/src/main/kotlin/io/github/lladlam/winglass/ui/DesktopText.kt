// Magnifier motion adapted from Glasmio c0c1950, copyright Glasmio contributors.
// SPDX-License-Identifier: Apache-2.0
package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassSurface
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.swipeBackExcluded
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlasmioBackdropProvider
import io.github.lladlam.winglass.glass.render.Backdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun GlasmioEditableText(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = IosTypography.body,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = LocalGlassColors.current
    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(colors.accent, colors.accent.copy(alpha = .26f)),
    ) {
        val options = LocalDesktopEditing.current
        val chrome = if (enabled && options != null && visualTransformation == VisualTransformation.None) {
            rememberDesktopEditingChrome(options, value, onValueChange, readOnly)
        } else null
        BasicTextField(
            value, onValueChange, modifier.swipeBackExcluded().then(chrome?.modifier ?: Modifier), enabled, readOnly,
            textStyle.copy(color = if (textStyle.color == Color.Unspecified) colors.content else textStyle.color),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            singleLine = singleLine, maxLines = maxLines, visualTransformation = visualTransformation,
            cursorBrush = SolidColor(colors.accent), onTextLayout = { chrome?.onTextLayout?.invoke(it) },
            decorationBox = { inner ->
                if (chrome == null) inner()
                else Box(Modifier.onGloballyPositioned(chrome.onTextOrigin), propagateMinConstraints = true) { inner() }
            },
        )
    }
}

@Composable
fun GlasmioEditableText(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = IosTypography.body,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) = GlasmioEditableText(
    value, onValueChange, if (singleLine) modifier else modifier.verticalScroll(scrollState),
    enabled, readOnly, textStyle, singleLine, maxLines, visualTransformation, keyboardOptions, keyboardActions,
)

@Composable
fun GlasmioTextSelectionHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    GlasmioTextSelectionHost(modifier, GlasmioTextSelectionLabels(), content = content)

@Composable
fun GlasmioTextSelectionHost(
    modifier: Modifier = Modifier,
    labels: GlasmioTextSelectionLabels,
    additionalItems: List<GlasmioCascadingMenuItem> = emptyList(),
    backdrop: Backdrop = io.github.lladlam.winglass.glass.LocalBlurBackdrop.current,
    content: @Composable () -> Unit,
) {
    val accent = LocalGlassColors.current.accent
    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(accent, accent.copy(alpha = .26f)),
        LocalDesktopEditing provides DesktopEditingOptions(labels, additionalItems, backdrop),
    ) {
        DesktopSelectionMenuProvider(modifier.swipeBackExcluded(), additionalItems, labels, backdrop) {
            SelectionContainer(content = content)
        }
    }
}

/** Tracks a window-local sample point without rescaling the text or layout underneath. */
@Composable
fun GlasmioMagnifier(
    visible: Boolean,
    sourcePosition: Offset,
    backdrop: Backdrop,
    originSize: DpSize,
    modifier: Modifier = Modifier,
    viewportBounds: Rect? = null,
    lensSize: DpSize = DpSize(115.dp, 85.dp),
    verticalOffset: Dp = 75.dp,
    orientation: GlasmioLoupeOrientation = GlasmioLoupeOrientation.Horizontal,
    magnification: Float = 1.25f,
    collapsedMagnification: Float = .125f,
    horizontalInset: Dp = 8.dp,
    motion: GlasmioLoupeMotion = GlasmioLoupeMotion(),
    tracking: Boolean = visible,
    identity: Any? = Unit,
    dismissalProgress: Float = 0f,
    backgroundColor: Color = LocalGlassColors.current.elevatedBackground,
    onDismissed: (() -> Unit)? = null,
) {
    require(magnification.isFinite() && magnification > 0f && collapsedMagnification.isFinite() && collapsedMagnification > 0f)
    require(lensSize.width.value.isFinite() && lensSize.height.value.isFinite() && lensSize.width > 0.dp && lensSize.height > 0.dp)
    require(originSize.width.value.isFinite() && originSize.height.value.isFinite() && dismissalProgress.isFinite())
    require(verticalOffset.value.isFinite() && verticalOffset >= 0.dp && horizontalInset.value.isFinite() && horizontalInset >= 0.dp)
    if (!sourcePosition.isValid()) return

    // Desktop realization of the pinned Glasmio reveal, morph and dismissal passes.
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val vertical = orientation == GlasmioLoupeOrientation.Vertical
    val body = with(density) {
        if (vertical) Size(lensSize.height.toPx(), lensSize.width.toPx()) else Size(lensSize.width.toPx(), lensSize.height.toPx())
    }
    val caret = with(density) {
        if (vertical) Size(originSize.height.toPx(), originSize.width.toPx()) else Size(originSize.width.toPx(), originSize.height.toPx())
    }
    val lift = with(density) { verticalOffset.toPx() }
    val inset = with(density) { horizontalInset.toPx() }
    val shown = visible && !isLoupeDismissed(dismissalProgress, motion)
    val safeWindow = Rect(0f, 0f, window.width.toFloat(), window.height.toFloat())
    val viewport = (viewportBounds ?: safeWindow).takeIf {
        it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite()
    }?.intersect(safeWindow)?.takeIf { it.width >= 1 && it.height >= 1 } ?: return
    val revealSpring = spring<Float>(dampingRatio = motion.openRevealDampingRatio,
        stiffness = loupeSpringStiffness(motion.openRevealResponseSeconds))
    val morphSpring = spring<Float>(dampingRatio = motion.openMorphDampingRatio,
        stiffness = loupeSpringStiffness(motion.openMorphResponseSeconds))
    val closeSpring = spring<Float>(dampingRatio = motion.closeDampingRatio,
        stiffness = loupeSpringStiffness(motion.closeResponseSeconds))
    val flexStiffness = loupeSpringStiffness(motion.flex.responseSeconds)
    val activationSpring = spring<Float>(dampingRatio = motion.flex.trackingDampingRatio, stiffness = flexStiffness)

    key(identity) {
        var mounted by remember { mutableStateOf(shown) }
        var closing by remember { mutableStateOf(false) }
        val reveal = remember { Animatable(0f) }
        val morph = remember { Animatable(0f) }
        val activation = remember { Animatable(0f) }
        val currentSource by rememberUpdatedState(sourcePosition)
        val dismissed by rememberUpdatedState(onDismissed)
        val follow = rememberGlasmioLoupeFollow(sourcePosition, motion, loupeSnapDistance(body.width, body.height),
            enabled = mounted && shown && tracking)
        LaunchedEffect(shown) {
            if (shown) {
                val reopening = mounted && closing
                mounted = true
                closing = false
                if (!reopening) follow.snapTo(currentSource)
                activation.snapTo(1f)
                coroutineScope {
                    launch { reveal.animateTo(1f, revealSpring) }
                    launch { morph.animateTo(1f, morphSpring) }
                    launch { activation.animateTo(0f, activationSpring) }
                }
            } else if (mounted) {
                closing = true
                coroutineScope {
                    launch { reveal.animateTo(0f, closeSpring) }
                    launch { morph.animateTo(0f, closeSpring) }
                    launch { activation.animateTo(0f, closeSpring) }
                }
                mounted = false
                dismissed?.invoke()
            }
        }
        if (mounted) {
            val isTracking = tracking && shown
            val velocity = rememberLoupeVelocitySample(follow.position, enabled = isTracking)
            val base = desktopLoupePlacement(viewport, follow.position, body, caret, lift, inset, vertical, morph.value)
            val flex = if (!isTracking) GlasmioLoupeFlex() else loupeFlex(
                velocity.acceleration / density.density, velocity.velocity / density.density,
                base.size.width / density.density, base.size.height / density.density, motion.flex, base.scale,
            )
            val damping = if (isTracking) motion.flex.trackingDampingRatio else motion.flex.dampingRatio
            val flexScale = rememberLoupeSpringOffset(flex.scale, damping, flexStiffness, Offset(1f, 1f))
            val flexDrift = rememberLoupeSpringOffset(flex.drift, damping, flexStiffness, Offset.Zero) * density.density
            val kick = loupeActivationScale(activation.value, motion.flex)
            val scale = Offset(
                (base.scale.x * flexScale.x * kick.x).coerceIn(.001f, viewport.width / base.size.width),
                (base.scale.y * flexScale.y * kick.y).coerceIn(.001f, viewport.height / base.size.height),
            )
            val center = desktopLoupeConstrainCenter(viewport, base.center + flexDrift,
                Size(base.size.width * scale.x, base.size.height * scale.y))
            val zoom = if (!closing) magnification else loupeLerp(morph.value.coerceIn(0f, 1f), collapsedMagnification, magnification)
            val samplePosition = Offset(follow.samplePosition.x.coerceIn(viewport.left, viewport.right),
                follow.samplePosition.y.coerceIn(viewport.top, viewport.bottom))
            val editorProjection = LocalDesktopLoupeContent.current
            GlasmioOverlay(dismiss = null) {
                var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
                Box(Modifier.fillMaxSize().onGloballyPositioned { root = it }) {
                    val origin = root?.takeIf { it.isAttached }?.localToWindow(Offset.Zero)
                    if (origin != null && origin.isValid()) GlasmioBackdropProvider(backdrop) {
                        GlassSurface(
                            modifier.absoluteOffset {
                                IntOffset(
                                    (center.x - base.size.width / 2f - origin.x).roundToInt(),
                                    (center.y - base.size.height / 2f - origin.y).roundToInt(),
                                )
                            }.size(with(density) { base.size.width.toDp() }, with(density) { base.size.height.toDp() })
                                .graphicsLayer {
                                    alpha = reveal.value.coerceIn(0f, 1f)
                                    scaleX = scale.x
                                    scaleY = scale.y
                                },
                            cornerRadius = 1000.dp, blurRadius = .5.dp, refraction = 7.dp,
                            tint = backgroundColor.copy(alpha = .13f), fallbackColor = backgroundColor,
                            shape = ConvexCapsule, sampleTarget = samplePosition, magnification = zoom,
                        ) {
                            if (editorProjection != null) DisableSelection {
                                Canvas(Modifier.matchParentSize()) { editorProjection(zoom, samplePosition) }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class DesktopLoupePlacement(val center: Offset, val size: Size, val scale: Offset)

internal fun desktopLoupePlacement(
    viewport: Rect, finger: Offset, body: Size, caret: Size, lift: Float, inset: Float,
    vertical: Boolean, progress: Float,
): DesktopLoupePlacement {
    val fit = minOf(1f, viewport.width / body.width, viewport.height / body.height)
    val width = (body.width * fit).coerceIn(1f, viewport.width)
    val height = (body.height * fit).coerceIn(1f, viewport.height)
    val startWidth = (caret.width * fit).coerceIn(1f, width)
    val startHeight = (caret.height * fit).coerceIn(1f, height)
    val (x, y) = if (vertical) {
        loupeLiftCenter(finger.x, -lift, width, viewport.left, viewport.right) to
            loupeClampX(finger.y, viewport.top, viewport.bottom, height, inset)
    } else {
        loupeClampX(finger.x, viewport.left, viewport.right, width, inset) to
            loupeLiftCenter(finger.y, lift, height, viewport.top, viewport.bottom)
    }
    val center = finger + (Offset(x, y) - finger) * progress
    val scale = Offset(loupeLerp(progress, startWidth / width, 1f), loupeLerp(progress, startHeight / height, 1f))
    return DesktopLoupePlacement(center, Size(width, height), scale)
}

internal fun desktopLoupeConstrainCenter(viewport: Rect, center: Offset, size: Size): Offset = Offset(
    loupeLiftCenter(center.x, 0f, size.width, viewport.left, viewport.right),
    loupeLiftCenter(center.y, 0f, size.height, viewport.top, viewport.bottom),
)
