package io.github.lladlam.winglass.ui

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.drawText
import io.github.lladlam.winglass.core.LocalGlassColors
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdrops.rememberLayerBackdrop

internal data class DesktopEditingOptions(
    val labels: GlasmioTextSelectionLabels,
    val extras: List<GlasmioCascadingMenuItem>,
    val backdrop: Backdrop,
)
internal val LocalDesktopEditing = compositionLocalOf<DesktopEditingOptions?> { null }
internal val LocalDesktopLoupeContent = compositionLocalOf<(DrawScope.(Float, Offset) -> Unit)?> { null }

internal fun TextFieldValue.replaceEditingRange(replacement: AnnotatedString): TextFieldValue {
    val from = selection.min
    val to = selection.max
    return TextFieldValue(buildAnnotatedString {
        append(annotatedString.subSequence(0, from))
        append(replacement)
        append(annotatedString.subSequence(to, text.length))
    }, TextRange(from + replacement.length))
}

internal fun selectionGeometry(first: Rect, last: Rect, viewport: Rect): Rect? {
    val left = minOf(first.left, last.left)
    val right = maxOf(first.right, last.right)
    val top = minOf(first.top, last.top)
    val bottom = maxOf(first.bottom, last.bottom)
    if (right < viewport.left || left > viewport.right || bottom <= viewport.top || top >= viewport.bottom) return null
    return Rect(
        left.coerceIn(viewport.left, viewport.right), top.coerceIn(viewport.top, viewport.bottom),
        right.coerceIn(viewport.left, viewport.right), bottom.coerceIn(viewport.top, viewport.bottom),
    )
}

private class DesktopEditingKeys(var dispatch: (KeyEvent) -> Boolean = { false })

internal data class DesktopEditingBinding(
    val modifier: Modifier,
    val onTextLayout: (TextLayoutResult) -> Unit,
    val onTextOrigin: (LayoutCoordinates) -> Unit,
)

