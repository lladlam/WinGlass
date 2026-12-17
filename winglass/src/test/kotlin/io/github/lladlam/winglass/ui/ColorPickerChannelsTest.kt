package io.github.lladlam.winglass.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import java.util.Locale
import java.util.ResourceBundle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ColorPickerChannelsTest {
    @Test
    fun sequentialChannelEditsPreserveOtherChannelsAndAlpha() {
        val original = Color(.125f, .25f, .375f, .625f)
        val result = ColorPickerChannel.Blue.replace(
            ColorPickerChannel.Green.replace(ColorPickerChannel.Red.replace(original, 1f), .5f), 0f,
        )
        assertEquals(1f, ColorPickerChannel.Red.read(result))
        assertTrue(kotlin.math.abs(.5f - ColorPickerChannel.Green.read(result)) < .005f)
        assertEquals(0f, ColorPickerChannel.Blue.read(result))
        assertEquals(original.alpha, result.alpha)
    }

    @Test
    fun eachChannelHasItsOwnLocalizedAccessibleName() {
        val en = ResourceBundle.getBundle("winglass.strings", Locale.ENGLISH)
        val zh = ResourceBundle.getBundle("winglass.strings", Locale.CHINESE)
        assertEquals(listOf("Red", "Green", "Blue"), ColorPickerChannel.entries.map { en.getString(it.labelKey) })
        assertEquals(listOf("红色", "绿色", "蓝色"), ColorPickerChannel.entries.map { zh.getString(it.labelKey) })
    }

    @Test
    fun rgbCursorAccumulatesPhysicalKeysWithoutDiffusionSnapping() {
        val red = UnitSliderKeyboardCursor(.44f, snapsToDiffusionDefault = false)
        val green = UnitSliderKeyboardCursor(1f, snapsToDiffusionDefault = false)
        assertEquals(.49f, checkNotNull(red.advance(true, Key.DirectionRight)), .0001f)
        repeat(5) { green.advance(false, Key.DirectionRight) }
        assertEquals(.75f, green.value, .0001f)
        assertEquals(.49f, red.value, .0001f)
        assertEquals(0f, red.advance(false, Key.MoveHome))
        assertEquals(1f, green.advance(false, Key.MoveEnd))
    }
}
