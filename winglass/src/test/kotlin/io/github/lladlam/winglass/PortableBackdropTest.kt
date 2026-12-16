package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform
import io.github.lladlam.winglass.glass.render.backdrops.CombinedBackdrop
import io.github.lladlam.winglass.glass.render.drawBackdropFrame
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PortableBackdropTest {
    @Test fun compositeSamplesAreBlendedInSourceOrder() {
        val circles = object : Backdrop() {
            override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
                Paint().use { p ->
                    p.color = 0x800000ff.toInt()
                    drawContext.canvas.skiaCanvas.drawRect(org.jetbrains.skia.Rect.makeLTRB(2f,0f,4f,4f), p)
                }
            }
        }
        val order = CombinedBackdrop(listOf(Solid(0xffff0000.toInt()), circles))
        assertEquals(0xffff0000.toInt(), paint(order, 0))
        val mixed = paint(order, 3)
        assertEquals(255, mixed ushr 24)
        val red = mixed ushr 16 and 255
        val blue = mixed and 255
        assertTrue(red in 126..129 && blue in 126..129)
        assertEquals(0xffff0000.toInt(), paint(CombinedBackdrop(listOf(circles, Solid(0xffff0000.toInt()))), 3))
    }

    @Test fun detachingCompositeObserverRemovesEverySource() {
        val a = Observable()
        val b = Observable()
        var heard = 0
        val cleanup = CombinedBackdrop(listOf(a,b)).observeSourceChanges { heard++ }
        a.fire(); b.fire()
        assertEquals(2, heard)
        cleanup()
        a.fire(); b.fire()
        assertEquals(2, heard)
    }

    @Test fun onlyExplicitCrossWindowSourceReadsItsOwnAppSnapshot() {
        val source = Coordinates(Offset(104f, 42f))
        val consumer = Coordinates(Offset(102f, 42f))
        assertNull(backdropTransform(source, consumer, crossWindow = false))
        assertEquals(Offset(2f,0f), assertNotNull(backdropTransform(source, consumer, crossWindow = true)).map(Offset.Zero))
        assertNull(backdropTransform(source, Coordinates(Offset.Zero, false), crossWindow = true))
        val frame = BackdropFrame()
        try {
            frame.sourceCoordinates = source
            val plane = frame.bufferFor(4,4)
            plane.canvas.clear(0xff70a0c0.toInt())
            frame.shader = plane.makeImageSnapshot().use {
                it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }
            fun sourceFor(allowed: Boolean) = object : Backdrop() {
                override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
                    drawBackdropFrame(frame, coordinates, allowed)
                }
            }
            assertEquals(0, paint(sourceFor(false), 3, consumer))
            assertEquals(0, paint(sourceFor(true), 0, consumer))
            assertEquals(0xff70a0c0.toInt(), paint(sourceFor(true), 3, consumer))
        } finally { frame.releaseBuffer() }
    }

    private fun paint(backdrop: Backdrop, x: Int, coordinates: LayoutCoordinates? = null): Int {
        return Surface.makeRasterN32Premul(4,4).use { pixels ->
            val density = Density(1f)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, pixels.canvas.asComposeCanvas(), Size(4f,4f)) {
                with(backdrop) { drawBackdrop(density, coordinates, null) }
            }
            pixels.makeImageSnapshot().use { image ->
                Bitmap.makeFromImage(image).use { bitmap -> bitmap.getColor(x,2) }
            }
        }
    }

    private class Solid(val color: Int) : Backdrop() {
        override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
            Paint().use { p ->
                p.color = color
                drawContext.canvas.skiaCanvas.drawRect(org.jetbrains.skia.Rect.makeWH(size.width, size.height), p)
            }
        }
    }

    private class Observable : Backdrop() {
        private val observers = mutableListOf<() -> Unit>()
        override fun observeSourceChanges(observer: () -> Unit): () -> Unit {
            observers += observer
            return { observers -= observer }
        }
        fun fire() { observers.forEach { it() } }
    }

    private class Coordinates(val offset: Offset, override val isAttached: Boolean = true) : LayoutCoordinates {
        override val size = IntSize(4,4)
        override val parentLayoutCoordinates: LayoutCoordinates? = null
        override val parentCoordinates: LayoutCoordinates? = null
        override val providedAlignmentLines: Set<AlignmentLine> = emptySet()
        override fun localToWindow(relativeToLocal: Offset) = relativeToLocal
        override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow
        override fun localToRoot(relativeToLocal: Offset) = relativeToLocal
        override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset) = relativeToSource
        override fun transformToScreen(matrix: Matrix) { matrix.translate(offset.x, offset.y) }
        override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean) = Rect(0f, 0f, 4f, 4f)
        override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
    }
}
