package io.github.lladlam.winglass.sample

import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue

/**
 * The legacy desktop field can emit only plain text after native typing. Restore the
 * existing document ranges on either side of its edit; do not style the inserted text.
 */
internal fun preserveUneditedAnnotations(previous: TextFieldValue, update: TextFieldValue): TextFieldValue {
    val old = previous.text
    val new = update.text
    if (previous.annotatedString == androidx.compose.ui.text.AnnotatedString(old)) return update
    if (old == new) return update.copy(annotatedString = previous.annotatedString)

    data class Edit(val start: Int, val oldEnd: Int, val newEnd: Int)
    fun boundary(text: String, at: Int): Boolean =
        at <= 0 || at >= text.length || !text[at - 1].isHighSurrogate() || !text[at].isLowSurrogate()

    fun candidate(start: Int, oldEnd: Int): Edit? {
        val newEnd = new.length - (old.length - oldEnd)
        if (start !in 0..oldEnd || oldEnd > old.length || newEnd !in start..new.length ||
            !boundary(old, start) || !boundary(new, start) ||
            !boundary(old, oldEnd) || !boundary(new, newEnd)
        ) return null
        if (!old.regionMatches(0, new, 0, start) ||
            !old.regionMatches(oldEnd, new, newEnd, old.length - oldEnd)
        ) return null
        return Edit(start, oldEnd, newEnd)
    }

    val selection = previous.selection
    val caret = update.selection.end
    val delta = new.length - old.length
    // Prefer the previous selection or cursor so repeated text keeps its own marks.
    val exact = if (!selection.collapsed) {
        candidate(selection.min, selection.max)
    } else {
        val pos = selection.start
        if (delta >= 0) candidate(pos, pos)?.takeIf { !update.selection.collapsed || it.newEnd == caret }
        else when {
            caret == pos -> candidate(pos, pos - delta) // Forward delete.
            caret == pos + delta -> candidate(caret, pos) // Backspace.
            else -> null
        }
    }
    val edit = exact ?: run {
        // IME composition and batched updates may use a larger edited area.
        var prefix = 0
        while (prefix < minOf(old.length, new.length) && old[prefix] == new[prefix]) prefix++
        while (!boundary(old, prefix) || !boundary(new, prefix)) prefix--
        var suffix = 0
        while (suffix < minOf(old.length, new.length) - prefix &&
            old[old.lastIndex - suffix] == new[new.lastIndex - suffix]
        ) suffix++
        while (!boundary(old, old.length - suffix) || !boundary(new, new.length - suffix)) suffix--
        Edit(prefix, old.length - suffix, new.length - suffix)
    }
    val original = previous.annotatedString
    return update.copy(annotatedString = buildAnnotatedString {
        if (edit.start > 0) append(original.subSequence(0, edit.start))
        append(new.substring(edit.start, edit.newEnd))
        if (edit.oldEnd < old.length) append(original.subSequence(edit.oldEnd, old.length))
    })
}
