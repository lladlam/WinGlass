package io.github.lladlam.winglass

import io.github.lladlam.winglass.icons.MaterialGlasmioIconResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MessageActionSymbolsTest {
    @Test fun moreReactionsUsesASmilingFaceRatherThanPlaceholder() {
        val icon = MaterialGlasmioIconResolver.resolve("face.smiling")
        assertEquals("Filled.SentimentSatisfiedAlt", icon.name)
    }

    @Test fun messageActionsDoNotCollapseToSharedPlaceholder() {
        val symbols = listOf("arrowshape.turn.up.left", "document.on.clipboard", "pin", "pin.slash", "pencil", "trash")
        val icons = symbols.map(MaterialGlasmioIconResolver::resolve)
        assertEquals(symbols.size, icons.map { it.name }.toSet().size)
        assertTrue(icons.first().autoMirror)
    }
}
