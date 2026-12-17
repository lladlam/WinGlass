package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DesktopEditingKeyboardTest {
    @Test fun disabledCommandsAreSkippedAndSubmenuKeepsItsOwnCursor() {
        val compact = listOf(GlasmioCascadingMenuItem("Cut", enabled = false), GlasmioCascadingMenuItem("Copy"))
        val root = listOf(GlasmioCascadingMenuItem("Tools", children = listOf(
            GlasmioCascadingMenuItem("Uppercase"), GlasmioCascadingMenuItem("Lowercase"),
        )))
        val state = DesktopEditOverflow()
        state.openRoot(keyboard = true)
        state.moveKeyboard(state.keyboardItems(root, compact), 1)
        assertEquals(1, state.keyboardIndex)
        state.moveKeyboard(state.keyboardItems(root, compact), 1)
        assertEquals(2, state.keyboardIndex)
        state.openChild(0)
        assertEquals("Tools", state.currentRows(root).heading)
        state.moveKeyboard(state.keyboardItems(root, compact), -1)
        assertEquals(1, state.keyboardIndex)
        state.back()
        assertEquals(-1, state.keyboardIndex)
        state.reset()
        assertFalse(state.keyboard)
    }
}
