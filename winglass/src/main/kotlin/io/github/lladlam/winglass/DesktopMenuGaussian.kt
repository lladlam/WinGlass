// Ported from Glasmio (c0c1950), copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private fun desktopMenuGaussianSource(analytic: String) = analytic.replace(
    "float3 glassBoundaryField", "float3 glassAnalyticBoundaryField",
) + """
uniform shader menuGaussian;
uniform float4 menuGaussianGrid;
uniform float2 menuGaussianSize;

float3 glassBoundaryField(float2 point) {
    float2 pos = (point - menuGaussianGrid.xy) * menuGaussianGrid.z + .5;
    if (pos.x >= .5 && pos.y >= .5 && pos.x <= menuGaussianSize.x - .5 && pos.y <= menuGaussianSize.y - .5) {
        return float3(menuGaussian.eval(pos).rgb);
    }
    return glassAnalyticBoundaryField(point);
}
"""

internal val DesktopMenuGaussianFieldShader = desktopMenuGaussianSource(DesktopMenuField)
internal val DesktopGroupedMenuGaussianFieldShader = desktopMenuGaussianSource(DesktopGroupedMenuField)

/** Scoped to one menu; retain one packed texture for an unchanged geometry, not for every paint. */
internal class DesktopMenuGaussianCache : AutoCloseable {
    private val field = DesktopMenuGaussianField()
    private var texture: Shader? = null
    private var textureGeneration = Long.MIN_VALUE
    private var packed = ByteArray(0)

    fun update(menu: DesktopMenuGeometry): DesktopMenuGaussianCache? {
        val f = menu.frame
        val grid = field.update(DesktopMenuContour(menu.incoming, Offset(f.radiusX, f.radiusY),
            menu.outgoing, Offset(f.sourceRadiusX, f.sourceRadiusY), f.smoothing,
            menu.toolbarOutline.takeIf { menu.toolbarScale != null }, menu.toolbarScale, menu.toolbarMix))
        if (grid == null) {
            close()
            return null
        }
        if (textureGeneration == grid.generation && texture != null) return this
        texture?.close()
        texture = null
        val count = grid.width * grid.height * 4
        if (packed.size < count * 2) packed = ByteArray(count * 2)
        val bytes = ByteBuffer.wrap(packed).order(ByteOrder.nativeOrder())
        for (i in 0 until count) bytes.putShort(java.lang.Float.floatToFloat16(grid.rgba[i]))
        val info = ImageInfo(grid.width, grid.height, ColorType.RGBA_F16, ColorAlphaType.OPAQUE)
        texture = try {
            Image.makeRaster(info, packed, grid.width * 8).use {
                it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }
        } catch (_: IllegalArgumentException) {
            return null
        }
        textureGeneration = grid.generation
        return this
    }

    fun bind(builder: RuntimeShaderBuilder) {
        builder.child("menuGaussian", checkNotNull(texture))
        builder.uniform("menuGaussianGrid", field.origin.x, field.origin.y, 1f / field.step, 0f)
        builder.uniform("menuGaussianSize", field.width.toFloat(), field.height.toFloat())
    }

    override fun close() {
        texture?.close()
        texture = null
        packed = ByteArray(0)
    }
}

