// Adapted for WinGlass from Glasmio, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.geometry.ContinuousRoundedRectangle
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

/** Retained, endpoint-sized content. The drawing path never takes a window screenshot. */
internal class SidebarPreviewFrame : AutoCloseable {
    private var surface: Surface? = null
    var image: Image? = null
        private set
    private var frameActive = false

    fun capture(scope: ContentDrawScope) = with(scope) {
        val padding = 8.dp.roundToPx()
        val w = size.width.roundToInt() + 2 * padding
        val h = size.height.roundToInt() + 2 * padding
        if (size.width < 1f || size.height < 1f || w.toLong() * h > 8_388_608L) {
            close()
            return@with
        }
        frameActive = true
        image?.close()
        image = null
        val prior = surface
        val target = if (prior != null && prior.width == w && prior.height == h) prior
        else Surface.makeRasterN32Premul(w, h).also { prior?.close(); surface = it }
        val skia = target.canvas
        skia.clear(0)
        val original = drawContext.canvas
        skia.save()
        try {
            skia.translate(padding.toFloat(), padding.toFloat())
            drawContext.canvas = skia.asComposeCanvas()
            drawContent()
        } finally {
            drawContext.canvas = original
            skia.restore()
        }
        image = target.makeImageSnapshot()
    }

    override fun close() {
        if (!frameActive) return
        image?.close()
        image = null
        surface?.close()
        surface = null
        frameActive = false
    }
}

@Composable
internal fun rememberSidebarPreviewFrame(active: Boolean): SidebarPreviewFrame {
    val frame = remember { SidebarPreviewFrame() }
    DisposableEffect(frame, active) { onDispose { frame.close() } }
    return frame
}

/** The portal endpoint is never drawn in place, and stable controls are not captured. */
internal fun Modifier.adaptiveEndpointLayer(
    preview: SidebarPreviewFrame, drawInPlace: Boolean, recordPreview: Boolean = true,
): Modifier = when {
    drawInPlace -> this
    !recordPreview -> drawWithContent {}
    else -> graphicsLayer().drawWithContent { preview.capture(this) }
}

/** A retained axis-1 projection: the live endpoint never receives preview effects. */
@Composable
internal fun TabSidebarContentPreview(
    preview: SidebarPreviewFrame,
    endpointSize: () -> IntSize,
    bounds: () -> Rect,
    cornerRadius: () -> Float,
    progress: () -> Float,
) {
    Box(Modifier.fillMaxSize().drawWithCache {
        val endpoint = endpointSize()
        val padding = 8.dp.roundToPx()
        val clip = Path()
        val maxBlur = 4.dp.toPx()
        onDrawWithContent {
            val image = preview.image ?: return@onDrawWithContent
            if (endpoint.width <= 0 || endpoint.height <= 0 ||
                image.width != endpoint.width + 2 * padding || image.height != endpoint.height + 2 * padding
            ) return@onDrawWithContent
            val p = progress().coerceIn(0f, 1f)
            val frame = bounds()
            if (p <= .001f || frame.width <= 0f || frame.height <= 0f) return@onDrawWithContent
            val outline = ContinuousRoundedRectangle(cornerRadius().coerceAtLeast(0f).toDp())
                .createOutline(Size(frame.width, frame.height), layoutDirection, this)
            clip.rewind()
            when (outline) {
                is Outline.Generic -> clip.addPath(outline.path)
                is Outline.Rounded -> clip.addRoundRect(outline.roundRect)
                is Outline.Rectangle -> clip.addRect(outline.rect)
            }
            clip.translate(Offset(frame.left, frame.top))
            val blur = (1f - p) * maxBlur
            clipPath(clip) {
                translate(frame.left, frame.top) {
                    val factor = frame.width / endpoint.width
                    scale(factor, factor, Offset.Zero) {
                        val canvas = drawContext.canvas.skiaCanvas
                        Paint().use { paint ->
                            paint.alpha = (255 * p).roundToInt()
                            val inset = -padding.toFloat()
                            if (blur > .01f) {
                                ImageFilter.makeBlur(blur, blur, FilterTileMode.DECAL).use { filter ->
                                    paint.imageFilter = filter
                                    canvas.drawImage(image, inset, inset, paint)
                                }
                            } else canvas.drawImage(image, inset, inset, paint)
                        }
                    }
                }
            }
        }
    })
}
