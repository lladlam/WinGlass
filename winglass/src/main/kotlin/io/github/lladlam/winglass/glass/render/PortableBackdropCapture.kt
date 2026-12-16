package io.github.lladlam.winglass.glass.render

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.GlassWorkingPrecision
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.SamplingMode
import kotlin.math.ceil

internal val LocalPortableBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Small per-consumer recording, independent of the source's own, shareable snapshot. */
internal class PortableBackdropCapture(precision: GlassWorkingPrecision) : AutoCloseable {
    private val result = BackdropFrame(precision)
    private val nested = CanvasDrawScope()
    private var capturing = false

    fun capture(source: Backdrop, scope: DrawScope, coordinates: LayoutCoordinates?): BackdropFrame? {
        if (capturing || coordinates?.isAttached != true || !source.canRead(coordinates)) return null
        val w = ceil(scope.size.width).toInt()
        val h = ceil(scope.size.height).toInt()
        if (w < 1 || h < 1 || w.toLong() * h > 8_388_608L) return null
        capturing = true
        try {
            result.sourceCoordinates = coordinates
            val buffer = result.bufferFor(w, h)
            buffer.canvas.clear(0)
            val density = Density(scope.density, scope.fontScale)
            nested.draw(density, scope.layoutDirection, buffer.canvas.asComposeCanvas(), Size(w.toFloat(), h.toFloat())) {
                with(source) { drawBackdrop(density, coordinates) }
            }
            result.shader = buffer.makeImageSnapshot().use {
                it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }
            return result
        } finally { capturing = false }
    }

    override fun close() { result.releaseBuffer() }
}
