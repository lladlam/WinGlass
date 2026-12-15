package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
        BasicTextField(
            value, onValueChange, modifier.swipeBackExcluded(), enabled, readOnly,
            textStyle.copy(color = if (textStyle.color == Color.Unspecified) colors.content else textStyle.color),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            singleLine = singleLine, maxLines = maxLines, visualTransformation = visualTransformation,
            cursorBrush = SolidColor(colors.accent),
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
fun GlasmioTextSelectionHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val accent = LocalGlassColors.current.accent
    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(accent, accent.copy(alpha = .26f)),
    ) {
        SelectionContainer(modifier.swipeBackExcluded(), content = content)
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
    require(lensSize.width > 0.dp && lensSize.height > 0.dp)
    if (!sourcePosition.isValid()) return
    key(identity) {
        val visibility = remember { MutableTransitionState(false) }
        visibility.targetState = visible
        val transition = rememberTransition(visibility)
        val progress by transition.animateFloat(transitionSpec = { spring(dampingRatio = .82f, stiffness = 480f) }) {
            if (it) 1f else 0f
        }
        if (!visible && !visibility.currentState && visibility.isIdle) return@key
        val dismissed by rememberUpdatedState(onDismissed)
        DisposableEffect(Unit) { onDispose { dismissed?.invoke() } }
        val follow = rememberGlasmioLoupeFollow(sourcePosition, motion, enabled = tracking)
        val density = LocalDensity.current
        val viewport = LocalWindowInfo.current.containerSize
        val bounds = viewportBounds ?: Rect(0f, 0f, viewport.width.toFloat(), viewport.height.toFloat())
        val lens = if (orientation == GlasmioLoupeOrientation.Horizontal) lensSize else DpSize(lensSize.height, lensSize.width)
        val fraction = (progress * (1f - dismissalProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)
        val startWidth = originSize.width.takeIf { it.value.isFinite() }?.coerceIn(1.dp, lens.width) ?: 1.dp
        val startHeight = originSize.height.takeIf { it.value.isFinite() }?.coerceIn(1.dp, lens.height) ?: 1.dp
        val width = startWidth + (lens.width - startWidth) * fraction
        val height = startHeight + (lens.height - startHeight) * fraction
        val zoom = collapsedMagnification + (magnification - collapsedMagnification) * fraction
        GlasmioOverlay(dismiss = null) {
            GlasmioBackdropProvider(backdrop) {
                GlassSurface(
                    modifier.offset {
                        val w = with(density) { width.toPx() }
                        val h = with(density) { height.toPx() }
                        val inset = with(density) { horizontalInset.toPx() }
                        val left = bounds.left + inset
                        val top = bounds.top
                        val desiredY = follow.position.y - with(density) { verticalOffset.toPx() } * fraction
                        IntOffset(
                            (follow.position.x - w / 2f).coerceIn(left, (bounds.right - inset - w).coerceAtLeast(left)).roundToInt(),
                            (desiredY - h / 2f).coerceIn(top, (bounds.bottom - h).coerceAtLeast(top)).roundToInt(),
                        )
                    }.size(width, height).graphicsLayer { alpha = fraction },
                    cornerRadius = 1000.dp, blurRadius = .5.dp, refraction = 7.dp,
                    tint = backgroundColor.copy(alpha = .13f), fallbackColor = backgroundColor,
                    shape = ConvexCapsule, sampleTarget = sourcePosition, magnification = zoom,
                ) {}
            }
        }
    }
}
