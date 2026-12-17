package io.github.lladlam.winglass.glass.render

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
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

    fun capture(source: Backdrop, scope: DrawScope, coordinates: LayoutCoordinates?, paddingPx: Int = 0): BackdropFrame? {
        if (capturing || coordinates?.isAttached != true || !source.canRead(coordinates)) return null
        val width = ceil(scope.size.width).toInt()
        val height = ceil(scope.size.height).toInt()
        if (width < 1 || height < 1) return null
        val pad = paddingPx.coerceIn(0, 128)
        val w = width + pad * 2
        val h = height + pad * 2
        if (w.toLong() * h > 8_388_608L) return null
        capturing = true
        try {
            result.sourceCoordinates = coordinates
            result.sampleOffset = Offset(pad.toFloat(), pad.toFloat())
            val buffer = result.bufferFor(w, h)
            buffer.canvas.clear(0)
            val density = Density(scope.density, scope.fontScale)
            nested.draw(density, scope.layoutDirection, buffer.canvas.asComposeCanvas(), Size(w.toFloat(), h.toFloat())) {
                translate(pad.toFloat(), pad.toFloat()) { with(source) { drawBackdrop(density, coordinates) } }
            }
            result.shader = buffer.makeImageSnapshot().use {
                it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }
            return result
        } finally { capturing = false }
    }

    override fun close() { result.releaseBuffer() }
}
