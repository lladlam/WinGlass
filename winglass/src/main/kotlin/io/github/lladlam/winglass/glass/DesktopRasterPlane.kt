// Desktop material/content partition adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.GlassWorkingPrecision
import io.github.lladlam.winglass.LocalGlassDynamicRange
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform
import io.github.lladlam.winglass.glass.render.drawBackdropFrame
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.SamplingMode
import kotlin.math.roundToInt

/**
 * Record one explicitly placed material or label sibling, not the whole UI.
 * No retained Compose child layer: its cached image can miss a new page-only palette.
 */
internal class DesktopRasterPlane(precision: GlassWorkingPrecision, private val traceTag: String?) : Backdrop(), AutoCloseable {
    private val layer = BackdropFrame(precision)
    // A downstream scene sibling can consume this frame directly rather than
    // resampling through a subscription, which could invalidate its producer.
    internal val sceneBackdrop = Backdrop(layer)
    private val observers = LinkedHashSet<() -> Unit>()
    private val trace = when (traceTag) {
        "SIDEBAR_MATERIAL" -> java.lang.Boolean.getBoolean("winglass.qa.traceSidebarMaterial")
        else -> traceTag != null && java.lang.Boolean.getBoolean("winglass.qa.traceTopTabOptics")
    }
    private var captureCount = 0

    override val isCoordinatesDependent = true
    override fun canRead(coordinates: LayoutCoordinates?): Boolean =
        layer.shader != null && backdropTransform(layer.sourceCoordinates, coordinates, crossWindow = false) != null

    override fun observeSourceChanges(observer: () -> Unit): () -> Unit {
        observers += observer
        return { observers -= observer }
    }

    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) = drawBackdropFrame(layer, coordinates)

    fun locate(coordinates: LayoutCoordinates) {
        layer.sourceCoordinates = coordinates
    }

    fun draw(scope: ContentDrawScope) = with(scope) {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w <= 0 || h <= 0 || w.toLong() * h > 8_388_608L) {
            if (layer.shader != null) {
                layer.releaseBuffer()
                notifyConsumers()
            }
            drawContent()
            return@with
        }
        // Release the last image before writing so Skia can reuse the raster storage.
        layer.shader = null
        val surface = layer.bufferFor(w, h)
        surface.canvas.clear(0)
        val canvas = drawContext.canvas
        drawContext.canvas = surface.canvas.asComposeCanvas()
        try {
            drawContent()
        } finally {
            drawContext.canvas = canvas
        }
        surface.makeImageSnapshot().use { image ->
            layer.shader = image.makeShader(FilterTileMode.DECAL, FilterTileMode.DECAL, SamplingMode.LINEAR)
            canvas.skiaCanvas.drawImage(image, 0f, 0f)
        }
        notifyConsumers()
        if (trace) println("$traceTag capture=${++captureCount} pixels=${w}x$h subscribers=${observers.size}")
    }

    private fun notifyConsumers() = observers.toList().forEach { it() }

    override fun close() {
        layer.sourceCoordinates = null
        layer.releaseBuffer()
        observers.clear()
    }
}

@Composable
internal fun rememberDesktopRasterPlane(traceTag: String, active: Boolean = true): DesktopRasterPlane {
    val precision = LocalGlassDynamicRange.current.workingPrecision
    val plane = remember(precision, traceTag) { DesktopRasterPlane(precision, traceTag) }
    DisposableEffect(plane, active) { onDispose { plane.close() } }
    return plane
}

internal fun Modifier.desktopRasterPlane(source: DesktopRasterPlane): Modifier =
    onGloballyPositioned(source::locate).drawWithContent { source.draw(this) }
