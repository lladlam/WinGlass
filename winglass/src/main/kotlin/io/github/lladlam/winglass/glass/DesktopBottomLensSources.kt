// Separate source planes follow the Glasmio bottom contact ownership contract (Apache-2.0).
package io.github.lladlam.winglass.glass

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform

internal class DesktopBottomLensSources(
    private val underlay: Backdrop,
    val materialLayer: GraphicsLayer,
) {
    private data class Neighbor(
        val layer: GraphicsLayer,
        val coordinates: LayoutCoordinates,
        val active: () -> Boolean,
    )

    private val lenses = mutableStateMapOf<Any, Unit>()
    private var generation = 0L
    private val recordedAt = mutableMapOf<Any, Long>()
    private val neighbors = mutableStateMapOf<Any, Neighbor>()
    var materialCoordinates: LayoutCoordinates? = null
    val capturing: Boolean get() = lenses.isNotEmpty()

    fun begin(key: Any) {
        if (lenses.isEmpty()) generation++
        lenses[key] = Unit
    }
    fun end(key: Any) { lenses.remove(key) }

    fun placeNeighbor(key: Any, layer: GraphicsLayer, coordinates: LayoutCoordinates, active: () -> Boolean) {
        neighbors[key] = Neighbor(layer, coordinates, active)
    }
    fun recordNeighbor(key: Any) { recordedAt[key] = generation }
    fun removeNeighbor(key: Any) { neighbors.remove(key); recordedAt.remove(key) }
    fun clear() { lenses.clear(); neighbors.clear(); recordedAt.clear(); materialCoordinates = null }

    /** App-painted page, then the optical shell. Neither plane contains the active lens or text. */
    val materialSource = object : Backdrop() {
        override val isCoordinatesDependent get() = true
        override fun canRead(coordinates: LayoutCoordinates?): Boolean = underlay.canRead(coordinates)
        override fun DrawScope.drawBackdrop(
            density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
        ) {
            with(underlay) { drawBackdrop(density, coordinates, layerBlock) }
            val matrix = backdropTransform(materialCoordinates, coordinates, crossWindow = false) ?: return
            if (capturing) withTransform({ transform(matrix) }) { drawLayer(materialLayer) }
        }
    }

    fun drawNeighbors(scope: DrawScope, coordinates: LayoutCoordinates?) = with(scope) {
        if (!capturing) return@with
        for ((key, member) in neighbors) {
            if (!member.active() || recordedAt[key] != generation) continue
            val matrix = backdropTransform(member.coordinates, coordinates, crossWindow = false) ?: continue
            // Map the actual (possibly animated) button transform into the optical destination.
            // An inactive or unplaced member never contributes a stale raster.
            withTransform({ transform(matrix) }) { drawLayer(member.layer) }
        }
    }
}