private data class DesktopMenuContour(val incoming: Rect, val incomingRadii: Offset,
    val outgoing: Rect?, val outgoingRadii: Offset, val smoothing: Float,
    val toolbarOutline: ToolbarMenuOutline?, val toolbarScale: Offset?, val toolbarMix: Float,
) {
    private val incomingField = RoundedMenuField(incoming, incomingRadii)
    private val outgoingField = outgoing?.let { RoundedMenuField(it, outgoingRadii) }
    private val blendRadius = smoothing.coerceAtLeast(0f)
    private val toolbarField = if (toolbarOutline != null && toolbarScale != null && outgoing != null)
        ProjectedToolbarField(toolbarOutline, outgoing.center, toolbarScale) else null

    fun rawSample(x: Float, y: Float, output: FloatArray, index: Int) {
        val a = incomingField.distance(x, y)
        val source = outgoingField
        val toolbar = toolbarField
        var b = source?.distance(x, y) ?: Float.POSITIVE_INFINITY
        var toolbarNormal = Offset.Zero
        if (toolbar != null) {
            toolbar.sample(x, y)
            b += (toolbar.distance - b) * toolbarMix
            toolbarNormal = toolbar.normal
        }
        fun sourceGradient(): Offset {
            val n = source?.gradient(x, y) ?: Offset.Zero
            return if (toolbar == null) n else n + (toolbarNormal - n) * toolbarMix
        }
        if (source == null || abs(a - b) >= blendRadius) {
            val normal = if (source == null || a <= b) incomingField.gradient(x, y) else sourceGradient()
            output[index] = min(a, b)
            output[index + 1] = normal.x
            output[index + 2] = normal.y
            return
        }
        val normalA = incomingField.gradient(x, y)
        val normalB = sourceGradient()
        val alignment = normalA.x * normalB.x + normalA.y * normalB.y
        val radius = blendRadius * (0.5f - 0.5f * alignment).coerceIn(0f, 1f)
        val weight = if (radius <= 0.000001f) {
            if (a <= b) 0f else 1f
        } else (0.5f + 0.5f * (a - b) / radius).coerceIn(0f, 1f)
        output[index] = a + (b - a) * weight - radius * weight * (1f - weight)
        output[index + 1] = normalA.x + (normalB.x - normalA.x) * weight
        output[index + 2] = normalA.y + (normalB.y - normalA.y) * weight
    }

    fun exteriorBounds(): Rect {
        val source = outgoing
        val base = if (source == null) incoming else Rect(
            min(incoming.left, source.left), min(incoming.top, source.top),
            max(incoming.right, source.right), max(incoming.bottom, source.bottom),
        )
        // The generalized corner field scales by its smaller radius. Account for that
        // anisotropy when bounding CASDF's maximum polynomial union expansion.
        val aspect = max(incomingField.cornerAspect, outgoingField?.cornerAspect ?: 1f)
        val toolbarMargin = if (toolbarScale != null && toolbarOutline != null)
            max(toolbarScale.x, toolbarScale.y) * toolbarOutline.smoothness * .25f else 0f
        return base.inflate(if (source == null) .001f else blendRadius * .25f * aspect + toolbarMargin + .001f)
    }

}

/** CPU oracle of toolbarContactField for the existing Gaussian contour, in projected pixel axes. */
private class ProjectedToolbarField(outline: ToolbarMenuOutline, private val center: Offset, scale: Offset) {
    private val fields = outline.capsules.map {
        val r = min(it.width, it.height) / 2f
        RoundedMenuField(it, Offset(r, r), 0f)
    }
    private val smoothing = outline.smoothness
    private val ix = 1f / scale.x
    private val iy = 1f / scale.y
    var distance = 0f
        private set
    var normal = Offset.Zero
        private set

    fun sample(x: Float, y: Float) {
        val px = (x - center.x) * ix
        val py = (y - center.y) * iy
        var d = fields[0].distance(px, py)
        var n = fields[0].gradient(px, py)
        for (i in 1 until fields.size) {
            val s = fields[i].distance(px, py)
            val other = fields[i].gradient(px, py)
            val k = smoothing * (.5f - .5f * (n.x * other.x + n.y * other.y)).coerceIn(0f, 1f)
            if (k <= .000001f) {
                if (s <= d) { d = s; n = other }
            } else {
                val h = (.5f + .5f * (s - d) / k).coerceIn(0f, 1f)
                d = s + (d - s) * h - k * h * (1f - h)
                n = other + (n - other) * h
            }
        }
        val transformed = Offset(n.x * ix, n.y * iy)
        val m = max(transformed.getDistance(), .0001f)
        distance = d / m
        normal = transformed / m
    }
}

