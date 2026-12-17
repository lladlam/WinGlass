// Backdrop contract adapted from Glasmio c0c1950 / AndroidLiquidGlass, Apache-2.0.
package io.github.lladlam.winglass.glass.render

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.Density
import io.github.lladlam.winglass.BackdropFrame
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect

/** An explicit, application-owned optical source. Never samples the desktop or another process. */
open class Backdrop internal constructor(internal val frame: BackdropFrame?, internal val portable: Boolean = false) {
    protected constructor() : this(null, true)

    open val isCoordinatesDependent: Boolean get() = frame != null
    internal open fun canRead(coordinates: LayoutCoordinates?): Boolean = frame?.let {
        it.shader != null && backdropTransform(it.sourceCoordinates, coordinates, crossWindow = false) != null
    } ?: portable
    open fun observeSourceChanges(observer: () -> Unit): () -> Unit = {}

    open fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    ) {
        frame?.let { drawBackdropFrame(it, coordinates) }
    }
}

internal fun backdropTransform(
    source: LayoutCoordinates?, target: LayoutCoordinates?, crossWindow: Boolean,
): Matrix? {
    if (source?.isAttached != true || target?.isAttached != true) return null
    return runCatching {
        val result = Matrix()
        if (source.findRootCoordinates() === target.findRootCoordinates()) {
            target.transformFrom(source, result)
        } else {
            if (!crossWindow) return null
            source.transformToScreen(result)
            val inverse = Matrix()
            target.transformToScreen(inverse)
            inverse.invert()
            result *= inverse
        }
        result.takeIf { it.values.all(Float::isFinite) }
    }.getOrNull()
}

internal fun DrawScope.drawBackdropFrame(
    frame: BackdropFrame, coordinates: LayoutCoordinates?, crossWindow: Boolean = false,
    rasterScale: Float = 1f,
) {
    frame.observeDrawRevision?.invoke()
    val pixels = frame.sourceLevel() ?: return
    val matrix = backdropTransform(frame.sourceCoordinates, coordinates, crossWindow) ?: return
    withTransform({ transform(matrix) }) {
        val canvas = drawContext.canvas.skiaCanvas
        canvas.save()
        try {
            canvas.scale(1f / rasterScale, 1f / rasterScale)
            Paint().use {
                it.shader = pixels.shader
                canvas.translate(-frame.sampleOffset.x, -frame.sampleOffset.y)
                canvas.drawRect(Rect.makeWH(pixels.width.toFloat(), pixels.height.toFloat()), it)
            }
        } finally { canvas.restore() }
    }
}
