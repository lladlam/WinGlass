// Thresholds and presentation spring adapted from Glasmio c0c1950 (Apache-2.0).
package io.github.lladlam.winglass.glass.render

import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import io.github.lladlam.winglass.BackdropFrame
import io.github.lladlam.winglass.core.GlassColors
import io.github.lladlam.winglass.core.defaultGlassColors
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface

/** A common hysteresis band for both environment appearances, if explicitly supplied. */
val LocalGlassAdaptiveLuminanceRange = compositionLocalOf<ClosedFloatingPointRange<Float>?> { null }
internal val LocalAdaptiveDesktopTone = compositionLocalOf<State<Float>?> { null }

internal fun adaptiveDarkTarget(
    sample: Float?, previousDark: Boolean, environmentDark: Boolean,
    range: ClosedFloatingPointRange<Float>? = null,
): Boolean {
    val chosen = range?.takeIf {
        it.start.isFinite() && it.endInclusive.isFinite() &&
            it.start >= 0f && it.endInclusive <= 1f && it.start <= it.endInclusive
    } ?: if (environmentDark) .6f.. .9f else .2f.. .5f
    return when {
        sample == null || !sample.isFinite() || sample < 0f || sample > 1f -> previousDark
        sample < chosen.start -> true
        sample > chosen.endInclusive -> false
        else -> previousDark
    }
}

private val LightInk = defaultGlassColors(isDark = false)
private val DarkInk = defaultGlassColors(isDark = true)

internal fun adaptiveDesktopInk(environment: GlassColors, darkFraction: Float): GlassColors {
    val fraction = darkFraction.coerceIn(0f, 1f)
    fun role(current: Color, light: Color, dark: Color): Color = when {
        current != light && current != dark -> current
        fraction == 0f -> light
        fraction == 1f -> dark
        else -> lerp(light, dark, fraction)
    }
    return environment.copy(
        content = role(environment.content, LightInk.content, DarkInk.content),
        secondaryContent = role(environment.secondaryContent, LightInk.secondaryContent, DarkInk.secondaryContent),
        tertiaryContent = role(environment.tertiaryContent, LightInk.tertiaryContent, DarkInk.tertiaryContent),
    )
}

/** Read a 16x16 CPU raster of the already-recorded application background, never the coated lens. */
internal class DesktopLuminanceProbe : AutoCloseable {
    private var scratch: Surface? = null
    private var lastShader: Shader? = null
    private var lastTransform: FloatArray? = null
    private var lastRegion: ComposeRect? = null
    private var lastOffset = Offset.Zero
    var sampledCount = 0
        private set

    /** A null result leaves a prior hysteresis target unchanged (no new valid sample). */
    fun sample(frame: BackdropFrame, target: LayoutCoordinates, region: ComposeRect? = null): Float? {
        val source = frame.sourceLevel() ?: return null
        val transform = backdropTransform(frame.sourceCoordinates, target, crossWindow = false) ?: return null
        val bounds = region ?: ComposeRect(0f, 0f, target.size.width.toFloat(), target.size.height.toFloat())
        val w = bounds.width
        val h = bounds.height
        if (!bounds.topLeft.isValid() || !w.isFinite() || !h.isFinite() || w < 1f || h < 1f) return null
        val offset = frame.sampleOffset
        if (lastShader === source.shader && lastRegion == bounds &&
            lastOffset == offset && lastTransform?.contentEquals(transform.values) == true) return null
        lastShader = source.shader
        lastRegion = bounds
        lastOffset = offset
        lastTransform = transform.values.copyOf()
        val raster = scratch ?: Surface.makeRasterN32Premul(16, 16).also { scratch = it }
        val canvas = raster.canvas
        canvas.clear(0)
        canvas.save()
        try {
            canvas.scale(16f / w, 16f / h)
            canvas.translate(-bounds.left, -bounds.top)
            canvas.asComposeCanvas().concat(transform)
            canvas.translate(-offset.x, -offset.y)
            Paint().use { paint ->
                paint.shader = source.shader
                canvas.drawRect(Rect.makeWH(source.width.toFloat(), source.height.toFloat()), paint)
            }
        } finally {
            canvas.restore()
        }
        sampledCount++
        return raster.makeImageSnapshot().use { image ->
            Bitmap.makeFromImage(image).use { bitmap ->
                var weighted = 0f
                var weight = 0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val rgba = bitmap.getColor(x, y)
                    val alpha = (rgba ushr 24) / 255f
                    weighted += alpha * (
                        ((rgba ushr 16) and 255) * .2126f +
                        ((rgba ushr 8) and 255) * .7152f + (rgba and 255) * .0722f
                    ) / 255f
                    weight += alpha
                }
                if (weight > 0f) weighted / weight else null
            }
        }
    }

    override fun close() {
        lastShader = null
        scratch?.close()
        scratch = null
    }
}
