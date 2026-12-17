package io.github.lladlam.winglass.glass.render.backdrops

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform

/** The result plane is the only secondary source; the search toolbar is its sibling. */
internal class SearchResultsBackdrop(
    private val page: Backdrop,
    val layer: GraphicsLayer,
    private val opacity: State<Float>,
) : Backdrop(page.frame, portable = true) {
    private var coordinates: LayoutCoordinates? = null
    private var position: Offset? = null
    private var viewport = IntSize.Zero
    private var recordedSize = IntSize.Zero
    private var serial = 0L
    var revision by mutableLongStateOf(0L)
        private set

    override val isCoordinatesDependent: Boolean get() = true
    val alpha: Float get() = opacity.value.coerceIn(0f, 1f)

    fun position(source: LayoutCoordinates) {
        val prior = coordinates
        val now = source.positionInWindow()
        coordinates = source
        if (prior !== source || position != now || viewport != source.size) {
            position = now
            viewport = source.size
            publish()
        }
    }

    fun record(size: IntSize) { recordedSize = size; publish() }

    fun clear() {
        if (recordedSize == IntSize.Zero) return
        recordedSize = IntSize.Zero
        publish()
    }

    private fun publish() { revision = ++serial }

    fun hasResults(target: LayoutCoordinates?): Boolean {
        revision
        return alpha > .001f && recordedSize.width > 0 && recordedSize.height > 0 &&
            coordinates?.size == recordedSize && backdropTransform(coordinates, target, false) != null
    }

    override fun canRead(coordinates: LayoutCoordinates?): Boolean = page.canRead(coordinates) || hasResults(coordinates)

    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock) }
        if (!hasResults(coordinates)) return
        val matrix = backdropTransform(this@SearchResultsBackdrop.coordinates, coordinates, false) ?: return
        val coverage = alpha
        val canvas = drawContext.canvas
        if (coverage < 1f) {
            // This draw is already limited to the consumer raster, not the window.
            canvas.saveLayer(Rect(-128f, -128f, size.width, size.height), Paint().apply { this.alpha = coverage })
        }
        try {
            withTransform({ transform(matrix) }) { drawLayer(layer) }
        } finally {
            if (coverage < 1f) canvas.restore()
        }
    }
}