/**
 * A separable discretization of CASDFGaussian's exp(-x*x/(2*sigma*sigma)) kernel.
 * CPU roots and the F16 shader buffer use these same texel centers and bilinear samples.
 * The four-pixel sigma bounds the kernel work, as the native renderer bounds its narrow
 * kernel after downsampling. This is a numerical Gaussian approximation, not a shape fit.
 */
private class DesktopMenuGaussianField {
    var origin: Offset = Offset.Zero
        private set
    var step: Float = 1f
        private set
    var width: Int = 0
        private set
    var height: Int = 0
        private set
    var rgba: FloatArray = EmptyBuffer
        private set
    var generation: Long = 0L
        private set
    private var geometry: DesktopMenuContour? = null
    private var active = false
    private var raw = EmptyBuffer
    private var horizontal = EmptyBuffer
    private val weights = FloatArray(17)

    fun update(contour: DesktopMenuContour): DesktopMenuGaussianField? {
        if (geometry == contour) return if (active) this else null
        geometry = contour
        val sigma = contour.smoothing.coerceAtLeast(0f)
        if (!sigma.isFinite() || sigma <= 0.000001f) {
            return deactivate()
        }
        step = max(2f, sigma / 4f)
        val localSigma = sigma / step
        val maximumRadius = ceil(localSigma * 4f).toInt().coerceAtMost(weights.lastIndex)
        var sum = 0f
        for (index in 0..maximumRadius) {
            val value = exp(-index * index / (2f * localSigma * localSigma))
            weights[index] = value
            sum += if (index == 0) value else value * 2f
        }
        for (index in 0..maximumRadius) weights[index] /= sum
        var radius = maximumRadius
        while (radius > 0 && weights[radius] < 0.002f) radius--
        if (radius == 0) {
            return deactivate()
        }
        sum = weights[0]
        for (index in 1..radius) sum += weights[index] * 2f
        for (index in 0..radius) weights[index] /= sum

        val bounds = contour.exteriorBounds()
        // Coverage probes the field one pixel beyond the moving skin. Keep an output
        // texel on every side so those derivatives never hit the texture clamp. Moving
        // by one whole step preserves the original interior sampling lattice.
        origin = bounds.topLeft - Offset(step, step)
        width = max(2, ceil(bounds.width / step).toInt() + 1) + 2
        height = max(2, ceil(bounds.height / step).toInt() + 1) + 2
        val paddedWidth = width + radius * 2
        val paddedHeight = height + radius * 2
        // Keep software frames bounded even if the app supplies unusually large menu geometry.
        if (width !in 2..512 || height !in 2..512 || paddedWidth * paddedHeight > 58_000) return deactivate()
        val rawSize = paddedWidth * paddedHeight * 3
        val horizontalSize = width * paddedHeight * 3
        val outputSize = width * height * 4
        if (rgba.size < outputSize) {
            val capacity = bufferCapacity(rgba.size, outputSize)
            // Every active texel is overwritten below. Drop the old backing before allocating
            // its replacement so a GC during growth can reclaim it instead of retaining both.
            rgba = EmptyBuffer
            rgba = FloatArray(capacity)
        }

        if (raw.size < rawSize) {
            val capacity = bufferCapacity(raw.size, rawSize)
            raw = EmptyBuffer
            raw = FloatArray(capacity)
        }
        if (horizontal.size < horizontalSize) {
            val capacity = bufferCapacity(horizontal.size, horizontalSize)
            horizontal = EmptyBuffer
            horizontal = FloatArray(capacity)
        }

        // The halo evaluates the actual analytic field, so convolution never samples an
        // artificial transparent or clamped boundary around the source orb or the menu.
        for (row in 0 until paddedHeight) {
            val y = origin.y + (row - radius) * step
            for (column in 0 until paddedWidth) {
                contour.rawSample(origin.x + (column - radius) * step, y, raw,
                    (row * paddedWidth + column) * 3)
            }
        }
        for (row in 0 until paddedHeight) {
            for (column in 0 until width) {
                val center = (row * paddedWidth + column + radius) * 3
                var distance = raw[center] * weights[0]
                var nx = raw[center + 1] * weights[0]
                var ny = raw[center + 2] * weights[0]
                for (offset in 1..radius) {
                    val left = center - offset * 3
                    val right = center + offset * 3
                    val weight = weights[offset]
                    distance += (raw[left] + raw[right]) * weight
                    nx += (raw[left + 1] + raw[right + 1]) * weight
                    ny += (raw[left + 2] + raw[right + 2]) * weight
                }
                val output = (row * width + column) * 3
                horizontal[output] = distance
                horizontal[output + 1] = nx
                horizontal[output + 2] = ny
            }
        }
        for (row in 0 until height) {
            for (column in 0 until width) {
                val center = ((row + radius) * width + column) * 3
                var distance = horizontal[center] * weights[0]
                var nx = horizontal[center + 1] * weights[0]
                var ny = horizontal[center + 2] * weights[0]
                for (offset in 1..radius) {
                    val above = center - offset * width * 3
                    val below = center + offset * width * 3
                    val weight = weights[offset]
                    distance += (horizontal[above] + horizontal[below]) * weight
                    nx += (horizontal[above + 1] + horizontal[below + 1]) * weight
                    ny += (horizontal[above + 2] + horizontal[below + 2]) * weight
                }
                // Native sdf_gaussian_resolve divides R by convolved A and normalizes GB.
                // A is one throughout this analytic field and its complete padded halo.
                val length = sqrt(nx * nx + ny * ny)
                val output = (row * width + column) * 4
                rgba[output] = distance
                rgba[output + 1] = if (length > 0.000001f) nx / length else 0f
                rgba[output + 2] = if (length > 0.000001f) ny / length else 0f
                rgba[output + 3] = 1f
            }
        }
        active = true
        generation++
        return this
    }

