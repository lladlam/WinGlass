package io.github.lladlam.winglass.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import io.github.lladlam.winglass.ui.DesktopMenuDragSession
import io.github.lladlam.winglass.ui.desktopMenuAnchorGesture

@Stable
class GlasmioMenuAnchorState {
    private val sources = LinkedHashMap<Any, Rect?>()
    internal var liveBounds by mutableStateOf<Rect?>(null)
        private set
    private var acquiredBy by mutableStateOf<Any?>(null)
    private var dragOwner: Any? = null
    internal val dragSession = DesktopMenuDragSession { dragOwner != null }
    internal val isAcquired: Boolean get() = acquiredBy != null
    private var original by mutableStateOf<Rect?>(null)
    private var lastUsable by mutableStateOf<Rect?>(null)
    private var stayAtOriginal by mutableStateOf(false)

    internal fun bind(key: Any) { sources[key] = null; publish() }
    internal fun place(key: Any, bounds: Rect) {
        if (key !in sources) return
        sources[key] = bounds.takeIf { it.isFinite && !it.isEmpty }
        publish()
    }
    internal fun unbind(key: Any) {
        if (key in sources) { sources.remove(key); publish() }
    }

    private fun publish() {
        // A departing page may still get late layout callbacks while the incoming
        // page owns the menu button. Last attachment wins, not last callback.
        liveBounds = sources.values.lastOrNull()
        if (isAcquired) liveBounds?.let { bounds ->
            if (original == null) original = bounds
            lastUsable = bounds
        }
    }

    internal fun acquire(owner: Any) {
        if (acquiredBy === owner) return
        dragOwner?.takeUnless { it === owner }?.let { setDragEnabled(it, false) }
        acquiredBy = owner
        original = liveBounds
        lastUsable = liveBounds
        stayAtOriginal = false
    }

    internal fun setDragEnabled(owner: Any, enabled: Boolean) {
        if (enabled && acquiredBy === owner) {
            dragOwner = owner
        } else if (!enabled && dragOwner === owner) {
            dragOwner = null
            dragSession.cancel()
        }
    }

    internal fun release(owner: Any) {
        setDragEnabled(owner, false)
        if (acquiredBy !== owner) return
        acquiredBy = null
        original = null
        lastUsable = null
        stayAtOriginal = false
    }

    internal fun renderBounds(open: Boolean): Rect? =
        if (!open && stayAtOriginal) original ?: liveBounds ?: lastUsable else liveBounds ?: lastUsable

    /** Change only the in-flight closing geometry; never mutate the current placement. */
    fun closeToOriginalCenter() {
        if (isAcquired) stayAtOriginal = true
    }
}

@Composable
fun rememberGlasmioMenuAnchorState(): GlasmioMenuAnchorState = remember { GlasmioMenuAnchorState() }

fun Modifier.glasmioMenuAnchor(state: GlasmioMenuAnchorState): Modifier = then(GlasmioMenuAnchorElement(state))

/** A held touch or stylus may choose a menu item without starting a second gesture. */
@Composable
fun Modifier.glasmioMenuAnchor(state: GlasmioMenuAnchorState, onOpenMenu: (() -> Unit)?): Modifier =
    if (onOpenMenu == null) glasmioMenuAnchor(state) else glasmioMenuAnchor(state, false, onOpenMenu)

/** Mouse long holds are opt-in so that desktop buttons keep their ordinary click behavior. */
@Composable
fun Modifier.glasmioMenuAnchor(
    state: GlasmioMenuAnchorState,
    mouseLongPress: Boolean,
    onOpenMenu: () -> Unit,
): Modifier = glasmioMenuAnchor(state).desktopMenuAnchorGesture(state.dragSession, onOpenMenu, mouseLongPress)


private data class GlasmioMenuAnchorElement(val state: GlasmioMenuAnchorState) : ModifierNodeElement<GlasmioMenuAnchorNode>() {
    override fun create() = GlasmioMenuAnchorNode(state)
    override fun update(node: GlasmioMenuAnchorNode) = node.update(state)
    override fun InspectorInfo.inspectableProperties() {
        name = "glasmioMenuAnchor"
        properties["state"] = state
    }
}

private class GlasmioMenuAnchorNode(private var state: GlasmioMenuAnchorState) :
    Modifier.Node(), GlobalPositionAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null

    override fun onAttach() { state.bind(this) }
    override fun onDetach() { state.unbind(this); coordinates = null }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        state.place(this, coordinates.boundsInWindow())
    }
    fun update(next: GlasmioMenuAnchorState) {
        if (state === next) return
        if (isAttached) state.unbind(this)
        state = next
        if (isAttached) {
            state.bind(this)
            coordinates?.takeIf { it.isAttached }?.let { state.place(this, it.boundsInWindow()) }
        }
    }
}
