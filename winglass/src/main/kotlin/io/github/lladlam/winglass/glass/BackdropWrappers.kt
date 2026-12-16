// Public wrapper contracts adapted from Glasmio c0c1950, Apache-2.0.
package io.github.lladlam.winglass.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform
import io.github.lladlam.winglass.glass.render.backdrops.CombinedBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.LayerBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.conditionalLayerBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.layerBackdrop
import io.github.lladlam.winglass.glass.render.drawBackdropFrame

fun Modifier.glassBackdropSource(backdrop: LayerBackdrop): Modifier = layerBackdrop(backdrop)

fun Modifier.glassBackdropSource(backdrop: LayerBackdrop, maxCaptureHeight: Dp): Modifier =
    conditionalLayerBackdrop(backdrop, captureEnabled = true, maxCaptureHeight = maxCaptureHeight)

/** Explicitly allow a source's application-owned snapshot to be used by another app window. */
@Composable
fun rememberCrossWindowBackdrop(backdrop: Backdrop): Backdrop = remember(backdrop) {
    if (backdrop is LayerBackdrop || backdrop.frame != null) DesktopCrossWindowBackdrop(backdrop) else backdrop
}

/** Keep the sample attached to an unanimated host instead of the moving glass layout. */
@Composable
fun rememberStationaryBackdrop(backdrop: Backdrop, samplingCoordinates: () -> LayoutCoordinates?): Backdrop {
    val source = rememberCrossWindowBackdrop(backdrop)
    val actual = rememberUpdatedState(samplingCoordinates)
    return remember(source) {
        object : Backdrop() {
            override val isCoordinatesDependent = true
            override fun observeSourceChanges(observer: () -> Unit) = source.observeSourceChanges(observer)
            override fun canRead(coordinates: LayoutCoordinates?): Boolean = source.canRead(actual.value())
            override fun DrawScope.drawBackdrop(
                density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
            ) {
                val fixed = actual.value()?.takeIf { it.isAttached } ?: return
                with(source) { drawBackdrop(density, fixed, null) }
            }
        }
    }
}

/** One cached quarter-resolution application snapshot for all consumers. */
@Composable
fun rememberRasterizedBackdrop(source: LayerBackdrop, enabled: Boolean = true): Backdrop =
    remember(source, enabled) { DesktopCrossWindowBackdrop(source, if (enabled) .25f else 1f) }

/** Shared source caches a half-resolution snapshot; the base is painted first when distinct. */
@Composable
fun rememberSharedGlassBackdrop(base: Backdrop, source: LayerBackdrop): Backdrop =
    remember(base, source) {
        val raster = DesktopCrossWindowBackdrop(source, .5f)
        if (base === source) raster else CombinedBackdrop(listOf(base, raster))
    }

private class DesktopCrossWindowBackdrop(
    private val source: Backdrop, private val scale: Float = 1f,
) : Backdrop() {
    override val isCoordinatesDependent = true
    override fun observeSourceChanges(observer: () -> Unit) = source.observeSourceChanges(observer)
    override fun canRead(coordinates: LayoutCoordinates?): Boolean {
        if (source is LayerBackdrop) return source.canRead(coordinates, crossWindow = true)
        val explicit = source.frame ?: return false
        return explicit.shader != null && backdropTransform(explicit.sourceCoordinates, coordinates, crossWindow = true) != null
    }
    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        if (source is LayerBackdrop) source.drawSource(this, coordinates, crossWindow = true, scale = scale)
        else source.frame?.let { drawBackdropFrame(it, coordinates, crossWindow = true) }
    }
}
