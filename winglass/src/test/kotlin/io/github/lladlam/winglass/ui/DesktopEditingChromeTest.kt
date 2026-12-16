package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*
import kotlin.test.*

class DesktopEditingChromeTest {
    @Test fun editingComposablesHaveValidJvmBytecode() {
        for (name in listOf("DesktopTextKt", "DesktopEditingChromeKt", "SelectionMenusKt")) {
            Class.forName("io.github.lladlam.winglass.ui.$name")
        }
    }

    @Test fun reverseSelectionEditsOnlyTheSelectedSubstring() {
        val source = TextFieldValue("Hello World!", TextRange(11, 6))
        assertEquals(TextFieldValue("Hello Class!", TextRange(11)), source.replaceEditingRange(AnnotatedString("Class")))
        assertEquals(TextFieldValue("Hello !", TextRange(6)), source.replaceEditingRange(AnnotatedString("")))
    }

    @Test fun replacementRespectsAnnotationsOutsideTheRange() {
        val body = buildAnnotatedString {
            append("before word after")
            addStringAnnotation("URL", "https://example.com", 12, 17)
        }
        val result = TextFieldValue(body, TextRange(7, 11)).replaceEditingRange(AnnotatedString("hi"))
        assertEquals("before hi after", result.text)
        val url = result.annotatedString.getStringAnnotations("URL", 0, 15).single()
        assertEquals(10, url.start)
        assertEquals(15, url.end)
    }

    @Test fun toolbarPrefersBelowButFlipsAtTheBottomAndClampsOnTheRight() {
        val viewport = IntSize(220, 180)
        fun position(bounds: Rect) = EditToolbarPosition(bounds, 8, 12).calculatePosition(
            IntRect.Zero, viewport, LayoutDirection.Ltr, IntSize(126, 44),
        )
        assertEquals(IntOffset(30, 68), position(Rect(30f, 42f, 60f, 60f)))
        assertEquals(IntOffset(82, 86), position(Rect(172f, 138f, 206f, 158f)))
    }

    @Test fun wrappingAndBidiEndpointsClipIntoTheVisibleViewport() {
        val viewport = Rect(10f, 20f, 110f, 120f)
        val first = Rect(80f, 3f, 81f, 23f)
        val last = Rect(8f, 35f, 9f, 55f)
        assertEquals(Rect(10f, 20f, 81f, 55f), selectionGeometry(first, last, viewport))
        assertEquals(selectionGeometry(first, last, viewport), selectionGeometry(last, first, viewport))
        assertNull(selectionGeometry(first.translate(0f, -25f), last.translate(0f, -40f), viewport))
    }
}
