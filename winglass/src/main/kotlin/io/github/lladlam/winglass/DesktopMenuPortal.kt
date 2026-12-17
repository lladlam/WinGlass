// Menu portal equation adapted from Glasmio (c0c1950), Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class DesktopMenuContentTransform(val topLeft: Offset, val scale: Offset)
internal fun desktopMenuContentTransform(
    target: Rect, menu: Rect, zoom: Float,
): DesktopMenuContentTransform {
    val sx = ((menu.width / target.width) * zoom).coerceIn(.01f, 3f)
    val sy = ((menu.height / target.height) * zoom).coerceIn(.01f, 3f)
    return DesktopMenuContentTransform(menu.center - Offset(target.width * sx, target.height * sy) / 2f, Offset(sx, sy))
}

internal fun RuntimeShaderBuilder.bindMenuGeometry(menu: DesktopMenuGeometry) {
    val a = menu.incoming
    val b = menu.outgoing ?: a
    uniform("incoming", a.center.x, a.center.y, a.width / 2, a.height / 2)
    uniform("outgoing", b.center.x, b.center.y, b.width / 2, b.height / 2)
    uniform("incomingRadii", menu.frame.radiusX, menu.frame.radiusY)
    uniform("outgoingRadii", menu.frame.sourceRadiusX, menu.frame.sourceRadiusY)
    uniform("merge", menu.frame.smoothing, if (menu.outgoing != null) 1f else 0f)
    if (menu.toolbarOutline == null) return
    val scale = menu.toolbarScale
    val outline = menu.toolbarOutline
    if (scale != null && outline != null) {
        bindToolbarUnion(DesktopToolbarUnion(outline.capsules, outline.smoothness))
        uniform("outgoingToolbar", 1f / scale.x, 1f / scale.y, menu.toolbarMix)
    } else {
        uniform("outgoingToolbar", 0f, 0f, 0f)
    }
}

internal fun desktopMenuPortalShader(field: String = DesktopMenuField): String = field + """
uniform shader menuContent;
uniform float2 contentOrigin;
uniform float2 contentScale;
uniform float2 padding;
uniform float4 portal; // positive lens height, signed refraction, foreground alpha, reserved

half4 main(float2 local) {
    float2 point = contentOrigin + local * contentScale;
    float3 field = glassBoundaryField(point);
    float inside = -field.x;
    float aa = max(abs(field.y) + abs(field.z), .0001);
    float coverage = inside < -5.0 ? 0.0 : clamp(inside / aa + .5, 0.0, 1.0);
    if (coverage < .0039215686) return half4(0.0);
    float t = clamp(inside / max(portal.x, .0001), 0.0, 1.0);
    float profile = sqrt(max(1.0 - (1.0 - t) * (1.0 - t), 0.0));
    float innerAA = clamp((portal.x - inside) / aa + .5, 0.0, 1.0);
    float2 warp = portal.y * field.yz * (1.0 - profile) * innerAA;
    return menuContent.eval(local + padding + warp / contentScale) * half(coverage * portal.z);
}
"""

private val analyticMenuPortal by lazy { RuntimeEffect.makeForShader(desktopMenuPortalShader()) }
private val smoothMenuPortal by lazy { RuntimeEffect.makeForShader(desktopMenuPortalShader(DesktopMenuGaussianFieldShader)) }
private val groupedMenuPortal by lazy { RuntimeEffect.makeForShader(desktopMenuPortalShader(DesktopGroupedMenuField)) }
private val groupedSmoothMenuPortal by lazy {
    RuntimeEffect.makeForShader(desktopMenuPortalShader(DesktopGroupedMenuGaussianFieldShader))
}