    private fun deactivate(): DesktopMenuGaussianField? {
        active = false
        rgba = EmptyBuffer
        raw = EmptyBuffer
        horizontal = EmptyBuffer
        return null
    }

    private fun bufferCapacity(previous: Int, required: Int): Int =
        maxOf(required.toLong(), previous.toLong() + maxOf(previous / 4, 4096))
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun distance(x: Float, y: Float): Float {
        val fx = ((x - origin.x) / step).coerceIn(0f, (width - 1).toFloat())
        val fy = ((y - origin.y) / step).coerceIn(0f, (height - 1).toFloat())
        val column = fx.toInt().coerceAtMost(width - 2)
        val row = fy.toInt().coerceAtMost(height - 2)
        val tx = fx - column
        val ty = fy - row
        val index = (row * width + column) * 4
        val a = rgba[index]
        val b = rgba[index + 4]
        val c = rgba[index + width * 4]
        val d = rgba[index + width * 4 + 4]
        return (a + (b - a) * tx) * (1f - ty) + (c + (d - c) * tx) * ty
    }

    private companion object {
        val EmptyBuffer = FloatArray(0)
    }
}

/** CASDF continuous-corner sampler, evaluated in its isotropic layer coordinate space. */
private class RoundedMenuField(bounds: Rect, radii: Offset, private val normalMix: Float = .5f) {
    private val centerX = bounds.center.x
    private val centerY = bounds.center.y
    private val radiusX = radii.x.coerceAtLeast(0.01f)
    private val radiusY = radii.y.coerceAtLeast(0.01f)
    private val radius = min(radiusX, radiusY)
    private val inverseAxisX = radius / radiusX
    private val inverseAxisY = radius / radiusY
    private val halfWidth = bounds.width / 2f * inverseAxisX
    private val halfHeight = bounds.height / 2f * inverseAxisY
    private val expandedRadius = radius * CornerExpansion
    private val curvatureX = (2.8915570351735034f - 1.4457785175867517f * (halfWidth * 2f) / expandedRadius).coerceIn(0f, 1f)
    private val curvatureY = (2.8915570351735034f - 1.4457785175867517f * (halfHeight * 2f) / expandedRadius).coerceIn(0f, 1f)
    private val baseRadius = radius * (CornerExpansion - CornerAdjustment * max(curvatureX, curvatureY))
    private val circular = curvatureX == 1f && curvatureY == 1f
    val cornerAspect = max(radiusX, radiusY) / radius

