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
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import io.github.lladlam.winglass.DesktopMenuAnchorPortal
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.ui.DesktopMenuDragSession
import io.github.lladlam.winglass.ui.GlasmioOverlayRegistry
import io.github.lladlam.winglass.ui.LocalOverlays
import io.github.lladlam.winglass.ui.desktopMenuAnchorGesture

/** Render the external menu only within its anchor's original in-window scene. */
internal data class MenuAnchorScene(
    val overlay: GlasmioOverlayRegistry, val backdrop: Backdrop, val root: LayoutCoordinates,
) {
    fun owns(source: Backdrop): Boolean {
        val coords = source.frame?.sourceCoordinates ?: return false
        return overlay.owns(root) && coords.isAttached && coords.findRootCoordinates() === root
    }
}

@Stable
class GlasmioMenuAnchorState {
    private data class Source(val bounds: Rect, val scene: MenuAnchorScene?, val foregroundOwner: Any?)
    private val sources = LinkedHashMap<Any, Source?>()
    private var liveScene by mutableStateOf<MenuAnchorScene?>(null)
    private var lastScene by mutableStateOf<MenuAnchorScene?>(null)
    private var liveForegroundOwner by mutableStateOf<Any?>(null)
    private var foregroundPortal by mutableStateOf<DesktopMenuAnchorPortal?>(null)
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
    internal fun place(key: Any, bounds: Rect, scene: MenuAnchorScene? = null, foregroundOwner: Any? = null) {
        if (key !in sources) return
        sources[key] = bounds.takeIf { it.isFinite && !it.isEmpty }?.let { Source(it, scene, foregroundOwner) }
        publish()
    }
    internal fun unbind(key: Any) {
        if (key in sources) { sources.remove(key); publish() }
    }

    private fun publish() {
        // A departing page may still get late layout callbacks while the incoming
        // page owns the menu button. Last attachment wins, not last callback.
        val source = sources.values.lastOrNull()
        liveBounds = source?.bounds
        liveScene = source?.scene
        liveForegroundOwner = source?.foregroundOwner
        if (isAcquired) liveBounds?.let { bounds ->
            if (original == null) original = bounds
            lastUsable = bounds
            lastScene = source?.scene
        }
    }

    internal fun acquire(owner: Any) {
        if (acquiredBy === owner) return
        dragOwner?.takeUnless { it === owner }?.let { setDragEnabled(it, false) }
        acquiredBy = owner
        foregroundPortal = null
        original = liveBounds
        lastUsable = liveBounds
        lastScene = liveScene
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
        foregroundPortal = null
        original = null
        lastUsable = null
        lastScene = null
        stayAtOriginal = false
    }

    internal fun renderBounds(open: Boolean): Rect? =
        if (!open && stayAtOriginal) original ?: liveBounds ?: lastUsable else liveBounds ?: lastUsable

    internal fun renderScene(): MenuAnchorScene? = liveScene ?: lastScene

    internal fun ownsForeground(owner: Any): Boolean = liveForegroundOwner === owner

    internal fun foregroundPortalFor(owner: Any): DesktopMenuAnchorPortal? =
        foregroundPortal.takeIf { ownsForeground(owner) }

    internal fun setForegroundPortal(menuOwner: Any, portal: DesktopMenuAnchorPortal?) {
        if (acquiredBy === menuOwner) foregroundPortal = portal
    }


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


/** Header groups share this key with their glyph-only drawing modifier. */
@Composable
internal fun Modifier.glasmioHeaderMenuAnchor(
    state: GlasmioMenuAnchorState,
    foregroundOwner: Any,
    onOpenMenu: () -> Unit,
    pressChanged: (androidx.compose.ui.geometry.Offset?) -> Unit,
): Modifier = then(GlasmioMenuAnchorElement(state, foregroundOwner))
    .desktopMenuAnchorGesture(state.dragSession, onOpenMenu, true, pressChanged)

private data class GlasmioMenuAnchorElement(val state: GlasmioMenuAnchorState, val foregroundOwner: Any? = null) :
    ModifierNodeElement<GlasmioMenuAnchorNode>() {
    override fun create() = GlasmioMenuAnchorNode(state, foregroundOwner)
    override fun update(node: GlasmioMenuAnchorNode) = node.update(state, foregroundOwner)
    override fun InspectorInfo.inspectableProperties() {
        name = "glasmioMenuAnchor"
        properties["state"] = state
    }
}

private class GlasmioMenuAnchorNode(private var state: GlasmioMenuAnchorState, private var foregroundOwner: Any?) :
    Modifier.Node(), GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode, ObserverModifierNode {
    private var coordinates: LayoutCoordinates? = null

    override fun onAttach() { state.bind(this) }
    override fun onDetach() { state.unbind(this); coordinates = null }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        publish()
    }

    override fun onObservedReadsChanged() { if (isAttached) publish() }

    private fun publish() {
        val coords = coordinates?.takeIf { it.isAttached } ?: return
        var host: GlasmioOverlayRegistry? = null
        var source: Backdrop? = null
        observeReads {
            host = currentValueOf(LocalOverlays)
            source = currentValueOf(LocalBlurBackdrop)
        }
        val scene = host?.let { overlay -> source?.let { MenuAnchorScene(overlay, it, coords.findRootCoordinates()) } }
        state.place(this, coords.boundsInWindow(), scene, foregroundOwner)
    }

    fun update(next: GlasmioMenuAnchorState, owner: Any?) {
        if (state === next) {
            if (foregroundOwner === owner) return
            foregroundOwner = owner
            if (isAttached) publish()
            return
        }
        if (isAttached) state.unbind(this)
        state = next
        foregroundOwner = owner
        if (isAttached) {
            state.bind(this)
            publish()
        }
    }
}
