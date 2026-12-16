// Separate source planes follow the Glasmio bottom contact ownership contract (Apache-2.0).
package io.github.lladlam.winglass.glass

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.findRootCoordinates
import io.github.lladlam.winglass.DesktopToolbarAffine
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
    private val lensScale: (Float) -> Offset?,
) {
    private data class Lens(val anchor: () -> LayoutCoordinates?, val lift: () -> Float)
    private data class Neighbor(
        val layer: GraphicsLayer,
        val coordinates: LayoutCoordinates,
        val active: () -> Boolean,
    )

    private val lenses = mutableStateMapOf<Any, Lens>()
    private var generation = 0L
    private val recordedAt = mutableMapOf<Any, Long>()
    private val neighbors = mutableStateMapOf<Any, Neighbor>()
    var materialCoordinates: LayoutCoordinates? = null
    val capturing: Boolean get() = lenses.isNotEmpty()

    fun begin(key: Any, anchor: () -> LayoutCoordinates?, lift: () -> Float) {
        if (lenses.isEmpty()) generation++
        lenses[key] = Lens(anchor, lift)
    }

    fun affine(): DesktopToolbarAffine? {
        val host = materialCoordinates?.takeIf { it.isAttached } ?: return null
        val lens = lenses.values.firstOrNull() ?: return null
        val factor = lensScale(lens.lift()) ?: return null
        if (factor == Offset(1f, 1f)) return null
        val child = lens.anchor()?.takeIf { it.isAttached && it.findRootCoordinates() === host.findRootCoordinates() }
            ?: return null
        val pivot = host.localPositionOf(child, Offset(child.size.width / 2f, child.size.height / 2f))
        return DesktopToolbarAffine(pivot, factor, Offset(host.size.width / 2f, host.size.height / 2f))
            .takeIf { it.valid }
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
        val pose = affine()
        val host = materialCoordinates
        val outer = if (pose != null) backdropTransform(host, coordinates, crossWindow = false) ?: return@with else null
        val paint: DrawScope.() -> Unit = {
            for ((key, member) in neighbors) {
                if (!member.active() || recordedAt[key] != generation) continue
                val matrix = backdropTransform(member.coordinates, if (pose == null) coordinates else host,
                    crossWindow = false) ?: continue
                withTransform({ transform(matrix) }) { drawLayer(member.layer) }
            }
        }
        if (pose != null && outer != null) {
            withTransform({ transform(outer) }) {
                withTransform({ scale(pose.scale.x, pose.scale.y, pose.pivot) }, paint)
            }
        } else paint()
    }
}
