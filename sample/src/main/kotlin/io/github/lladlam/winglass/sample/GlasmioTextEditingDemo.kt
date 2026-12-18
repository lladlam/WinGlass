package io.github.lladlam.winglass.sample

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.glass.LocalBlurBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.scaffold.GlasmioPinnedPage
import io.github.lladlam.winglass.scaffold.rememberGlasmioHeaderScrollEdgeState
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.ui.GlasmioAlertButtonSpec
import io.github.lladlam.winglass.ui.GlasmioAlertDialog
import io.github.lladlam.winglass.ui.GlasmioAlertFieldGroup
import io.github.lladlam.winglass.ui.GlasmioAlertTextField
import io.github.lladlam.winglass.ui.GlasmioCascadingMenuItem
import io.github.lladlam.winglass.ui.GlasmioEditableText
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioTextSelectionMenu
import io.github.lladlam.winglass.ui.GlasmioTextSelectionHost
import io.github.lladlam.winglass.ui.GlasmioTextSelectionLabels

@Composable
internal fun rememberGlasmioEditingDocument(): MutableState<TextFieldValue> =
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("Hello World")) }

@Composable
internal fun GlasmioTextEditingPage(title: String, onBack: () -> Unit, document: MutableState<TextFieldValue>) {
    val colors = LocalGlassColors.current
    val scroll = rememberScrollState()
    val edge = rememberGlasmioHeaderScrollEdgeState(scroll)
    GlasmioPinnedPage(
        title = title,
        scrollBarState = scroll,
        onNavigateBack = onBack,
        backgroundColor = if (colors.isDark) Color.Black else Color.White,
        topBarBlurProgressProvider = { edge.value },
    ) { padding ->
        GlasmioTextEditingDemo(
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            scroll = scroll,
            fillViewport = true,
            document = document,
        )
    }
}

/** Glasmio c0c1950 TextEditingDemo (Apache-2.0), using the desktop clipboard.
 * Native Foundation owns the selection; the themed toolbar follows that selection.
 */
