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
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.render.Backdrop

private val ReflectionFalloff = Array(65) { index ->
    val distance = index / 64f
    distance to Color.White.copy(alpha = ((1f - distance) / (1f + 3f * distance)).coerceIn(0f, 1f))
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
                val content = realContent.value()
                val target = consumer.value()
                if (!content.left.isFinite() || !content.right.isFinite() || content.width <= 0f ||
                    !target.left.isFinite() || !target.right.isFinite() || target.width <= 0f) return
                if (isLeftEdge && content.left <= target.left || !isLeftEdge && content.right >= target.right) return
                val edge = (if (isLeftEdge) content.left else content.right) - target.left
                val reach = minOf(content.width * .15f, 130.dp.toPx())
                val edge2 = edge + if (isLeftEdge) -reach else reach
                val l = minOf(edge, edge2).coerceAtLeast(0f)
                val r = maxOf(edge, edge2).coerceAtMost(size.width)
                if (r <= l) return
                val area = Rect(l, 0f, r, size.height)
                val canvas = drawContext.canvas
                canvas.saveLayer(area, reflectionPaint)
                try {
                    clipRect(area.left, area.top, area.right, area.bottom) {
                        withTransform({ scale(-1f, 1f, Offset(edge, 0f)) }) {
                            with(source) { drawBackdrop(density, coordinates, layerBlock) }
                        }
                        drawRect(
                            Brush.horizontalGradient(*ReflectionFalloff,
                                startX = edge, endX = edge2),
                            topLeft = area.topLeft, size = Size(area.width, area.height), blendMode = BlendMode.DstIn,
                        )
                    }
                } finally { canvas.restore() }
            }
        }
    }
}
