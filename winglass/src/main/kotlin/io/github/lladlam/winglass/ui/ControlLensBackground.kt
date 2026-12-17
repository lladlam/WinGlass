// Ported from Glasmio (c0c1950), copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.modifier.modifierLocalOf
import androidx.compose.ui.modifier.modifierLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.LocalGlassAppearance
import io.github.lladlam.winglass.glass.LocalGlassBackdrop
import io.github.lladlam.winglass.glass.render.Backdrop
import io.github.lladlam.winglass.glass.render.backdropTransform
import io.github.lladlam.winglass.glass.render.backdrops.emptyBackdrop
import io.github.lladlam.winglass.glass.render.backdrops.rememberCanvasBackdrop

private data class ControlLensPaintSlot(val paint: ControlLensPaint?)
private val LocalControlLensPaint = modifierLocalOf { ControlLensPaintSlot(null) }

/** Paint a normal background and include just this local paint in descendant glass controls. */
@Composable
fun Modifier.glasmioControlBackground(color: Color, shape: Shape = RectangleShape): Modifier =
    background(color, shape).provideControlLensPaint(shape) { drawRect(color) }

/** The same opt-in contract for gradients or other Compose brushes. */
@Composable
fun Modifier.glasmioControlBackground(brush: Brush, shape: Shape = RectangleShape, alpha: Float = 1f): Modifier =
    background(brush, shape, alpha).provideControlLensPaint(shape) { drawRect(brush, alpha = alpha) }

@Composable
private fun Modifier.provideControlLensPaint(shape: Shape, paint: DrawScope.() -> Unit): Modifier {
    val host = LocalGlassBackdrop.current
    val fallback = rememberCanvasBackdrop(GlasmioTheme.colors.groupedBackground)
    val sheet = LocalDesktopSheetLens.current?.takeIf {
        it.base === host && LocalGlassAppearance.current.usesRefraction
    }
    val base = sheet ?: if (host === emptyBackdrop()) fallback else host
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val currentPaint by rememberUpdatedState(paint)
    val layer = remember(host, base, shape, density, direction) {
        ControlLensPaint(host, base, shape, density, direction) { currentPaint() }
    }
    val slot = remember(layer) { ControlLensPaintSlot(layer) }
    return onGloballyPositioned { layer.coordinates = it }
        .modifierLocalConsumer {
            layer.parent = LocalControlLensPaint.current.paint?.takeIf { it.host === host } ?: base
        }
        .modifierLocalProvider(LocalControlLensPaint) { slot }
}

/** Explicit, already-bound source for controls which mount their lens only while held. */
internal class DesktopControlLensPlate(val anchor: Modifier, val backdrop: Backdrop)

@Composable
internal fun rememberDesktopControlLensPlate(
    backdrop: Backdrop,
    shape: Shape,
    paint: DrawScope.() -> Unit,
): DesktopControlLensPlate {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val currentPaint by rememberUpdatedState(paint)
    return remember(backdrop, shape, density, direction) {
        val layer = ControlLensPaint(backdrop, backdrop, shape, density, direction) { currentPaint() }
        DesktopControlLensPlate(Modifier.onGloballyPositioned { layer.coordinates = it }, layer)
    }
}

internal class DesktopControlLensSource {
    private var paint by mutableStateOf<ControlLensPaint?>(null)
    val modifier = Modifier.modifierLocalConsumer { paint = LocalControlLensPaint.current.paint }
    fun backdrop(explicit: Backdrop): Backdrop = paint?.takeIf { it.host === explicit } ?: explicit
}

private class ControlLensPaint(
    val host: Backdrop,
    initialParent: Backdrop,
    private val shape: Shape,
    private val sourceDensity: Density,
    private val direction: LayoutDirection,
    private val paint: DrawScope.() -> Unit,
) : Backdrop() {
    var parent by mutableStateOf(initialParent)
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)

    override val isCoordinatesDependent: Boolean get() = true
    override fun observeSourceChanges(observer: () -> Unit): () -> Unit = parent.observeSourceChanges(observer)
    override fun DrawScope.drawBackdrop(
        density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val upstream = this@ControlLensPaint.parent
        with(upstream) { drawBackdrop(density, coordinates, layerBlock) }
        val source = this@ControlLensPaint.coordinates ?: return
        val matrix = backdropTransform(source, coordinates, crossWindow = false) ?: return
        val bounds = Size(source.size.width.toFloat(), source.size.height.toFloat())
        if (bounds.isEmpty()) return
        withTransform({ transform(matrix) }) {
            drawContext.size = bounds
            when (val outline = shape.createOutline(bounds, direction, sourceDensity)) {
                is Outline.Rectangle -> with(outline.rect) { clipRect(left, top, right, bottom) { paint() } }
                is Outline.Rounded -> clipPath(Path().apply { addRoundRect(outline.roundRect) }) { paint() }
                is Outline.Generic -> clipPath(outline.path) { paint() }
            }
        }
    }
}
