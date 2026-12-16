// Adapted from Glasmio c0c1950, copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuPanelMotionTest {
    private val bounds = Rect(63f, 109f, 313f, 297f)

    @Test
    fun horizontalDragKeepsGrowingOutsideThePanelAtAnyDensity() {
        val input = MenuPanelInput(Offset(188f, 140f), Offset(353f, 140f), bounds)
        assertEquals(Offset(125f, 0f), input.internalTranslation)
        val unit = menuPanelTarget(input.translation, input.internalTranslation, bounds.size, 0f, 0f, 1f)
        assertEquals(1.01f, unit.scale.x, 0.0001f)
        assertEquals(0.99f, unit.scale.y, 0.0001f)
        assertEquals(2.525f, unit.translation.x * unit.scale.x, 0.0001f)
        val dense = menuPanelTarget(input.translation * 3f, input.internalTranslation * 3f, bounds.size * 3f, 0f, 0f, 3f)
        assertEquals(unit.scale, dense.scale)
        assertEquals(unit.translation.x * 3f, dense.translation.x, 0.0001f)
    }

    @Test
    fun verticalPulseMirrorsTheAttachmentEdgeAndRetainsDriftDirection() {
        val size = Size(250f, 188f)
        val below = menuPanelTarget(Offset.Zero, Offset.Zero, size, 800f, 0f, 1f)
        val above = menuPanelTarget(Offset.Zero, Offset.Zero, size, 800f, 1f, 1f)
        assertEquals(0.98f, below.scale.x, 0.0001f)
        assertEquals(1.02f, above.scale.x, 0.0001f)
        assertEquals(2.24f, below.translation.y, 0.0001f)
        assertEquals(below.translation.y, above.translation.y, 0.0001f)
    }

    @Test
    fun movingAwayFromAnExternalTriggerDoesNotInvertThePanelFlex() {
        val input = MenuPanelInput(Offset(188f, 80f), Offset(188f, 60f), bounds)
        assertEquals(Offset.Zero, input.internalTranslation)
        val target = menuPanelTarget(input.translation, input.internalTranslation, bounds.size, 0f, 0f, 1f)
        assertEquals(-188f * 20f / 6000f, target.translation.y, 0.0001f)
    }

    @Test
    fun faceAndCornersFollowOneAffineTransformWhileSourceStaysAnchored() {
        val source = Rect(48f, 20f, 88f, 48f)
        val rest = io.github.lladlam.winglass.glass.LiquidMenuMorphFrame(
            Rect(20f, 60f, 220f, 160f), 24f, 24f, 1f, 1f, sourceLobe = source,
        )
        assertEquals(rest, elasticMenuFrame(rest, MenuPanelTransform(), 1f))
        val transform = MenuPanelTransform(Offset(1.1f, .9f), Offset(5f, -4f))
        val above = elasticMenuFrame(rest, transform, 1f)
        val below = elasticMenuFrame(rest, transform, 0f)
        assertEquals(source, above.sourceLobe)
        assertEquals(25.0f, above.bounds.left + 10f, .001f)
        assertEquals(156f, above.bounds.bottom, .001f)
        assertEquals(56f, below.bounds.top, .001f)
        assertEquals(26.4f, above.radiusX, .001f)
        assertEquals(21.6f, above.radiusY, .001f)
    }

    @Test
    fun activePaneOwnsAnOpenScrubAndParentRetakesAfterChildCloses() {
        val commits = mutableListOf<String>()
        val root = MenuPanelFlex(1f)
        val child = MenuPanelFlex(1f)
        val session = DesktopMenuDragSession(contains = { _, _ -> true }) { true }
        val parentRow = DesktopMenuDragSession.Row(panel = root) { commits += "parent" }
        val childRow = DesktopMenuDragSession.Row(panel = child) { commits += "child" }
        session.add(parentRow)
        session.add(childRow)
        session.addPanel(root)
        val token = Any()
        val origin = Offset(20f, 50f)
        session.acquire(token, origin = origin)
        session.move(token, Offset(30f, 60f))
        assertEquals(parentRow, session.hover)
        session.addPanel(child)
        session.move(token, Offset(40f, 70f))
        assertEquals(childRow, session.hover)
        assertEquals(origin, session.origin)
        session.removePanel(child)
        session.finish(token, Offset(30f, 60f))
        assertEquals(listOf("parent"), commits)
        assertEquals(null, session.origin)
        assertEquals(null, session.position)
    }
}
