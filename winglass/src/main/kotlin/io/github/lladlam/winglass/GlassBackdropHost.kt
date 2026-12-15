package io.github.lladlam.winglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

internal class BackdropFrame {
    var sourceCoordinates: LayoutCoordinates? = null
    var shader: Shader? = null
    private var buffer: Surface? = null

    fun bufferFor(width: Int, height: Int): Surface {
        val current = buffer
        if (current != null && current.width == width && current.height == height) return current
        val replacement = Surface.makeRasterN32Premul(width, height)
        current?.close()
        buffer = replacement
        return replacement
    }

    fun releaseBuffer() {
        buffer?.close()
        buffer = null
    }
}

internal val LocalBackdropFrame = staticCompositionLocalOf<BackdropFrame?> { null }

/**
 * Records application content once per draw so the overlay's glass can sample it.
 * Use an opaque background in [sampledContent]. Place glass only in [overlayContent].
 * The source and overlay must be in the same window and draw pass.
 */
@Composable
fun GlassBackdropHost(
    modifier: Modifier = Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    val frame = remember { BackdropFrame() }
    val sample = !LocalGlassAppearance.current.reduceTransparency
    DisposableEffect(frame, sample) {
        onDispose { frame.releaseBuffer() }
    }
    Box(
        modifier.drawWithContent {
            try {
                drawContent()
            } finally {
                frame.shader?.close()
                frame.shader = null
            }
        },
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier.onGloballyPositioned { frame.sourceCoordinates = it }
                .drawWithContent {
                    if (sample && size.width > 0f && size.height > 0f) {
                        val canvas = drawContext.canvas
                        val buffer = frame.bufferFor(size.width.roundToInt(), size.height.roundToInt())
                        buffer.canvas.clear(0)
                        drawContext.canvas = buffer.canvas.asComposeCanvas()
                        try {
                            drawContent()
                        } finally {
                            drawContext.canvas = canvas
                        }
                        buffer.makeImageSnapshot().use { image ->
                            canvas.nativeCanvas.drawImage(image, 0f, 0f)
                            frame.shader = image.makeShader(
                                FilterTileMode.CLAMP,
                                FilterTileMode.CLAMP,
                                SamplingMode.LINEAR,
                            )
                        }
                    } else {
                        drawContent()
                    }
                },
            propagateMinConstraints = true,
            content = sampledContent,
        )
        CompositionLocalProvider(LocalBackdropFrame provides frame) {
            Box(Modifier.matchParentSize(), content = overlayContent)
        }
    }
}