@Suppress("DEPRECATION")
@Composable
internal fun GlasmioTextEditingDemo(
    modifier: Modifier = Modifier.fillMaxWidth(),
    scroll: ScrollState = rememberScrollState(),
    fillViewport: Boolean = false,
    document: MutableState<TextFieldValue> = rememberGlasmioEditingDocument(),
) {
    val colors = LocalGlassColors.current
    val clipboard = LocalClipboardManager.current
    val backdrop = LocalBlurBackdrop.current
    val value = document
    val extensions = textEditingDemoActions(value, backdrop)
    var commandBounds by remember { mutableStateOf<Rect?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    val selected = !value.value.selection.collapsed
    fun replaceSelection(plain: String) {
        val current = value.value
        val range = current.selection
        value.value = TextFieldValue(buildAnnotatedString {
            append(current.annotatedString.subSequence(0, range.min))
            append(plain)
            append(current.annotatedString.subSequence(range.max, current.text.length))
        }, TextRange(range.min + plain.length))
    }

    fun copySelection() {
        val current = value.value
        if (!current.selection.collapsed) clipboard.setText(current.annotatedString.subSequence(current.selection.min, current.selection.max))
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Desktop fallback remains reachable without a text selection or touch gesture.
        GlasmioButton(
            onClick = { showMenu = true },
            modifier = Modifier.onGloballyPositioned { commandBounds = it.boundsInWindow() },
        ) { Text("Edit Menu") }
        val viewport = if (fillViewport) Modifier.fillMaxWidth().weight(1f)
            else Modifier.fillMaxWidth().height(320.dp).background(if (colors.isDark) Color.Black else Color.White)
        val field = if (fillViewport) Modifier.fillMaxSize().portObservedScroll(scroll) else Modifier.fillMaxWidth()
        GlasmioTextSelectionHost(
            modifier = viewport,
            labels = GlasmioTextSelectionLabels(),
            additionalItems = extensions.items,
            backdrop = backdrop,
        ) {
            GlasmioEditableText(
                value = value.value,
                onValueChange = { value.value = preserveUneditedAnnotations(value.value, it) },
                scrollState = scroll,
                textStyle = IosTypography.body.copy(color = colors.content, lineHeight = 20.sp),
                singleLine = false,
                modifier = field.padding(horizontal = 4.dp, vertical = 16.dp)
                    .semantics { contentDescription = "Editable text" },
            )
        }
    }
    commandBounds?.let { bounds ->
        // Only clipboard capabilities supported by the actual desktop host are surfaced.
        val primary = listOf(
            GlasmioCascadingMenuItem("Cut", "scissors", enabled = selected, onClick = {
                copySelection()
                replaceSelection("")
                showMenu = false
            }),
            GlasmioCascadingMenuItem("Copy", "document.on.clipboard", enabled = selected, onClick = {
                copySelection()
                showMenu = false
            }),
            GlasmioCascadingMenuItem("Paste", "document.on.clipboard", onClick = {
                clipboard.getText()?.text?.let(::replaceSelection)
                showMenu = false
            }),
        )
        val selectAll = GlasmioCascadingMenuItem("Select All", enabled = value.value.text.isNotEmpty(), onClick = {
            value.value = value.value.copy(selection = TextRange(0, value.value.text.length))
        })
        GlasmioTextSelectionMenu(
            selectionBounds = bounds, primaryActions = primary, onDismiss = { showMenu = false },
            additionalItems = listOf(selectAll) + extensions.items.closeAfterAction { showMenu = false },
            backdrop = backdrop, expanded = showMenu,
        )
    }
    extensions.dialog()
}

private fun List<GlasmioCascadingMenuItem>.closeAfterAction(close: () -> Unit): List<GlasmioCascadingMenuItem> =
    map { item ->
        item.copy(
            children = item.children.closeAfterAction(close),
            onClick = item.onClick?.let { run -> { close(); run() } },
        )
    }

private class TextEditingDemoActions(
    val items: List<GlasmioCascadingMenuItem>,
    val dialog: @Composable () -> Unit,
)

/** Sample extensions edit the same selected range as Foundation's clipboard commands. */
@Composable
@Suppress("DEPRECATION")
private fun textEditingDemoActions(value: MutableState<TextFieldValue>, backdrop: Backdrop): TextEditingDemoActions {
    val clipboard = LocalClipboardManager.current
    val accent = LocalGlassColors.current.accent
    var linkSelection by remember { mutableStateOf(TextRange.Zero) }
    var linkDialogVisible by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf(TextFieldValue("https://example.com")) }
    fun replace(replacement: String) {
        val current = value.value
        val start = current.selection.min
        val end = current.selection.max
        value.value = TextFieldValue(buildAnnotatedString {
            append(current.annotatedString.subSequence(0, start))
            append(replacement)
            append(current.annotatedString.subSequence(end, current.text.length))
        }, TextRange(start + replacement.length))
    }
    val actions = remember(value, clipboard) {
        fun selected() = value.value.let { it.text.substring(it.selection.min, it.selection.max) }
        listOf(
            GlasmioCascadingMenuItem("Paste and Match\nStyle", "document.on.clipboard", onClick = {
                clipboard.getText()?.text?.let(::replace)
            }),
            GlasmioCascadingMenuItem("Add Link", "link", onClick = {
                linkSelection = value.value.selection
                linkDialogVisible = true
            }),
            GlasmioCascadingMenuItem("Replace…", "character.cursor.ibeam", separatorBefore = true, children = listOf(
                GlasmioCascadingMenuItem("Hello", onClick = { replace("Hello") }),
                GlasmioCascadingMenuItem("Welcome", onClick = { replace("Welcome") }),
            )),
            GlasmioCascadingMenuItem("Writing Tools", "pencil.and.scribble", children = listOf(
                GlasmioCascadingMenuItem("UPPERCASE", onClick = { replace(selected().uppercase()) }),
                GlasmioCascadingMenuItem("lowercase", onClick = { replace(selected().lowercase()) }),
            )),
            GlasmioCascadingMenuItem("AutoFill", "keyboard", children = listOf(
                GlasmioCascadingMenuItem("Name", onClick = { replace("Alex") }),
                GlasmioCascadingMenuItem("Email", onClick = { replace("alex@example.com") }),
            )),
        )
    }
    val dialog: @Composable () -> Unit = {
        GlasmioAlertDialog(
            visible = linkDialogVisible,
            onDismissRequest = { linkDialogVisible = false },
            title = "Add Link",
            backdrop = backdrop,
            buttons = listOf(
                GlasmioAlertButtonSpec("Cancel", { linkDialogVisible = false }),
                GlasmioAlertButtonSpec("Done", {
                    val current = value.value
                    val target = linkSelection.min.coerceIn(0, current.text.length)..linkSelection.max.coerceIn(0, current.text.length)
                    value.value = current.copy(annotatedString = AnnotatedString.Builder(current.annotatedString).apply {
                        addStringAnnotation("URL", link.text, target.first, target.last)
                        addStyle(SpanStyle(color = accent, textDecoration = TextDecoration.Underline), target.first, target.last)
                    }.toAnnotatedString())
                    linkDialogVisible = false
                }),
            ),
        ) {
            GlasmioAlertFieldGroup {
                GlasmioAlertTextField(link, { link = it }, placeholder = "URL")
            }
        }
    }
    return TextEditingDemoActions(actions, dialog)
}
