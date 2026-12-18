package io.github.lladlam.winglass.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.core.segmentedControlBackground
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.render.Backdrop

// Internal opt-in, preserving the public AlertDialog signature and regular pane focus.
internal val LocalGlasmioAlertInitialFocus = staticCompositionLocalOf<FocusRequester?> { null }

enum class GlasmioAlertButtonLayout { SideBySide, Stacked }
enum class GlasmioAlertButtonRole { Default, Cancel, Destructive }

data class GlasmioAlertButtonSpec(
    val label: String,
    val onClick: () -> Unit,
    val role: GlasmioAlertButtonRole = GlasmioAlertButtonRole.Default,
    val enabled: Boolean = true,
)

@Composable
fun GlasmioAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    buttonLayout: GlasmioAlertButtonLayout = GlasmioAlertButtonLayout.SideBySide,
    buttons: List<GlasmioAlertButtonSpec> = emptyList(),
    properties: DialogProperties = DialogProperties(),
    titleContent: (@Composable () -> Unit)? = null,
    visible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val scale = remember { Animatable(IosAlertMotion.InitialScale) }
    val opacity = remember { Animatable(0f) }
    val dimming = remember { Animatable(0f) }
    var presented by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible && !presented) {
            scale.snapTo(IosAlertMotion.InitialScale)
            presented = true
        }
        if (presented) IosAlertMotion.animate(visible, scale, opacity, dimming)
        if (!visible) presented = false
    }
    if (!presented) return
    val dismiss = { if (visible) onDismissRequest() }
    GlasmioOverlay(
        dismiss = dismiss,
        pane = title,
        dismissOnEscape = properties.dismissOnBackPress,
        dismissOnOutsideClick = properties.dismissOnClickOutside,
        initialFocusRequester = LocalGlasmioAlertInitialFocus.current,
        dim = Color.Black.copy(alpha = .25f * dimming.value),
    ) {
        GlasmioAlertSurface(
            modifier.align(Alignment.Center).padding(16.dp).blockOutsideTap()
                .graphicsLayer {
                    alpha = opacity.value
                    scaleX = scale.value
                    scaleY = scale.value
                },
            backdrop, title, message, titleContent = titleContent,
        ) {
            // A nested alert inside the field must not inherit this request.
            CompositionLocalProvider(LocalGlasmioAlertInitialFocus provides null) { content() }
            if (buttons.isNotEmpty()) {
                if (buttonLayout == GlasmioAlertButtonLayout.SideBySide && buttons.size <= 2) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        buttons.forEach { item ->
                            GlasmioAlertButton(item.label, item.onClick, Modifier.weight(1f), item.role, item.enabled)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        buttons.forEach { item ->
                            GlasmioAlertButton(item.label, item.onClick, Modifier.fillMaxWidth(), item.role, item.enabled)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlasmioAlertSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    title: String,
    message: String? = null,
    dimAmount: Float? = null,
    titleContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    GlassSurface(
        modifier.widthIn(min = 260.dp, max = 360.dp),
        backdrop, NavigationGlassMaterial.RegularMedium, cornerRadius = 32.dp,
        tint = dimAmount?.let { LocalGlassColors.current.elevatedBackground.copy(alpha = it.coerceIn(0f, 1f)) }
            ?: Color.Unspecified,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (titleContent != null) titleContent()
                else if (title.isNotEmpty()) Text(title, style = IosTypography.headline, textAlign = TextAlign.Center)
            }
            if (message != null) Text(
                message, Modifier.fillMaxWidth(), style = IosTypography.subheadline, textAlign = TextAlign.Center,
            )
            content()
        }
    }
}

@Composable
fun GlasmioAlertButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: GlasmioAlertButtonRole = GlasmioAlertButtonRole.Default,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit = { Text(text) },
) = GlasmioButton(
    onClick, modifier, enabled = enabled,
    emphasis = if (role == GlasmioAlertButtonRole.Default) GlassEmphasis.Prominent else GlassEmphasis.Regular,
    destructive = role == GlasmioAlertButtonRole.Destructive, content = content,
)

@Composable
fun GlasmioAlertFieldGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val fill = LocalGlassColors.current.segmentedControlBackground
    Column(
        modifier.fillMaxWidth().clip(ContinuousRoundedRectangle(20.dp)).background(fill).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content,
    )
}

@Composable
fun GlasmioAlertTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String? = null,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = LocalGlassColors.current
    BasicTextField(
        value, onValueChange, modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
        textStyle = IosTypography.body.copy(color = colors.content), cursorBrush = SolidColor(colors.accent),
        singleLine = singleLine, maxLines = maxLines, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        decorationBox = { field ->
            Box {
                if (value.text.isEmpty() && placeholder != null) Text(placeholder, color = colors.secondaryContent)
                field()
            }
        },
    )
}
