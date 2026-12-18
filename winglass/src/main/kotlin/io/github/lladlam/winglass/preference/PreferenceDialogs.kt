// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.preference

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import io.github.lladlam.winglass.core.glasmioString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.ui.GlasmioAlertButtonRole
import io.github.lladlam.winglass.ui.GlasmioAlertButtonSpec
import io.github.lladlam.winglass.ui.GlasmioAlertDialog
import io.github.lladlam.winglass.ui.GlasmioAlertFieldGroup
import io.github.lladlam.winglass.ui.GlasmioAlertTextField
import io.github.lladlam.winglass.ui.LocalGlasmioAlertInitialFocus

@Composable
internal fun PreferenceListDialog(
    visible: Boolean,
    title: @Composable () -> Unit,
    onDismiss: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    GlasmioAlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "",
        titleContent = title,
        buttons = listOf(
            GlasmioAlertButtonSpec(
                glasmioString("cancel"),
                onDismiss,
                GlasmioAlertButtonRole.Cancel,
            ),
        ),
    ) {
        LazyColumn(Modifier.heightIn(max = 340.dp), content = content)
    }
}

@Composable
internal fun PreferenceTextFieldDialog(
    visible: Boolean,
    title: @Composable () -> Unit,
    initialTextFieldValue: TextFieldValue,
    singleLine: Boolean,
    isInputValid: (String) -> Boolean,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // The caller's persisted value initializes a separate draft for this dialog session.
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(initialTextFieldValue)
    }
    var submitted by remember { mutableStateOf(false) }
    var sessionWasVisible by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    SideEffect {
        if (!visible) sessionWasVisible = false
    }
    fun submit() {
        if (visible && !submitted && isInputValid(value.text)) {
            submitted = true
            onDone(value.text)
            onDismiss()
        }
    }
    CompositionLocalProvider(LocalGlasmioAlertInitialFocus provides focus) {
        GlasmioAlertDialog(
            visible = visible,
            onDismissRequest = onDismiss,
            title = "",
            titleContent = title,
            buttons = listOf(
                GlasmioAlertButtonSpec(
                    glasmioString("cancel"),
                    onDismiss,
                    GlasmioAlertButtonRole.Cancel,
                ),
                GlasmioAlertButtonSpec(
                    glasmioString("ok"),
                    ::submit,
                    enabled = isInputValid(value.text) && (!visible || !submitted),
                ),
            ),
        ) {
            GlasmioAlertFieldGroup {
                GlasmioAlertTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.focusRequester(focus),
                    singleLine = singleLine,
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (singleLine) ImeAction.Done else ImeAction.Default,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            }
            LaunchedEffect(visible) {
                if (visible) {
                    if (!sessionWasVisible) {
                        value = initialTextFieldValue
                        submitted = false
                        sessionWasVisible = true
                    }
                }
            }
        }
    }
}