@Suppress("DEPRECATION")
@Composable
internal fun rememberDesktopEditingChrome(
    options: DesktopEditingOptions,
    value: TextFieldValue,
    change: (TextFieldValue) -> Unit,
    readOnly: Boolean,
) : DesktopEditingBinding {
    val clipboard = LocalClipboardManager.current
    val currentValue by rememberUpdatedState(value)
    val currentChange by rememberUpdatedState(change)
    val colors = LocalGlassColors.current
    val loupeBackground = if (colors.isDark) Color(0xFF232323) else Color.White
    val overflow = remember { DesktopEditOverflow() }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    var textOrigin by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var focused by remember { mutableStateOf(false) }
    var menuRequested by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var lensPosition by remember { mutableStateOf(Offset.Unspecified) }
    val keyDispatch = remember { DesktopEditingKeys() }
    val editorModifier = Modifier
        .onFocusChanged {
            focused = it.hasFocus
            if (!focused) { menuRequested = false; overflow.reset() }
        }
        .onPreviewKeyEvent { keyDispatch.dispatch(it) }
        .pointerInput(Unit) {
            // Observe before Foundation consumes the gesture. It owns hit testing,
            // focus, IME, keyboard shortcuts and selection, including mixed bidi text.
            awaitPointerEventScope {
                var down: Offset? = null
                var moved = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val point = event.changes.firstOrNull() ?: continue
                        when {
                            point.pressed && !point.previousPressed -> {
                                down = point.position.takeIf { !event.buttons.isSecondaryPressed }
                                moved = false
                                menuRequested = false
                                overflow.reset()
                            }
                            point.pressed && down != null -> {
                                val distance = (point.position - down).getDistance()
                                if (distance >= viewConfiguration.touchSlop) moved = true
                                if (moved) {
                                    val outer = coordinates?.takeIf { it.isAttached } ?: continue
                                    lensPosition = outer.localToWindow(point.position)
                                    dragging = true
                                }
                            }
                            !point.pressed && point.previousPressed -> {
                                if (down != null) menuRequested = true
                                down = null
                                dragging = false
                            }
                        }
                    }
                } finally {
                    dragging = false
                    menuRequested = false
                }
            }
        }
        .onGloballyPositioned { coordinates = it }

    val outer = coordinates?.takeIf { it.isAttached }
    val origin = textOrigin?.takeIf { it.isAttached }
    val measured = layout
    val textSnapshot = measured?.layoutInput?.text?.text
    val fieldBounds = outer?.boundsInWindow()
    // The decoration origin stays in content coordinates as an outer ScrollState
    // clips the viewport. Visual transformations keep Foundation-native chrome.
    val bounds = if (origin != null && measured != null && fieldBounds != null && textSnapshot == value.text &&
        !value.selection.collapsed && value.composition == null && fieldBounds.width > 0f && fieldBounds.height > 0f
    ) {
        fun end(index: Int): Rect {
            val cursor = measured.getCursorRect(index)
            val rect = origin.localToWindow(cursor.topLeft)
            return Rect(rect, cursor.size)
        }
        selectionGeometry(end(value.selection.start), end(value.selection.end), fieldBounds)
    } else null
    val shown = !dragging && menuRequested && bounds != null
    val retained = remember { EditingBoundsRetention() }
    SideEffect { if (bounds != null) retained.bounds = bounds }
    val labels = options.labels
    fun selected(): AnnotatedString? = currentValue.takeUnless { it.selection.collapsed }?.let {
        it.annotatedString.subSequence(it.selection.min, it.selection.max)
    }
    fun closeExtras(items: List<GlasmioCascadingMenuItem>): List<GlasmioCascadingMenuItem> = items.map { item ->
        item.copy(children = closeExtras(item.children), onClick = item.onClick?.let { act ->
            { menuRequested = false; act() }
        })
    }
    val primary = buildList {
        if (!readOnly) add(GlasmioCascadingMenuItem(labels.cut, "scissors", enabled = bounds != null, onClick = {
            selected()?.let { clipboard.setText(it); currentChange(currentValue.replaceEditingRange(AnnotatedString(""))) }
            menuRequested = false
        }))
        add(GlasmioCascadingMenuItem(labels.copy, "document.on.document", enabled = bounds != null, onClick = {
            selected()?.let(clipboard::setText)
            menuRequested = false
        }))
        if (!readOnly) add(GlasmioCascadingMenuItem(labels.paste, "document.on.clipboard", onClick = {
            clipboard.getText()?.let { currentChange(currentValue.replaceEditingRange(it)) }
            menuRequested = false
        }))
    }
    val extras = listOf(GlasmioCascadingMenuItem(labels.selectAll, "square.dashed", onClick = {
        val latest = currentValue
        currentChange(latest.copy(selection = TextRange(0, latest.text.length)))
        overflow.reset()
    })) + closeExtras(options.extras)
    SideEffect {
        keyDispatch.dispatch = editKey@{ event ->
            if (event.type != KeyEventType.KeyDown) return@editKey false
            val context = event.key == Key.Menu || (event.key == Key.F10 && event.isShiftPressed)
            if (context && focused && !dragging && bounds != null) {
                overflow.openRoot(keyboard = true)
                overflow.moveKeyboard(overflow.keyboardItems(extras, primary), 1)
                menuRequested = true
                return@editKey true
            }
            if (event.key == Key.Escape && menuRequested) {
                if (overflow.keyboard && overflow.path.size <= 1) {
                    overflow.reset()
                    menuRequested = false
                } else if (!overflow.back()) menuRequested = false
                else if (overflow.keyboard) overflow.moveKeyboard(overflow.keyboardItems(extras, primary), 1)
                return@editKey true
            }
            if (!shown || !overflow.keyboard || !overflow.active) return@editKey false
            val items = overflow.keyboardItems(extras, primary)
            when (event.key) {
                Key.DirectionUp, Key.DirectionDown ->
                    overflow.moveKeyboard(items, if (event.key == Key.DirectionUp) -1 else 1)
                Key.Enter, Key.NumPadEnter -> {
                    val choice = items.getOrNull(overflow.keyboardIndex)?.takeIf { it.enabled } ?: return@editKey true
                    if (choice.children.isEmpty()) choice.onClick?.invoke()
                    else {
                        val prefix = if (overflow.path.size == 1) primary.size else 0
                        overflow.openChild(overflow.keyboardIndex - prefix)
                        overflow.moveKeyboard(overflow.keyboardItems(extras, primary), 1)
                    }
                }
                else -> return@editKey false
            }
            true
        }
    }
    (bounds ?: retained.bounds)?.let { anchor ->
        DesktopTextSelectionToolbar(
            anchor, primary, { menuRequested = false },
            additionalItems = extras,
            labels = labels, backdrop = options.backdrop, expanded = shown, ownsKeyboard = false, overflowState = overflow,
        )
    }
    if (lensPosition.isSpecified && fieldBounds != null) {
        val target = Offset(
            lensPosition.x.coerceIn(fieldBounds.left, fieldBounds.right),
            lensPosition.y.coerceIn(fieldBounds.top, fieldBounds.bottom),
        )
        val textWindowOrigin = origin?.localToWindow(Offset.Zero)
        val exactEditorProjection: (DrawScope.(Float, Offset) -> Unit)? =
            if (measured == null || textWindowOrigin == null || textSnapshot != value.text) null else {
                val highlight = if (value.selection.collapsed) null
                    else measured.getPathForRange(value.selection.min, value.selection.max)
                val paint: DrawScope.(Float, Offset) -> Unit = { zoom, samplePosition ->
                    val sample = samplePosition - textWindowOrigin
                    val translation = Offset(size.width * .5f, size.height * .5f) - sample * zoom
                    drawRect(loupeBackground)
                    withTransform({
                        translate(translation.x, translation.y)
                        scale(zoom, zoom, pivot = Offset.Zero)
                    }) {
                        if (highlight != null) drawPath(highlight, colors.accent.copy(alpha = .26f))
                        // Repaint the existing text layout; never shape a second text run or read the desktop.
                        drawText(measured)
                    }
                }
                paint
            }
        CompositionLocalProvider(LocalDesktopLoupeContent provides exactEditorProjection) {
            GlasmioMagnifier(
                visible = focused && dragging && bounds != null,
                sourcePosition = target, backdrop = options.backdrop,
                originSize = DpSize(28.dp, 20.dp), backgroundColor = loupeBackground,
            )
        }
    }
    return DesktopEditingBinding(editorModifier, { layout = it }, { textOrigin = it })
}

private class EditingBoundsRetention(var bounds: Rect? = null)
