package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.defaultGlassColors
import io.github.lladlam.winglass.core.systemGray5
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.test.*

class MessageBubbleGeometryTest {
    @OptIn(androidx.compose.ui.InternalComposeUiApi::class)
    @org.junit.Before fun registerHeadlessSkia() { registerSkikoComposeImplementation() }
    @Test fun rtlMatchesIncomingAndOnlyRasterBoundaryCanDifferWhenMirrored() {
        for (density in listOf(1f, 2.75f, 3.25f)) for (tail in listOf(false, true))
            for (height in listOf(36, 220)) {
                val incoming = raster(false, tail, 200, height, density, LayoutDirection.Ltr)
                val outgoing = raster(true, tail, 200, height, density, LayoutDirection.Ltr)
                val rtl = raster(true, tail, 200, height, density, LayoutDirection.Rtl)
                assertContentEquals(incoming.pixels, rtl.pixels)
                for (y in 0 until incoming.height) for (x in 0 until incoming.width) {
                    val reflected = outgoing.width - 1 - x
                    if (incoming[x, y] != outgoing[reflected, y]) {
                        assertTrue(incoming.boundary(x, y) && outgoing.boundary(reflected, y),
                            "Reflected non-edge pixel at ${density}x, ${height}dp, tail=$tail, $x,$y")
                    }
                }
            }
    }

    @Test fun mediaCanIncreaseHeightWithoutStretchingTopCornersAndTailReservesInset() {
        for (density in listOf(1f, 2.75f, 3.25f)) for (tail in listOf(false, true)) {
            val short = raster(true, tail, 200, 80, density, LayoutDirection.Ltr)
            val tall = raster(true, tail, 200, 220, density, LayoutDirection.Ltr)
            val topPixels = short.width * (16 * density).roundToInt()
            assertContentEquals(short.pixels.copyOfRange(0, topPixels), tall.pixels.copyOfRange(0, topPixels))
            assertTrue(short[short.width / 2, short.height / 2], "Body remains filled")
            assertEquals(!tail, short[short.width / 2, short.height - 2])
            if (tail) assertTrue((short.height - (8 * density).roundToInt() until short.height).any { y ->
                (short.width * 3 / 4 until short.width).any { x -> short[x, y] }
            }, "The end tail is retained within the declared bounds")
        }
    }

    @Test fun radiusIsBoundedAndTinyOrInvalidGeometryHasDefinedFallback() {
        val density = Density(1f)
        val shape = MessageBubbleShape(true, true)
        assertFailsWith<IllegalArgumentException> { MessageBubbleShape(true, cornerRadius = (-1).dp) }
        assertTrue((shape.createOutline(Size.Zero, LayoutDirection.Ltr, density) as Outline.Generic).path.isEmpty)
        val flattened = MessageBubbleShape(true, cornerRadius = 0.dp)
        assertEquals(Rect(0f, 0f, 10f, 5f),
            (flattened.createOutline(Size(10f, 5f), LayoutDirection.Ltr, density) as Outline.Rectangle).rect)
        val bounded = shape.createOutline(Size(7f, 3f), LayoutDirection.Ltr, density) as Outline.Generic
        val bounds = bounded.path.getBounds()
        assertTrue(bounds.width <= 7.001f)
        // Path.getBounds includes cubic controls; the designed tail endpoint is in bounds
        // even when its maximum cubic control point briefly goes past the bottom.
        assertTrue(bounds.allFinite && bounds.height <= 3.1f)
    }

    @Test fun paletteOverridesAndLineBoxReserveAreIndependentOfTailSide() {
        for (dark in listOf(false, true)) {
            val colors = defaultGlassColors(dark)
            assertEquals(colors.accent to Color.White, messageBubbleColors(colors, true, Color.Unspecified, Color.Unspecified))
            assertEquals(colors.systemGray5 to colors.content,
                messageBubbleColors(colors, false, Color.Unspecified, Color.Unspecified))
            assertEquals(Color.Red to Color.Green, messageBubbleColors(colors, true, Color.Red, Color.Green))
            assertEquals(Color.Red to colors.content, messageBubbleColors(colors, false, Color.Red, Color.Unspecified))
        }
        assertEquals(36f, messageBubbleMinimumHeight(36.dp, false).value)
        assertEquals(6.1065f, messageBubbleTailInset(36.dp, true).value, .00001f)
        assertEquals(42.1065f, messageBubbleMinimumHeight(36.dp, true).value, .00001f)
    }

    private class Mask(val width: Int, val height: Int, val pixels: BooleanArray) {
        operator fun get(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height && pixels[y * width + x]
        fun boundary(x: Int, y: Int): Boolean {
            var filled = false
            var empty = false
            for (dy in -1..1) for (dx in -1..1) {
                if (get(x + dx, y + dy)) filled = true else empty = true
            }
            return filled && empty
        }
    }

    private fun raster(outgoing: Boolean, tail: Boolean, width: Int, height: Int, scale: Float, dir: LayoutDirection): Mask {
        val w = (width * scale).roundToInt()
        val h = (height * scale).roundToInt()
        val size = Size(w.toFloat(), h.toFloat())
        val density = Density(scale)
        val outline = MessageBubbleShape(outgoing, tail).createOutline(size, dir, density)
        Surface.makeRasterN32Premul(w, h).use { surface ->
            surface.canvas.clear(0)
            CanvasDrawScope().draw(density, dir, surface.canvas.asComposeCanvas(), size) {
                drawOutline(outline, Color.Blue)
            }
            surface.makeImageSnapshot().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    return Mask(w, h, BooleanArray(w * h) { (bitmap.getColor(it % w, it / w) ushr 24) >= 128 })
                }
            }
        }
    }

    private val Rect.allFinite: Boolean
        get() = left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite()
}
