package io.github.lladlam.winglass.glass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.GlassWorkingPrecision
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.ui.GlasmioOverlayRegistry
import java.lang.reflect.Proxy
import kotlin.test.*

class MenuAnchorSceneTest {
    @Test fun aMenuCannotBorrowAFrameOrOverlayFromAnotherRoot() {
        val root = coords()
        val otherRoot = coords()
        val registry = GlasmioOverlayRegistry().apply { place(coords(root)) }
        val original = backdrop(coords(root))
        val scene = MenuAnchorScene(registry, original, root)
        assertTrue(scene.owns(original))
        assertFalse(scene.owns(backdrop(coords(otherRoot))))
        registry.place(coords(otherRoot))
        assertFalse(scene.owns(original))
    }

    @Test fun lostTriggerCanFinishInItsOwnSceneButNotInADetachedHost() {
        var attached = true
        val root = coords()
        val registry = GlasmioOverlayRegistry().apply { place(coords(root) { attached }) }
        val backdrop = backdrop(coords(root))
        val scene = MenuAnchorScene(registry, backdrop, root)
        val state = GlasmioMenuAnchorState()
        val trigger = Any()
        val owner = Any()
        state.bind(trigger)
        state.place(trigger, Rect(0f, 0f, 40f, 40f), scene)
        state.acquire(owner)
        state.unbind(trigger)
        assertSame(scene, state.renderScene())
        assertTrue(scene.owns(backdrop))
        attached = false
        assertFalse(scene.owns(backdrop))
        state.release(owner)
        assertNull(state.renderScene())
    }

    private fun backdrop(coords: LayoutCoordinates) =
        Backdrop(BackdropFrame(GlassWorkingPrecision.Sdr8).apply { sourceCoordinates = coords })

    // The registry depends only on attachment and parent identity, not measure or rendering.
    private fun coords(parent: LayoutCoordinates? = null, attached: () -> Boolean = { true }): LayoutCoordinates =
        Proxy.newProxyInstance(LayoutCoordinates::class.java.classLoader, arrayOf(LayoutCoordinates::class.java)) { p, m, a ->
            when (m.name) {
                "isAttached", "getIsAttached" -> attached()
                "getParentLayoutCoordinates", "getParentCoordinates" -> parent
                "hashCode" -> System.identityHashCode(p)
                "equals" -> p === a?.firstOrNull()
                else -> error("Unexpected coordinate query: ${m.name}")
            }
        } as LayoutCoordinates
}
