// The narrow side-edge portal follows Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.glass.render.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import io.github.lladlam.winglass.glass.render.Backdrop

private val ReflectionFalloff = Array(65) { index ->
    val distance = index / 64f
    distance to Color.White.copy(alpha = ((1f - distance) / (1f + 3f * distance)).coerceIn(0f, 1f))
}

/** Same physical pixel inset that the page layout consumes, including resize and RTL. */
internal fun desktopSidebarContentBounds(origin: Offset, size: IntSize, consumed: Int, isLeftEdge: Boolean): Rect {
    if (!origin.x.isFinite() || !origin.y.isFinite() || size.width <= 0 || size.height <= 0) return Rect.Zero
    val inset = consumed.coerceIn(0, size.width)
    return Rect(
        origin.x + if (isLeftEdge) inset else 0,
        origin.y,
        origin.x + size.width - if (isLeftEdge) 0 else inset,
        origin.y + size.height,
    )
}

internal data class DesktopSidebarReflection(val axis: Float, val outer: Float, val left: Float, val right: Float)

internal fun desktopSidebarReflection(
    source: Rect, consumer: Rect, localWidth: Float, density: Float, isLeftEdge: Boolean,
): DesktopSidebarReflection? {
    if (!source.left.isFinite() || !source.right.isFinite() || source.width <= 0f ||
        !consumer.left.isFinite() || !consumer.right.isFinite() || consumer.width <= 0f ||
        !localWidth.isFinite() || localWidth <= 0f || !density.isFinite() || density <= 0f) return null
    if (isLeftEdge && source.left <= consumer.left || !isLeftEdge && source.right >= consumer.right) return null
    val axis = (if (isLeftEdge) source.left else source.right) - consumer.left
    val reach = minOf(source.width * .15f, 130f * density)
    val outer = axis + if (isLeftEdge) -reach else reach
    val l = minOf(axis, outer).coerceAtLeast(0f)
    val r = maxOf(axis, outer).coerceAtMost(localWidth)
    return if (r > l) DesktopSidebarReflection(axis, outer, l, r) else null
}

@Composable
fun rememberSidebarBackgroundExtensionBackdrop(
    source: Backdrop,
    contentBoundsInWindow: () -> Rect,
    consumerBoundsInWindow: () -> Rect,
    isLeftEdge: Boolean = true,
): Backdrop {
    val realContent = rememberUpdatedState(contentBoundsInWindow)
    val consumer = rememberUpdatedState(consumerBoundsInWindow)
    return remember(source, isLeftEdge) {
        object : Backdrop() {
            override val isCoordinatesDependent = true
            private val reflectionPaint = Paint()
            override fun observeSourceChanges(observer: () -> Unit) = source.observeSourceChanges(observer)
            override fun canRead(coordinates: LayoutCoordinates?): Boolean = source.canRead(coordinates)
            override fun DrawScope.drawBackdrop(
                density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?,
            ) {
                with(source) { drawBackdrop(density, coordinates, layerBlock) }
                val reflection = desktopSidebarReflection(realContent.value(), consumer.value(),
                    size.width, density.density, isLeftEdge) ?: return
                val area = Rect(reflection.left, 0f, reflection.right, size.height)
                val canvas = drawContext.canvas
                canvas.saveLayer(area, reflectionPaint)
                try {
                    clipRect(area.left, area.top, area.right, area.bottom) {
                        withTransform({ scale(-1f, 1f, Offset(reflection.axis, 0f)) }) {
                            with(source) { drawBackdrop(density, coordinates, layerBlock) }
                        }
                        drawRect(
                            Brush.horizontalGradient(*ReflectionFalloff,
                                startX = reflection.axis, endX = reflection.outer),
                            topLeft = area.topLeft, size = Size(area.width, area.height), blendMode = BlendMode.DstIn,
                        )
                    }
                } finally { canvas.restore() }
            }
        }
    }
}
