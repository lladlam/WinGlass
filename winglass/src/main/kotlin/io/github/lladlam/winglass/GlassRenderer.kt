package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

private val glassEffect by lazy { RuntimeEffect.makeForShader(GlassShader) }

internal fun DrawScope.drawGlass(
    backdrop: Shader,
    source: LayoutCoordinates,
    surface: LayoutCoordinates,
    corner: Float,
    blur: Float,
    refraction: Float,
    tint: Color,
    magnification: Float = 1f,
    sampleTarget: Offset? = null,
    adaptiveAppearance: Boolean = false,
) {
    val sameRoot = source.findRootCoordinates() === surface.findRootCoordinates()
    fun map(position: Offset): Offset = if (sameRoot) source.localPositionOf(surface, position)
        else source.screenToLocal(surface.localToScreen(position))
    val origin = map(Offset.Zero)
    val axisX = map(Offset(1f, 0f)) - origin
    val axisY = map(Offset(0f, 1f)) - origin
    if (!origin.isValid() || !axisX.isValid() || !axisY.isValid()) {
        drawRoundRect(tint.copy(alpha = 1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner))
        return
    }
    val zoom = magnification.coerceIn(0.1f, 10f)
    val halfWidth = size.width / 2f
    val halfHeight = size.height / 2f
    val sampleCenter = if (sampleTarget == null) origin + axisX * halfWidth + axisY * halfHeight
        else source.windowToLocal(sampleTarget)
    val sampleOrigin = sampleCenter - (axisX * halfWidth + axisY * halfHeight) / zoom
    val color = tint.convert(ColorSpaces.Srgb)
    RuntimeShaderBuilder(glassEffect).use { builder ->
        builder.child("backdrop", backdrop)
        builder.uniform("origin", sampleOrigin.x, sampleOrigin.y)
        builder.uniform("axisX", axisX.x / zoom, axisX.y / zoom)
        builder.uniform("axisY", axisY.x / zoom, axisY.y / zoom)
        builder.uniform("extent", halfWidth, halfHeight)
        builder.uniform("corner", corner)
        builder.uniform("blur", blur)
        builder.uniform("refraction", refraction)
        builder.uniform("edgeWidth", 1.dp.toPx())
        builder.uniform("tint", color.red, color.green, color.blue, color.alpha)
        builder.uniform("adaptive", if (adaptiveAppearance) 1f else 0f)
        builder.makeShader().use { shader ->
            Paint().use { paint ->
                paint.shader = shader
                drawContext.canvas.skiaCanvas.drawRect(Rect.makeWH(size.width, size.height), paint)
            }
        }
    }
}

private const val GlassShader = """
uniform shader backdrop;
uniform float2 origin;
uniform float2 axisX;
uniform float2 axisY;
uniform float2 extent;
uniform float corner;
uniform float blur;
uniform float refraction;
uniform float edgeWidth;
uniform float4 tint;
uniform float adaptive;

half4 sampleBackdrop(float2 position) {
    return backdrop.eval(origin + axisX * position.x + axisY * position.y);
}

float roundedDistance(float2 point) {
    float2 edge = abs(point) - extent + corner;
    return length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0) - corner;
}

half4 main(float2 xy) {
    float2 point = xy - extent;
    float distance = roundedDistance(point);
    float coverage = 1.0 - smoothstep(-0.5, 0.5, distance);
    if (coverage <= 0.0) return half4(0.0);

    float2 edge = abs(point) - extent + corner;
    float2 positiveNormal = max(edge, 0.0);
    if (dot(positiveNormal, positiveNormal) == 0.0) {
        positiveNormal = edge.x > edge.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    }
    float2 outward = normalize(positiveNormal) *
        float2(point.x < 0.0 ? -1.0 : 1.0, point.y < 0.0 ? -1.0 : 1.0);

    // Port of Glasmio's nativeGlassDisplacement (Copyright 2026 NEORUAA, Apache-2.0).
    float rim = max(1.0, min(min(extent.x, extent.y), 12.0 * edgeWidth));
    float u = clamp(-distance / rim, 0.0, 1.0);
    float displacement = refraction * (1.0 - clamp(sqrt(u * (2.0 - u)), 0.0, 1.0));
    float2 sample = xy - outward * displacement;

    half4 color = sampleBackdrop(sample);
    if (blur > 0.0) {
        color = color * 0.25
            + (sampleBackdrop(sample + float2( blur, 0.0))
             + sampleBackdrop(sample + float2(-blur, 0.0))
             + sampleBackdrop(sample + float2(0.0,  blur))
             + sampleBackdrop(sample + float2(0.0, -blur))) * 0.125
            + (sampleBackdrop(sample + float2( blur,  blur))
             + sampleBackdrop(sample + float2(-blur,  blur))
             + sampleBackdrop(sample + float2( blur, -blur))
             + sampleBackdrop(sample + float2(-blur, -blur))) * 0.0625;
    }
    float3 overlay = tint.rgb;
    if (adaptive > 0.0) {
        half4 center = sampleBackdrop(extent);
        float luminance = dot(float3(center.rgb), float3(0.2126, 0.7152, 0.0722));
        overlay = mix(float3(0.12), float3(0.96), smoothstep(0.34, 0.68, luminance));
    }
    half4 tinted = half4(overlay * tint.a, tint.a) + color * (1.0 - tint.a);
    float highlight = (1.0 - smoothstep(0.0, 2.0 * edgeWidth, -distance))
        * mix(0.12, 0.58, max(0.0, dot(outward, float2(-0.44, -0.90))));
    return (tinted * (1.0 - highlight) + half4(highlight)) * coverage;
}
"""
