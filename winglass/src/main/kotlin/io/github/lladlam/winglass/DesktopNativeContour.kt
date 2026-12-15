// Ported from Glasmio, Copyright 2026 NEORUAA (Apache-2.0).
// GlassSdf.kt and NativeGlassEdges.kt, c0c1950.
package io.github.lladlam.winglass

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

internal fun desktopGlassCornerRadii(shape: Shape, outline: Outline, size: Size,
    direction: LayoutDirection, density: Density): FloatArray {
    val limit = size.minDimension / 2f
    fun bounded(a: Float, b: Float, c: Float, d: Float) =
        floatArrayOf(a.coerceIn(0f, limit), b.coerceIn(0f, limit),
            c.coerceIn(0f, limit), d.coerceIn(0f, limit))
    if (shape is CornerBasedShape) {
        val ltr = direction == LayoutDirection.Ltr
        return bounded((if (ltr) shape.topStart else shape.topEnd).toPx(size, density),
            (if (ltr) shape.topEnd else shape.topStart).toPx(size, density),
            (if (ltr) shape.bottomEnd else shape.bottomStart).toPx(size, density),
            (if (ltr) shape.bottomStart else shape.bottomEnd).toPx(size, density))
    }
    return when (outline) {
        is Outline.Rectangle -> FloatArray(4)
        is Outline.Rounded -> bounded(outline.roundRect.topLeftCornerRadius.x, outline.roundRect.topRightCornerRadius.x,
            outline.roundRect.bottomRightCornerRadius.x, outline.roundRect.bottomLeftCornerRadius.x)
        is Outline.Generic -> FloatArray(4) { limit }
    }
}

internal const val DesktopNativeContour = """
uniform float4 cornerRadii;

float2 nativeGlassSafeNormal(float2 v) {
    return v / max(length(v), 0.000001);
}
float radiusAt(float2 p) {
    return p.y < extent.y
        ? (p.x < extent.x ? cornerRadii.x : cornerRadii.y)
        : (p.x < extent.x ? cornerRadii.w : cornerRadii.z);
}

float3 glassBoundaryField(float2 p) {
    float2 halfExtent = extent;
    float2 point = p - halfExtent;
    float radius = radiusAt(p);
    if (radius <= 0.000001) {
        float2 edge = abs(point) - halfExtent;
        float2 signs = float2(point.x < 0.0 ? -1.0 : 1.0, point.y < 0.0 ? -1.0 : 1.0);
        float2 normal = signs * (edge.x > edge.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
        return float3(max(edge.x, edge.y), normal);
    }
    radius = max(radius, 0.001);
    float2 fieldExtent = halfExtent;
    float2 local = point;
    float2 circle;

    float expandedRadius = radius * 1.5286649465560913;
    float2 curvature = clamp(2.8915570351735034 -
        1.4457785175867517 * (fieldExtent * 2.0) / expandedRadius, 0.0, 1.0);
    float baseRadius = mix(expandedRadius, radius, max(curvature.x, curvature.y));
    float2 edge = abs(local) - fieldExtent;
    circle = edge + baseRadius;
    float interior = min(max(circle.x, circle.y), 0.0);
    float2 z = max((edge + expandedRadius) / expandedRadius, 0.0);
    float largest = max(z.x, z.y);
    float t = largest > 0.0 ? clamp(min(z.x, z.y) / largest, 0.0, 1.0) : 0.0;
    float d = length(z);
    float polynomial = ((((-0.926054 * t + 3.15601) * t - 3.64122) * t +
        1.26803) * t + 0.268531) * t * t;
    float raw = d + 1.0 - 1.0 / (1.0 - polynomial * clamp(d, 0.0, 1.0));
    float alternate = 0.3458344340324402 +
        0.6541655659675598 * length(max(1.5286649465560913 * z - 0.528665, 0.0));
    float weight = clamp((z.y > z.x ? 1.0 : -1.0) * (t - 1.0) + 0.5, 0.0, 1.0);
    float corrected = mix(mix(raw, alternate, curvature.x), mix(raw, alternate, curvature.y), weight);
    float distance = interior + expandedRadius * float(half(corrected - 1.0));

    float2 positiveNormal = nativeGlassSafeNormal(max(circle, 0.0));
    if (positiveNormal.x + positiveNormal.y <= 0.0)
        positiveNormal = circle.x > circle.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    float2 normal = positiveNormal * float2(local.x < 0.0 ? -1.0 : 1.0, local.y < 0.0 ? -1.0 : 1.0);
    return float3(distance, nativeGlassSafeNormal(normal));
}

"""