    fun distance(x: Float, y: Float): Float {
        val qx = abs((x - centerX) * inverseAxisX) - halfWidth
        val qy = abs((y - centerY) * inverseAxisY) - halfHeight
        val circularX = qx + baseRadius
        val circularY = qy + baseRadius
        val interior = min(max(circularX, circularY), 0f)
        if (circular) {
            val dx = max(circularX, 0f)
            val dy = max(circularY, 0f)
            return interior + sqrt(dx * dx + dy * dy) - radius
        }
        val ux = (qx + expandedRadius) / expandedRadius
        val uy = (qy + expandedRadius) / expandedRadius
        val zx = max(ux, 0f)
        val zy = max(uy, 0f)
        val maximum = max(zx, zy)
        val t = if (maximum > 0f) min(zx, zy) / maximum else 0f
        val length = sqrt(zx * zx + zy * zy)
        val polynomial = ((((-0.9260540008544922f * t + 3.1560099124908447f) * t -
            3.6412200927734375f) * t + 1.268030047416687f) * t + 0.2685309946537018f) * t * t
        val continuous = length + 1f - 1f / (1f - polynomial * min(length, 1f))
        val ax = max(CornerExpansion * ux - CornerAdjustment, 0f)
        val ay = max(CornerExpansion * uy - CornerAdjustment, 0f)
        val correction = 0.3458344340324402f - continuous + 0.6541655659675598f * sqrt(ax * ax + ay * ay)
        val weight = ((if (zx < zy) 1f else -1f) * (t - 1f) + 0.5f).coerceIn(0f, 1f)
        val corner = continuous - 1f + correction * (curvatureX + (curvatureY - curvatureX) * weight)
        return interior + expandedRadius * corner
    }

    fun gradient(x: Float, y: Float): Offset {
        val localX = (x - centerX) * inverseAxisX
        val localY = (y - centerY) * inverseAxisY
        val qx = abs(localX) - halfWidth + baseRadius
        val qy = abs(localY) - halfHeight + baseRadius
        var nx = max(qx, 0f)
        var ny = max(qy, 0f)
        val cornerLength = sqrt(nx * nx + ny * ny)
        if (cornerLength > 0.000001f) {
            nx /= cornerLength
            ny /= cornerLength
        } else if (qx > qy) {
            nx = 1f
            ny = 0f
        } else {
            nx = 0f
            ny = 1f
        }
        if (localX < 0f) nx = -nx
        if (localY < 0f) ny = -ny
        var ovalX = localX
        var ovalY = localY * halfWidth / halfHeight.coerceAtLeast(0.000001f)
        val ovalLength = sqrt(ovalX * ovalX + ovalY * ovalY)
        if (ovalLength > 0.000001f) {
            ovalX /= ovalLength
            ovalY /= ovalLength
        } else {
            ovalX = nx
            ovalY = ny
        }
        // LiquidMorph uses .5; the tab platter's two existing SDF elements use zero.
        // Retain the original .5 arithmetic for the menu's native/Java field oracle.
        if (normalMix == .5f) {
            nx += ovalX
            ny += ovalY
        } else {
            nx += (ovalX - nx) * normalMix
            ny += (ovalY - ny) * normalMix
        }
        val length = sqrt(nx * nx + ny * ny)
        if (length <= 0.000001f) return Offset.Zero
        // CASDF applies the inverse affine normal transform after normalization. Its
        // magnitude carries the distance scale and is retained for the union's dot product.
        return Offset(nx / length * inverseAxisX, ny / length * inverseAxisY)
    }

    private companion object {
        const val CornerExpansion = 1.5286649465560913f
        const val CornerAdjustment = 0.5286649465560913f
    }
}
