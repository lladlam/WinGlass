package io.github.lladlam.winglass.ui

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpacitySliderCursorTest {
    @Test
    fun physicalKeysAreCumulativeAndMirroredBeforeRecomposition() {
        val cursor = OpacitySliderCursor(1f)
        repeat(5) { cursor.update(checkNotNull(cursor.target(false, Key.DirectionRight))) }
        assertEquals(.75f, cursor.value, 0.0001f)
        repeat(5) { cursor.update(checkNotNull(cursor.target(true, Key.DirectionRight))) }
        assertEquals(1f, cursor.value, 0.0001f)
        cursor.update(checkNotNull(cursor.target(false, Key.MoveHome)))
        assertEquals(0f, cursor.value)
        cursor.update(checkNotNull(cursor.target(false, Key.MoveEnd)))
        assertEquals(1f, cursor.value)
    }

    @Test
    fun semanticProgressClampsAndRejectsNonFiniteInput() {
        val cursor = OpacitySliderCursor(.46f)
        assertFalse(cursor.update(Float.NaN))
        assertFalse(cursor.update(Float.POSITIVE_INFINITY))
        assertFalse(cursor.update(.46f))
        assertTrue(cursor.update(-5f))
        assertEquals(0f, cursor.value)
        cursor.sync(.9f)
        assertTrue(cursor.update(2f))
        assertEquals(1f, cursor.value)
    }
}
