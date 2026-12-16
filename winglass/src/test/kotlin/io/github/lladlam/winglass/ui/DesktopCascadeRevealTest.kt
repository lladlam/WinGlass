package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.*
import org.junit.Test

class DesktopCascadeRevealTest {
    private val source = Rect(22f, 306f, 310f, 344f)

    @Test fun expandsInPlaceFromSourceRowInsteadOfMovingBesideIt() {
        val destination = desktopCascadeBounds(source, Size(900f, 650f), 135f, 10f, 12f)
        assertEquals(Rect(12f, 296f, 320f, 431f), destination)
        assertEquals(source.inflate(10f),
            cascadeRevealFrame(source,destination,0f,0f,1f,.5f,10f,32f).bounds)
        assertEquals(destination,
            cascadeRevealFrame(source,destination,1f,1f,0f,.5f,10f,32f).bounds)
    }

    @Test fun keepsNearEdgeSubmenuInSafeViewportWithoutRightLeftFallback() {
        val right = Rect(279f, 400f, 477f, 438f)
        val left = Rect(3f, 400f, 201f, 438f)
        val area = Size(480f, 460f)
        val a = desktopCascadeBounds(right, area, 700f, 10f, 12f)
        val b = desktopCascadeBounds(left, area, 700f, 10f, 12f)
        assertEquals(468f, a.right, .001f)
        assertEquals(12f, b.left, .001f)
        assertEquals(a.width, b.width, .001f)
        assertEquals(448f, a.bottom, .001f)
        assertEquals(12f, b.top, .001f)
    }

    @Test fun rearPaneLosesThreePercentGeometryAndHalfContentButNotOutgoingGlass() {
        var progress = 1f
        val visual = MenuStackVisual { progress }
        val morph = io.github.lladlam.winglass.glass.LiquidMenuMorphFrame(
            source, 20f, 20f, 1f, 1f, sourceLobe = Rect(2f, 3f, 20f, 23f),
        )
        val rear = visual.frame(morph)
        assertEquals(.97f * source.width, rear.bounds.width, .001f)
        assertEquals(source.top, rear.bounds.top, .001f)
        assertEquals(source.center.x, rear.bounds.center.x, .001f)
        assertEquals(morph.sourceLobe, rear.sourceLobe)
        assertEquals(.5f, visual.contentAlpha, .001f)
        progress = 0f
        assertEquals(morph, visual.frame(morph))
        assertEquals(1f, visual.contentAlpha, .001f)
    }

    @Test fun childSelectionDoesNotOwnRowsBeforeRevealOrAfterCloseAndReusesHeading() {
        val stage = DesktopCascadeStage()
        val selected = CascadeSelection(2, "Sort By", source)
        stage.show(selected)
        assertFalse(stage.interactive)
        stage.headingPlaced = true
        stage.geometry = .96f
        assertTrue(stage.interactive)
        stage.close()
        assertFalse(stage.interactive)
        assertEquals(selected, stage.selected)
        stage.show(selected)
        assertTrue(stage.headingPlaced)
        assertTrue(stage.interactive)
        stage.close()
        stage.detach()
        assertNull(stage.selected)
        assertFalse(stage.headingPlaced)
    }
}