/** Retained allocations, bounded to the menu's own text/icon layer. Never copies the desktop. */
internal class DesktopMenuPortalBuffers(
    private val precision: GlassWorkingPrecision = GlassWorkingPrecision.Sdr8,
) : AutoCloseable {
    private var source: Surface? = null
    private var blurred: Surface? = null

    private fun buffer(width: Int, height: Int, blur: Boolean): Surface {
        (if (blur) blurred else source)?.let {
            if (it.width == width && it.height == height) return it
            it.close()
        }
        return precision.makeSurface(width, height).also { if (blur) blurred = it else source = it }
    }

    fun draw(
        scope: ContentDrawScope,
        geometry: DesktopMenuGeometry,
        transform: DesktopMenuContentTransform,
        alpha: Float,
        blurPx: Float = geometry.frame.portalBlur * geometry.extraMenuLensWeight + geometry.frame.contentBlur,
        gaussian: DesktopMenuGaussianCache? = null,
    ) {
        if (alpha < .004f || scope.size.width <= 0f || scope.size.height <= 0f) return
        val lensWeight = geometry.extraMenuLensWeight
        val lensAmount = geometry.frame.lensAmount * lensWeight
        val lensHeight = geometry.frame.lensHeight * lensWeight
        val physicalBlur = blurPx.coerceIn(0f, 16f)
        val sx = transform.scale.x
        val sy = transform.scale.y
        // Blur in physical pixels, prior to applying the displacement. Downscaled content
        // needs proportionally more padding in texture space. Bound the temporary allocations.
        val sigmaX = (physicalBlur / sx).coerceAtMost(24f)
        val sigmaY = (physicalBlur / sy).coerceAtMost(24f)
        val px = ceil(sigmaX * 4f).toInt() + 2
        val py = ceil(sigmaY * 4f).toInt() + 2
        val width = scope.size.width.roundToInt() + 2 * px
        val height = scope.size.height.roundToInt() + 2 * py
        if (width <= 0 || height <= 0) return
        if (width.toLong() * height > 4_194_304) {
            scope.drawContent()
            return
        }
        val src = buffer(width, height, false)
        val canvas = scope.drawContext.canvas
        src.canvas.clear(0)
        src.canvas.save()
        try {
            src.canvas.translate(px.toFloat(), py.toFloat())
            scope.drawContext.canvas = src.canvas.asComposeCanvas()
            scope.drawContent()
        } finally {
            scope.drawContext.canvas = canvas
            src.canvas.restore()
        }
        val filtered = if (physicalBlur > .08f) {
            buffer(width, height, true).also { dst ->
                dst.canvas.clear(0)
                ImageFilter.makeBlur(sigmaX, sigmaY, FilterTileMode.DECAL).use { blur ->
                    Paint().use { paint ->
                        paint.imageFilter = blur
                        src.makeImageSnapshot().use { dst.canvas.drawImage(it, 0f, 0f, paint) }
                    }
                }
            }
        } else src
        val a = geometry.paintBounds
        val o = transform.topLeft
        val dest = org.jetbrains.skia.Rect.makeLTRB(
            maxOf((a.left - o.x) / sx, -px.toFloat() - kotlin.math.abs(lensAmount) / sx),
            maxOf((a.top - o.y) / sy, -py.toFloat() - kotlin.math.abs(lensAmount) / sy),
            minOf((a.right - o.x) / sx, scope.size.width + px + kotlin.math.abs(lensAmount) / sx),
            minOf((a.bottom - o.y) / sy, scope.size.height + py + kotlin.math.abs(lensAmount) / sy),
        )
        filtered.makeImageSnapshot().use { image ->
            image.makeShader(FilterTileMode.DECAL, FilterTileMode.DECAL, SamplingMode.LINEAR).use { texture ->
                val effect = if (geometry.toolbarOutline != null) {
                    if (gaussian != null) groupedSmoothMenuPortal else groupedMenuPortal
                } else if (gaussian != null) smoothMenuPortal else analyticMenuPortal
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.bindMenuGeometry(geometry)
                    gaussian?.bind(builder)
                    builder.child("menuContent", texture)
                    builder.uniform("contentOrigin", o.x, o.y)
                    builder.uniform("contentScale", sx, sy)
                    builder.uniform("padding", px.toFloat(), py.toFloat())
                    builder.uniform("portal", lensHeight, lensAmount, alpha, 0f)
                    builder.makeShader().use { shader ->
                        Paint().use { paint ->
                            paint.shader = shader
                            canvas.skiaCanvas.drawRect(dest, paint)
                        }
                    }
                }
            }
        }
    }

    override fun close() {
        source?.close()
        blurred?.close()
        source = null
        blurred = null
    }
}
