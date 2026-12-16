// The independent sheet control lens follows Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.lladlam.winglass.glass.DesktopRasterPlane
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

internal val LocalDesktopSheetLens = staticCompositionLocalOf<DesktopSheetLens?> { null }

/** Sampling the small control surface combines the app scene with the sheet plate
 * at its actual position. It never samples the sheet children or the window overlay. */
internal class DesktopSheetLens(val base: Backdrop, private val scope: CoroutineScope) : Backdrop(), AutoCloseable {
    private val consumers = mutableIntStateOf(0)
    val hasConsumers get() = consumers.intValue > 0
    fun attach(): () -> Unit {
        consumers.intValue++
        if (trace) println("SHEET_CONTROL_LENS_CONSUMERS ${consumers.intValue}")
        return {
            consumers.intValue--
            if (trace) println("SHEET_CONTROL_LENS_CONSUMERS ${consumers.intValue}")
        }
    }

    private val requested = mutableLongStateOf(0)
    private val ready = mutableLongStateOf(0)
    private var sourceRevision = 0L
    private var published = -1L
    private var pending: Job? = null
    private val trace = java.lang.Boolean.getBoolean("winglass.qa.traceTopTabOptics")
    private var plate: Backdrop? = null
    private var geometry: Geometry? = null
    private var latestCoordinates: LayoutCoordinates? = null

    private data class Geometry(
        val position: androidx.compose.ui.geometry.Offset,
        val size: Size,
        val shape: Shape,
        val fill: Color,
        val density: Density,
        val direction: LayoutDirection,
        val path: Path,
    )

    // In particular this observes user-defined Canvas paint in contentBackground.
    // A consumer-only repaint cannot mark the observed producer dirty.
    private val observer = SnapshotStateObserver { apply -> scope.launch { apply() } }
    private val onSourceChanged: (DesktopSheetLens) -> Unit = { lens ->
        lens.requested.longValue = ++lens.sourceRevision
        if (lens.trace) println("SHEET_WINDOW_LENS source=${lens.sourceRevision}")
    }
    private var stopRoot: (() -> Unit)? = null
    fun start() {
        observer.start()
        val listener = { requested.longValue = ++sourceRevision }
        stopRoot = base.frame?.hostContentChanges?.attach(listener) ?: base.observeSourceChanges(listener)
    }

    fun locate(coordinates: LayoutCoordinates) { latestCoordinates = coordinates }

    fun record(scope: ContentDrawScope, source: DesktopRasterPlane?, shape: Shape, fill: Color) {
        val coordinates = latestCoordinates
        if (coordinates?.isAttached != true) {
            if (source != null) source.draw(scope) else scope.drawContent()
            return
        }
        val pos = coordinates.positionInRoot()
        val density = Density(scope.density, scope.fontScale)
        val previous = geometry
        if (previous == null || pos != previous.position || previous.size != scope.size ||
            shape != previous.shape || fill != previous.fill || density != previous.density ||
            scope.layoutDirection != previous.direction || plate !== source?.sceneBackdrop
        ) {
            val path = if (previous?.size == scope.size && shape == previous.shape &&
                density == previous.density && scope.layoutDirection == previous.direction) previous.path
            else when (val outline = shape.createOutline(scope.size, scope.layoutDirection, density)) {
                is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                is Outline.Generic -> outline.path
            }
            geometry = Geometry(pos, scope.size, shape, fill, density, scope.layoutDirection, path)
            sourceRevision++
        }
        plate = source?.sceneBackdrop
        requested.longValue
        observer.observeReads(this, onSourceChanged) {
            if (source != null) source.draw(scope) else scope.drawContent()
        }
        if (published == sourceRevision) return
        published = sourceRevision
        if (trace) println("SHEET_WINDOW_LENS published=$published")
        if (pending?.isActive != true) pending = this.scope.launch {
            // Don't invalidate from inside the recording; a retained lens may
            // have been prepared earlier in the same scene.
            yield()
            ready.longValue = published
        }
    }

    override val isCoordinatesDependent = true
    override fun canRead(coordinates: LayoutCoordinates?): Boolean {
        // Subscribe even when the initially unpositioned/empty source cannot draw.
        ready.longValue
        return base.canRead(coordinates) || (geometry != null && backdropTransform(latestCoordinates, coordinates, false) != null)
    }

    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        ready.longValue
        with(base) { drawBackdrop(density, coordinates, layerBlock) }
        val g = geometry ?: return
        val transform = backdropTransform(latestCoordinates, coordinates, false) ?: return
        val mask = Path().apply { addPath(g.path); transform(transform) }
        val bounds = mask.getBounds()
        if (!bounds.overlaps(Rect(0f, 0f, size.width, size.height))) return
        clipPath(mask) {
            val sampled = plate
            if (sampled != null && sampled.canRead(coordinates)) {
                with(sampled) { drawBackdrop(density, coordinates) }
            } else drawRect(g.fill)
        }
    }

    override fun close() {
        stopRoot?.invoke()
        stopRoot = null
        observer.stop()
        observer.clear()
        latestCoordinates = null
        plate = null
        geometry = null
        pending?.cancel()
        pending = null
        published = -1L
    }
}
