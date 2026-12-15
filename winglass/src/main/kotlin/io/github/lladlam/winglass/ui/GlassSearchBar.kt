package io.github.lladlam.winglass.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.ConvexCapsule
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.icons.SfIcon

enum class GlasmioTopBarStyle { Default, CompactLargeTitle, LargeTitle, TwoLine, TwoLineLeading }

@Composable
fun GlasmioSearchBar(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    closeContentDescription: String,
    modifier: Modifier = Modifier,
    onSearch: (String) -> Unit = {},
    backdrop: Backdrop = LocalGlassBackdrop.current,
    autoFocus: Boolean = true,
) {
    val colors = LocalGlassColors.current
    val focus = remember { FocusRequester() }
    GlassSurface(modifier, backdrop, cornerRadius = 1000.dp, shape = ConvexCapsule) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SfIcon("magnifyingglass", null, tint = colors.secondaryContent, size = 18.dp)
            BasicTextField(
                query, onQueryChange,
                modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged {
                    if (it.isFocused && !active) onActiveChange(true)
                }.onPreviewKeyEvent {
                    if (it.type != KeyEventType.KeyDown) false
                    else when (it.key) {
                        Key.Escape -> { onClose(); true }
                        Key.Enter, Key.NumPadEnter -> { onSearch(query.text); true }
                        else -> false
                    }
                },
                singleLine = true, cursorBrush = SolidColor(colors.accent),
                textStyle = IosTypography.body.copy(color = colors.content),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query.text) }),
                decorationBox = { field ->
                    Box {
                        if (query.text.isEmpty()) Text(placeholder, color = colors.secondaryContent)
                        field()
                    }
                },
            )
            if (active) GlasmioIconButton("xmark", closeContentDescription, onClose, Modifier.heightIn(max = 36.dp))
        }
    }
    LaunchedEffect(active, autoFocus) { if (active && autoFocus) focus.requestFocus() }
}
