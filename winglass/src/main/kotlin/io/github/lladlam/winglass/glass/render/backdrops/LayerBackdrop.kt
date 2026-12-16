// Adapted from Glasmio c0c1950 / AndroidLiquidGlass, copyright 2025 Kyant, 2026 Glasmio contributors.
// SPDX-License-Identifier: Apache-2.0
package io.github.lladlam.winglass.glass.render.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.GlassWorkingPrecision
import io.github.lladlam.winglass.LocalGlassDynamicRange
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform
import io.github.lladlam.winglass.glass.render.drawBackdropFrame
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import kotlin.math.ceil

private val DefaultOnDraw: ContentDrawScope.() -> Unit = { drawContent() }

@Composable
fun rememberLayerBackdrop(
    graphicsLayer: GraphicsLayer = rememberGraphicsLayer(),
    onDraw: ContentDrawScope.() -> Unit = DefaultOnDraw,
): LayerBackdrop {
    val precision = LocalGlassDynamicRange.current.workingPrecision
    return remember(graphicsLayer, onDraw, precision) { LayerBackdrop(graphicsLayer, onDraw, precision) }
}

@Composable
fun rememberStaticLayerBackdrop(): LayerBackdrop = rememberLayerBackdrop()

@Stable
class LayerBackdrop internal constructor(
    val graphicsLayer: GraphicsLayer,
    internal val onDraw: ContentDrawScope.() -> Unit,
    precision: GlassWorkingPrecision,
) : Backdrop() {
    override val isCoordinatesDependent: Boolean = true
    internal val unmodifiedContent = onDraw === DefaultOnDraw
    internal val frameSource = BackdropFrame(precision)
    private var owner: Any? = null
    private var revisionCounter = 0L
    private var revision by mutableLongStateOf(0L)
    private val observers = LinkedHashSet<() -> Unit>()
    private val rasters = HashMap<Float, Pair<Long, BackdropFrame>>()

    override fun canRead(coordinates: LayoutCoordinates?): Boolean = canRead(coordinates, crossWindow = false)
    internal fun canRead(coordinates: LayoutCoordinates?, crossWindow: Boolean): Boolean =
        frameSource.shader != null && backdropTransform(frameSource.sourceCoordinates, coordinates, crossWindow) != null

    override fun observeSourceChanges(observer: () -> Unit): () -> Unit {
        observers += observer
        return { observers -= observer }
    }

    internal fun acquire(key: Any): Boolean {
        if (owner == null) owner = key
        return owner === key
    }

    internal fun coordinates(key: Any, coords: LayoutCoordinates) {
        if (!acquire(key)) return
        frameSource.sourceCoordinates = coords
        changed()
    }

    internal fun detach(key: Any) {
        if (owner !== key) return
        owner = null
        frameSource.sourceCoordinates = null
        clear()
    }

    internal fun clear() {
        val hadContent = frameSource.shader != null || rasters.isNotEmpty()
        frameSource.releaseBuffer()
        rasters.values.forEach { it.second.releaseBuffer() }
        rasters.clear()
        if (hadContent) changed()
    }

    internal fun changed() {
        revision = ++revisionCounter
        observers.toList().forEach { it() }
    }

    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        drawSource(this, coordinates, crossWindow = false, scale = 1f)
    }

    internal fun drawSource(scope: DrawScope, coordinates: LayoutCoordinates?, crossWindow: Boolean, scale: Float) {
        val stamp = revision
        val source = frameSource.sourceLevel() ?: return
        if (scale == 1f) {
            with(scope) { drawBackdropFrame(frameSource, coordinates, crossWindow) }
            return
        }
        val raster = rasters[scale]?.second ?: BackdropFrame(frameSource.workingRange)
        if (rasters[scale]?.first != stamp) {
            val w = ceil(source.width * scale).toInt().coerceAtLeast(1)
            val h = ceil(source.height * scale).toInt().coerceAtLeast(1)
            val target = raster.bufferFor(w, h)
            target.canvas.clear(0)
            frameSource.shader?.let { sample ->
                target.canvas.save()
                try {
                    target.canvas.scale(scale, scale)
                    Paint().use { paint ->
                        paint.shader = sample
                        target.canvas.drawRect(Rect.makeWH(source.width.toFloat(), source.height.toFloat()), paint)
                    }
                } finally { target.canvas.restore() }
            }
            raster.shader = target.makeImageSnapshot().use {
                it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }
            rasters[scale] = stamp to raster
        }
        raster.sourceCoordinates = frameSource.sourceCoordinates
        with(scope) { drawBackdropFrame(raster, coordinates, crossWindow, scale) }
    }

    fun snapshotTransformIn(consumer: LayoutCoordinates, outTransform: FloatArray): IntSize? {
        require(outTransform.size >= 16)
        val source = frameSource.sourceCoordinates ?: return null
        val matrix = backdropTransform(source, consumer, crossWindow = true) ?: return null
        matrix.values.copyInto(outTransform, endIndex = 16)
        return source.size
    }
}

