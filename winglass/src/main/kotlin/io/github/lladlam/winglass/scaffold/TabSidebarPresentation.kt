// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle

/** Capture only the endpoint controls, so the live optical surface is never sampled recursively. */
internal fun Modifier.adaptiveEndpointLayer(layer: GraphicsLayer, drawInPlace: Boolean): Modifier =
    drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        if (drawInPlace) drawLayer(layer)
    }

@Composable
internal fun TabSidebarContentPreview(
    layer: GraphicsLayer,
    bounds: () -> Rect,
    cornerRadius: () -> Float,
    progress: () -> Float,
) {
    Box(Modifier.fillMaxSize().drawWithContent {
        val p = progress().coerceIn(0f, 1f)
        val frame = bounds()
        val endpoint = layer.size
        if (p <= .001f || frame.width <= 0f || frame.height <= 0f || endpoint.width <= 0 || endpoint.height <= 0) {
            return@drawWithContent
        }
        val outline = ContinuousRoundedRectangle(cornerRadius().toDp())
            .createOutline(Size(frame.width, frame.height), layoutDirection, this)
        val clip = Path().apply {
            when (outline) {
                is Outline.Generic -> addPath(outline.path)
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Rectangle -> addRect(outline.rect)
            }
            translate(Offset(frame.left, frame.top))
        }
        val blur = (1f - p) * 4f * density
        val previousAlpha = layer.alpha
        val previousEffect = layer.renderEffect
        layer.alpha = p
        layer.renderEffect = if (blur > .01f) BlurEffect(blur, blur, TileMode.Decal) else null
        try {
            clipPath(clip) {
                translate(frame.left, frame.top) {
                    val factor = frame.width / endpoint.width
                    scale(factor, factor, Offset.Zero) { drawLayer(layer) }
                }
            }
        } finally {
            layer.alpha = previousAlpha
            layer.renderEffect = previousEffect
        }
    })
}
