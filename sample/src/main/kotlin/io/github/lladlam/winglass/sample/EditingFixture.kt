package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.ui.GlasmioCascadingMenuItem
import io.github.lladlam.winglass.ui.GlasmioTextSelectionHost
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.LocalGlassColors

@Composable
internal fun EditingFixture(dark: Boolean, legacyContext: Boolean = false) {
    WinGlassTheme(dark = dark) {
        val colors = LocalGlassColors.current
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { Column(Modifier.fillMaxSize().background(colors.elevatedBackground)) {} },
            overlayContent = {
                Column(Modifier.fillMaxSize().padding(60.dp)) {
                    Text("Desktop editing", color = colors.content)
                    if (legacyContext) LegacyEditingContextFixture() else GlasmioTextEditingDemo()
                    Text("Click here to dismiss", color = colors.content)
                }
            },
        )
    }
}

/** Drives Foundation's right-click provider, not GlasmioEditableText's pointer toolbar. */
@Composable
private fun LegacyEditingContextFixture() {
    var value by remember { mutableStateOf(TextFieldValue("Alpha Bravo")) }
    var actions by remember { mutableStateOf(0) }
    val colors = LocalGlassColors.current
    GlasmioTextSelectionHost(labels = io.github.lladlam.winglass.ui.GlasmioTextSelectionLabels(),
        additionalItems = listOf(GlasmioCascadingMenuItem("Case Tools", children = listOf(
            GlasmioCascadingMenuItem("Make Capitals", onClick = {
                val selection = value.selection
                if (!selection.collapsed) {
                    val upper = value.text.substring(selection.min, selection.max).uppercase()
                    value = TextFieldValue(value.text.replaceRange(selection.min, selection.max, upper),
                        selection = TextRange(selection.min + upper.length))
                    actions++
                }
            }),
        ))),
    ) {
        BasicTextField(value, { value = it }, Modifier.fillMaxWidth().height(200.dp),
            textStyle = IosTypography.body.copy(color = colors.content))
    }
    Text("Applied ${actions}", color = colors.content)
}