fun Modifier.layerBackdrop(backdrop: LayerBackdrop): Modifier = layerBackdrop(backdrop, reuseContent = false)

fun Modifier.layerBackdrop(backdrop: LayerBackdrop, reuseContent: Boolean): Modifier =
    conditionalLayerBackdrop(backdrop, captureEnabled = true, reuseContent = reuseContent)

fun Modifier.conditionalLayerBackdrop(
    backdrop: LayerBackdrop, captureEnabled: Boolean, maxCaptureHeight: Dp = Dp.Unspecified,
    reuseContent: Boolean = false,
): Modifier = graphicsLayer().then(CaptureElement(backdrop, captureEnabled, maxCaptureHeight, reuseContent))

private data class CaptureElement(
    val backdrop: LayerBackdrop, val enabled: Boolean, val maxHeight: Dp, val reuse: Boolean,
) : ModifierNodeElement<CaptureNode>() {
    override fun create() = CaptureNode(backdrop, enabled, maxHeight, reuse)
    override fun update(node: CaptureNode) {
        if (node.backdrop !== backdrop) {
            node.backdrop.detach(node)
            node.backdrop = backdrop
            node.coords?.let { backdrop.coordinates(node, it) }
        }
        node.enabled = enabled
        node.maxHeight = maxHeight
        node.reuse = reuse
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() { name = "layerBackdrop" }
}

private class CaptureNode(
    var backdrop: LayerBackdrop, var enabled: Boolean, var maxHeight: Dp, var reuse: Boolean,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    var coords: LayoutCoordinates? = null
    private var recording = false
    private val rasterDraw = CanvasDrawScope()

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        coords = coordinates
        backdrop.coordinates(this, coordinates)
    }

    override fun ContentDrawScope.draw() {
        val source = backdrop
        if (!source.acquire(this)) { drawContent(); return }
        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val cap = if (maxHeight.value.isFinite()) ceil(maxHeight.toPx()).toInt().coerceIn(1, maxOf(1,h)) else h
        if (!enabled || w < 1 || h < 1 || w.toLong() * h > 8_388_608L) {
            source.clear()
            drawContent()
            return
        }
        if (recording) { drawContent(); return }
        recording = true
        try {
            val live = source.graphicsLayer
            live.record(IntSize(w,h)) { source.onDraw(this@draw) }
            if (reuse && source.unmodifiedContent && live.alpha == 1f && !live.clip &&
                live.rotationX == 0f && live.rotationY == 0f && live.rotationZ == 0f &&
                live.scaleX == 1f && live.scaleY == 1f && live.translationX == 0f && live.translationY == 0f &&
                live.renderEffect == null && live.colorFilter == null &&
                live.blendMode == androidx.compose.ui.graphics.BlendMode.SrcOver && live.shadowElevation == 0f &&
                live.topLeft == androidx.compose.ui.unit.IntOffset.Zero &&
                live.compositingStrategy == androidx.compose.ui.graphics.layer.CompositingStrategy.Auto) {
                drawLayer(live)
            } else drawContent()
            val frame = source.frameSource
            val buffer = frame.bufferFor(w, cap)
            buffer.canvas.clear(0)
            rasterDraw.draw(this, layoutDirection, buffer.canvas.asComposeCanvas(), Size(w.toFloat(), cap.toFloat())) {
                drawLayer(live)
            }
            frame.shader = buffer.makeImageSnapshot().use {
                it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }
            source.changed()
        } finally { recording = false }
    }

    override fun onDetach() { backdrop.detach(this); coords = null }
}