internal const val DesktopNativeEdges = """

float nativeGaussianTail(float value) {
    float x = clamp(value, -2.0, 2.0);
    float q = x * x;
    return (((0.00295448 * q - 0.03445430) * q + 0.168213) * q - 0.560546) * x + 0.5;
}
float nativeHighlightStrip(float depth, float height, float curvature, float aa) {
    float u = clamp(depth / max(height, 0.000001), 0.0, 1.0);
    float profile = mix(u < 1.0 ? 1.0 : 0.0, 1.0 - u, curvature);
    return profile * clamp(depth / aa + 0.5, 0.0, 1.0)
        * clamp((height - depth) / aa + 0.5, 0.0, 1.0);
}
float nativeHighlightAngular(float alignment, float threshold) {
    return clamp((alignment - threshold) / max(1.0 - threshold, 0.000001), 0.0, 1.0);
}
float nativeHighlightBias(float coverage, float bias) {
    return coverage / max(1.0 + bias * (1.0 - coverage), 0.000001);
}
float nativeGlassShapeCoverage(float3 field, float shapeAlpha) {
    float aa = max(abs(field.y) + abs(field.z), 0.0001);
    return clamp(.5 - field.x / aa, 0.0, 1.0) * shapeAlpha;
}
float nativeGlassStrokeKeyFill(float3 field, float density, float shapeAlpha, float threshold) {
    float aa = max(abs(field.y) + abs(field.z), .0001);
    float coverage = nativeGlassShapeCoverage(field, shapeAlpha);
    float height = .5333333333333333 * density;
    // Captured height + offset == 0 and offset < 0 selects stroke_mode in the CPU builder.
    float strip = (1.0 - coverage) * clamp((height - field.x) / aa + .5, 0.0, 1.0) * shapeAlpha;
    float key = strip * nativeHighlightAngular(field.y, threshold);
    float fill = strip * nativeHighlightAngular(-field.y, threshold);
    return nativeHighlightBias(key, .5) + nativeHighlightBias(fill, .5);
}
float nativeGlassRingCoverage(float shiftedDistance, float coverage, float density, float clear) {
    float a = shiftedDistance / (5.0 * density) * .7071067811865476;
    float b = (shiftedDistance + 4.0 * density) / (5.0 * density) * .7071067811865476;
    return clamp(nativeGaussianTail(a) - nativeGaussianTail(b), 0.0, 1.0)
        * .06 * (1.0 - clear) * coverage;
}
float4 nativeGlassBackgroundCompletion(float4 coveredFace, float3 original, float3 originalFace,
    float keyFill, float faceOpacity, float colorBias) {
    if (keyFill <= .000001) return coveredFace;
    float alpha = coveredFace.a;
    float3 color = coveredFace.rgb;
    if (alpha < 1.0) {
        float3 corrected = colorBias < 0.0 ? min(originalFace, original) : max(originalFace, original);
        float3 completion = mix(original, corrected, faceOpacity * keyFill);
        color += (1.0 - alpha) * completion;
    }
    color *= 1.0 + colorBias * keyFill * (3.0 - 2.0 * color);
    float extendedAlpha = alpha + (1.0 - alpha) * keyFill;
    if (alpha < 1.0) color -= (1.0 - extendedAlpha) * original;
    // Backdrop-relative RGB may be signed. Coverage and completion must not clamp it.
    return float4(color, extendedAlpha);
}


uniform float nativeEdgeDark;
uniform float nativeEdgeClear;


float2 nativeGlassBackgroundEdgeMasks(float2 position) {
    float2 p = position;
    float3 field = glassBoundaryField(p);
    float d = field.x;
    float2 n = field.yz;
    float aa = max(abs(n.x) + abs(n.y), 0.0001);
    float density = max(edgeWidth, 0.0001);
    float depth = -(d - 0.5333333333333333 * density);
    float profile = nativeHighlightStrip(depth, 0.5333333333333333 * density, 0.75, aa);
    float clear = clamp(nativeEdgeClear, 0.0, 1.0);
    float threshold = mix(cos(mix(1.8500490071139892, 1.3089969389957472, clamp(nativeEdgeDark, 0.0, 1.0))),
        cos(1.3089969389957472), clear);
    float key = profile * nativeHighlightAngular(n.x, threshold);
    float fill = profile * nativeHighlightAngular(-n.x, threshold);
    float highlight = nativeHighlightBias(key, 0.5) + nativeHighlightBias(fill, 0.5);
    float ring = 0.0;
    if (clear < 1.0) {
        float shifted = glassBoundaryField(p - float2(0.0, 8.0 * density)).x;
        float a = shifted / (5.0 * density) * 0.7071067811865476;
        float b = (shifted + 4.0 * density) / (5.0 * density) * 0.7071067811865476;
        ring = clamp(nativeGaussianTail(a) - nativeGaussianTail(b), 0.0, 1.0) * 0.06 * (1.0 - clear);
    }
    return float2(highlight, ring);
}
half4 nativeApplyGlassBackgroundEdges(half4 target, float2 masks, float opacity) {
    float highlight = masks.x;
    float ring = masks.y;
    half4 result = target * half(1.0 - ring);
    result.a += half(ring);
    result.rgb *= half3(1.0) + half(-0.3 * highlight) * (half3(3.0) - 2.0 * result.rgb);
    return mix(target, result, half(opacity));
}
half4 nativeGlassBackgroundEdges(half4 target, float2 position) {
    return nativeApplyGlassBackgroundEdges(target, nativeGlassBackgroundEdgeMasks(position), 1.0);
}

"""
