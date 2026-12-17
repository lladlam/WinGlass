package io.github.lladlam.winglass.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ContextTextTerminalActionTest {
    @Test fun onlyLeafCallbacksAreWrappedAndDismissBeforeRunning() {
        val calls = mutableListOf<String>()
        val rows = listOf(GlasmioCascadingMenuItem("Tools", onClick = { calls.add("branch") },
            children = listOf(GlasmioCascadingMenuItem("Change", onClick = { calls.add("change") }),
                GlasmioCascadingMenuItem("Disabled", enabled = false))))
            .closeTextEditingLeaves { calls.add("dismiss") }
        rows.single().onClick?.invoke()
        assertEquals(listOf("branch"), calls)
        val leaves = rows.single().children
        leaves[0].onClick?.invoke()
        assertEquals(listOf("branch", "dismiss", "change"), calls)
        assertFalse(leaves[1].enabled)
        assertNull(leaves[1].onClick)
    }
}
