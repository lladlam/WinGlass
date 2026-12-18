package io.github.lladlam.winglass

import androidx.compose.ui.graphics.Color
import io.github.lladlam.winglass.ui.colorPickerHexLabel
import kotlin.test.Test
import kotlin.test.assertEquals

class ColorPickerAccessibilityTest {
    @Test
    fun accessibleColorNameIsStableOpaqueRgb() {
        assertEquals("#00C7BE", colorPickerHexLabel(Color(0x2200C7BE)))
        assertEquals("#000000", colorPickerHexLabel(Color(0xFF000000)))
        assertEquals("#01C7FC", colorPickerHexLabel(Color(0xFF01C7FC)))
    }
}
