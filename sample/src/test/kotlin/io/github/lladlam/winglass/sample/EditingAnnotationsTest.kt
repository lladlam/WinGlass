package io.github.lladlam.winglass.sample

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditingAnnotationsTest {
    private fun text(value: String, caret: TextRange, vararg ranges: Pair<Int, Int>) =
        TextFieldValue(buildAnnotatedString {
            append(value)
            ranges.forEachIndexed { i, (start, end) -> addStringAnnotation("mark", i.toString(), start, end) }
        }, caret)

    private fun marks(value: TextFieldValue) = value.annotatedString.getStringAnnotations("mark", 0, value.text.length)
        .map { Triple(it.item, it.start, it.end) }

    @Test fun typingAfterPlainInsertionKeepsBothMarks() {
        val from = text("Hello Styled end", TextRange(12), 0 to 5, 13 to 16)
        val to = preserveUneditedAnnotations(from, TextFieldValue("Hello Styledx end", TextRange(13)))
        assertEquals(listOf(Triple("0", 0, 5), Triple("1", 14, 17)), marks(to))
        assertEquals(TextRange(13), to.selection)
        assertNull(to.composition)
    }

    @Test fun cursorAnchorsRepeatedTextAndInsertedLetterIsPlain() {
        val from = text("aaaa", TextRange(1), 0 to 1, 1 to 2, 3 to 4)
        val to = preserveUneditedAnnotations(from, TextFieldValue("aaaaa", TextRange(2)))
        assertEquals(listOf(Triple("0", 0, 1), Triple("1", 2, 3), Triple("2", 4, 5)), marks(to))
        assertEquals(listOf(Triple("0", 0, 1), Triple("2", 2, 3)),
            marks(preserveUneditedAnnotations(from, TextFieldValue("aaa", TextRange(1)))))
    }

    @Test fun reversedSelectionAndCompositionArePreservedWithoutMarkingReplacement() {
        val from = text("left old right", TextRange(8, 5), 0 to 4, 5 to 8, 9 to 14)
        val update = TextFieldValue("left new! right", TextRange(7), TextRange(5, 9))
        val to = preserveUneditedAnnotations(from, update)
        assertEquals(listOf(Triple("0", 0, 4), Triple("2", 10, 15)), marks(to))
        assertEquals(update.selection, to.selection)
        assertEquals(update.composition, to.composition)
    }

    @Test fun fallbackAvoidsSplittingEmojiAndSameTextRetainsMarks() {
        val from = text("A😀Z", TextRange(0), 0 to 2, 2 to 4)
        val to = preserveUneditedAnnotations(from, TextFieldValue("A😁Z", TextRange(3)))
        assertEquals(listOf(Triple("0", 0, 1), Triple("1", 3, 4)), marks(to))
        assertEquals(marks(from), marks(preserveUneditedAnnotations(from, TextFieldValue("A😀Z", TextRange(4)))))
    }
}
