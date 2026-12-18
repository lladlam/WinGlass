package io.github.lladlam.winglass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

internal class OverlayEntry(
    val canOwnFocus: () -> Boolean,
    val draw: @Composable BoxScope.(Boolean) -> Unit,
)
/** A composable overlay destination cannot be borrowed across independent roots. */
internal class GlasmioOverlayRegistry {
    val entries = mutableStateListOf<OverlayEntry>()
    private var coordinates: LayoutCoordinates? = null

    fun place(value: LayoutCoordinates) { coordinates = value }
    fun owns(root: LayoutCoordinates): Boolean {
        val owner = coordinates ?: return false
        return owner.isAttached && root.isAttached && owner.findRootCoordinates() === root
    }
}

internal val LocalOverlays = staticCompositionLocalOf<GlasmioOverlayRegistry?> { null }

@Composable
internal fun hasGlasmioOverlayHost(): Boolean = LocalOverlays.current != null

@Composable
internal fun GlasmioOverlayHost(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    val overlays = remember { GlasmioOverlayRegistry() }
    CompositionLocalProvider(LocalOverlays provides overlays) {
        Box(modifier.onGloballyPositioned(overlays::place), propagateMinConstraints = true) {
            content()
            val mounted = overlays.entries.toList()
            // An exiting submenu stays mounted while its glass morph settles,
            // and non-interactive overlays (e.g. a magnifier) can sit above a menu.
            // They must not prevent the next active pane from reclaiming keyboard focus.
            val focusOwner = mounted.lastOrNull { it.canOwnFocus() }
            mounted.forEach { entry ->
                key(entry) { Box(Modifier.matchParentSize()) { entry.draw(this, entry === focusOwner) } }
            }
        }
    }
}

/** Presents in the same Compose scene so the panel samples the live page underneath. */
@Composable
internal fun GlasmioOverlay(
    dismiss: (() -> Unit)?,
    pane: String = "",
    dismissOnEscape: Boolean = true,
    dismissOnOutsideClick: Boolean = dismiss != null,
    dim: Color = Color.Transparent,
    onEscapeDismiss: (() -> Unit)? = null,
    containTabFocus: Boolean = false,
    initialFocusRequester: FocusRequester? = null,
    destination: GlasmioOverlayRegistry? = LocalOverlays.current,
    content: @Composable BoxScope.() -> Unit,
) {
    val overlays = destination
    val currentContent by rememberUpdatedState(content)
    val currentDismiss by rememberUpdatedState(dismiss)
    val currentDim by rememberUpdatedState(dim)
    val currentPane by rememberUpdatedState(pane)
    val escape by rememberUpdatedState(dismissOnEscape)
    val escapeDismiss by rememberUpdatedState(onEscapeDismiss)
    val containTab by rememberUpdatedState(containTabFocus)
    val initialFocus by rememberUpdatedState(initialFocusRequester)
    val outside by rememberUpdatedState(dismissOnOutsideClick)
    val locals by rememberUpdatedState(currentCompositionLocalContext)
    if (overlays == null) {
        Popup(
            onDismissRequest = currentDismiss,
            properties = PopupProperties(focusable = currentDismiss != null, dismissOnBackPress = escape && escapeDismiss == null),
        ) {
            OverlayPane(currentDismiss, currentPane, escape, outside, currentDim, true, escapeDismiss, containTab, initialFocus, currentContent)
        }
    } else {
        val entry = remember(overlays) {
            OverlayEntry(canOwnFocus = { currentDismiss != null }) { ownsFocus ->
                CompositionLocalProvider(locals) {
                    OverlayPane(currentDismiss, currentPane, escape, outside, currentDim, ownsFocus, escapeDismiss, containTab, initialFocus, currentContent)
                }
            }
        }
        DisposableEffect(overlays, entry) {
            overlays.entries.add(entry)
            onDispose { overlays.entries.remove(entry) }
        }
    }
}

@Composable
private fun OverlayPane(
    dismiss: (() -> Unit)?,
    pane: String,
    dismissOnEscape: Boolean,
    dismissOnOutsideClick: Boolean,
    dim: Color,
    ownsFocus: Boolean,
    onEscapeDismiss: (() -> Unit)?,
    containTabFocus: Boolean,
    initialFocusRequester: FocusRequester?,
    content: @Composable BoxScope.() -> Unit,
) {
    val focus = remember { FocusRequester() }
    val onDismiss by rememberUpdatedState(dismiss)
    val onEscape by rememberUpdatedState(onEscapeDismiss)
    val focusModifier = if (dismiss == null || !ownsFocus) Modifier else {
        Modifier.focusRequester(focus)
            .then(if (containTabFocus) Modifier.focusProperties {
                // The initial target is the pane itself; leaving this target
                // backwards does not pass the parent's descendant exit hook.
                previous = FocusRequester.Cancel
                onExit = {
                    // Keep sequential keyboard navigation in the active modal.
                    // Explicit focus requests from a newly opened pane still work.
                    if (requestedFocusDirection == FocusDirection.Next ||
                        requestedFocusDirection == FocusDirection.Previous) cancelFocusChange()
                }
            } else Modifier)
            .onPreviewKeyEvent {
                if (dismissOnEscape && it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                    (onEscape ?: onDismiss)?.invoke()
                    true
                } else false
            }
            .focusable()
    }
    Box(
        Modifier.fillMaxSize().then(focusModifier).semantics {
            if (pane.isNotEmpty()) paneTitle = pane
        },
    ) {
        if (dismiss != null) {
            Box(
                Modifier.matchParentSize().background(dim).pointerInput(dismissOnOutsideClick) {
                    detectTapGestures { if (dismissOnOutsideClick) onDismiss?.invoke() }
                },
            )
        }
        content()
    }
    if (dismiss != null && ownsFocus) {
        LaunchedEffect(focus, initialFocusRequester) {
            // The focus owner decides between the pane and its opted-in field
            // once, rather than letting two mount effects steal from each other.
            if (initialFocusRequester?.requestFocus(FocusDirection.Enter) != true) {
                focus.requestFocus()
            }
        }
    }
}

internal fun Modifier.blockOutsideTap(): Modifier = pointerInput(Unit) { detectTapGestures {} }
