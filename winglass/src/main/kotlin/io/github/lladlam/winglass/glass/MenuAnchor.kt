package io.github.lladlam.winglass.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

@Stable
class GlasmioMenuAnchorState {
    internal var liveBounds by mutableStateOf<Rect?>(null)
    internal var isAcquired by mutableStateOf(false)
    private var original: Rect? = null

    internal fun acquire() {
        original = liveBounds
        isAcquired = true
    }

    internal fun release() {
        original = null
        isAcquired = false
    }

    fun closeToOriginalCenter() {
        original?.let { liveBounds = it }
    }
}

@Composable
fun rememberGlasmioMenuAnchorState(): GlasmioMenuAnchorState = remember { GlasmioMenuAnchorState() }

fun Modifier.glasmioMenuAnchor(state: GlasmioMenuAnchorState): Modifier =
    onGloballyPositioned { state.liveBounds = it.boundsInWindow() }
