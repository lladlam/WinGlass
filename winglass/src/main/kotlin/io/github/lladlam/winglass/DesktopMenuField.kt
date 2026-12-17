// Ported from Glasmio (c0c1950), copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame

internal data class ToolbarMenuOutline(
    val capsules: List<Rect>, val size: Size, val smoothness: Float,
    val adaptiveToneAtAcquisition: Float? = null,
)

internal data class DesktopMenuGeometry(
    val frame: LiquidMenuMorphFrame, val origin: Offset, val toolbarOutline: ToolbarMenuOutline? = null,
    val toolbarPress: ToolbarSharedPress? = null,
) {
    val incoming = frame.bounds.translate(-origin)
    val outgoing = frame.sourceLobe?.translate(-origin)
    val toolbarMix = if (toolbarOutline == null || outgoing?.isEmpty != false) 0f
        else frame.sourceOpacity.coerceIn(0f, 1f)
    val toolbarScale = if (toolbarMix > 0f && outgoing != null && toolbarOutline != null)
        Offset(outgoing.width / toolbarOutline.size.width, outgoing.height / toolbarOutline.size.height)
            .takeIf { it.isValid() && it.x >= .001f && it.y >= .001f } else null
    val toolbarInflation: Float get() = if (toolbarScale == null || toolbarOutline == null) 0f
        else maxOf(toolbarScale.x, toolbarScale.y) * toolbarOutline.smoothness * .25f
    val paintBounds: Rect get() {
        val second = outgoing ?: incoming
        fun aspect(x: Float, y: Float) = maxOf(x, y, .01f) / minOf(x, y).coerceAtLeast(.01f)
        val expansion = if (outgoing == null || frame.smoothing <= 0f) 0f else {
            frame.smoothing * .25f * maxOf(aspect(frame.radiusX, frame.radiusY),
                aspect(frame.sourceRadiusX, frame.sourceRadiusY))
        }
        return Rect(minOf(incoming.left, second.left), minOf(incoming.top, second.top),
            maxOf(incoming.right, second.right), maxOf(incoming.bottom, second.bottom))
            .inflate(expansion + toolbarInflation + 3f)
    }
}

private const val NativeGlassSafeNormal = """
float2 nativeGlassSafeNormal(float2 v) {
    return v / max(length(v), 0.000001);
}
"""

private const val NativeGlassRoundedDistance = """
    float expandedRadius = radius * 1.5286649465560913;
    float2 curvature = clamp(2.8915570351735034 -
        1.4457785175867517 * (extent * 2.0) / expandedRadius, 0.0, 1.0);
    float baseRadius = mix(expandedRadius, radius, max(curvature.x, curvature.y));
    float2 edge = abs(local) - extent;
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
"""

private const val NativeGlassRoundedNormal = """
    float2 positiveNormal = nativeGlassSafeNormal(max(circle, 0.0));
    if (positiveNormal.x + positiveNormal.y <= 0.0)
        positiveNormal = circle.x > circle.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    float2 normal = positiveNormal * float2(local.x < 0.0 ? -1.0 : 1.0, local.y < 0.0 ? -1.0 : 1.0);
"""

private const val NativeGlassSquareNormal = """        float2 edge = abs(point) - halfExtent;
        float2 signs = float2(point.x < 0.0 ? -1.0 : 1.0, point.y < 0.0 ? -1.0 : 1.0);
        float2 normal = signs * (edge.x > edge.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
"""

private const val NativeGlassRoundedAxes = """    float2 r = max(abs(radii), float2(0.001));
    float radius = min(r.x, r.y);
    float2 inverseAxis = radius / r;
    float2 local = point * inverseAxis;
    float2 extent = halfExtent * inverseAxis;
    float2 circle;
"""

internal const val NativeGlassSdfFunctions = NativeGlassSafeNormal + """
float3 nativeGlassRoundedField(float2 point, float2 halfExtent, float2 radii, float normalMix) {
    if (min(abs(radii.x), abs(radii.y)) <= 0.000001) {
""" + NativeGlassSquareNormal + """        float2 oval = nativeGlassSafeNormal(float2(point.x, point.y * halfExtent.x / max(halfExtent.y, 0.000001)));
        return float3(max(edge.x, edge.y), nativeGlassSafeNormal(mix(normal, oval, normalMix)));
    }
""" + NativeGlassRoundedAxes + NativeGlassRoundedDistance + NativeGlassRoundedNormal + """    float2 oval = nativeGlassSafeNormal(float2(local.x, local.y * extent.x / max(extent.y, 0.000001)));
    normal = nativeGlassSafeNormal(mix(normal, oval, normalMix));
    // The native field transforms this normalized gradient without a second normalization.
    return float3(distance, normal * inverseAxis);
}
"""


// Shared by stationary toolbar and menu source: use the same contact field and gradient.
internal const val NativeToolbarContactField = """
uniform float4 toolbarElements[16];
uniform float2 toolbarMix;
float3 toolbarContactField(float2 p) {
    float3 a = float3(100000.0, 0.0, -1.0);
    for (int i = 0; i < 16; ++i) {
        if (float(i) >= toolbarMix.x) break;
        float4 capsule = toolbarElements[i];
        float r = min(capsule.z, capsule.w);
        float3 b = nativeGlassRoundedField(p - capsule.xy, capsule.zw, float2(r), 0.0);
        if (i == 0) a = b;
        else {
            float k = toolbarMix.y * clamp(.5 - .5 * dot(a.yz, b.yz), 0.0, 1.0);
            float h = k <= .000001 ? (a.x < b.x ? 1.0 : 0.0)
                : clamp(.5 + .5 * (b.x - a.x) / k, 0.0, 1.0);
            a = float3(mix(b.x, a.x, h) - k * h * (1.0 - h), mix(b.yz, a.yz, h));
        }
    }
    return a;
}
"""

private const val MenuFieldUniforms = """
uniform float4 incoming;
uniform float2 incomingRadii;
uniform float4 outgoing;
uniform float2 outgoingRadii;
uniform float2 merge;
"""

private const val MenuFieldStart = """
float3 glassBoundaryField(float2 point) {
    float3 a = nativeGlassRoundedField(point - incoming.xy, incoming.zw, incomingRadii, .5);
    if (merge.y < .5) return a;
    float3 b = nativeGlassRoundedField(point - outgoing.xy, outgoing.zw, outgoingRadii, .5);
"""

private const val MenuFieldGroupedUniforms = """
uniform float3 outgoingToolbar; // inverse scale XY, contour weight
"""

private const val MenuFieldGroupedSource = """
    if (outgoingToolbar.z > .000001) {
        float3 raw = toolbarContactField((point - outgoing.xy) * outgoingToolbar.xy);
        float2 transformed = raw.yz * outgoingToolbar.xy;
        float m = max(length(transformed), .0001);
        b = mix(b, float3(raw.x / m, transformed / m), outgoingToolbar.z);
    }
"""

private const val MenuFieldEnd = """
    // The field only widens between opposing normals. Do not renormalize the interpolated gradient.
    float k = merge.x * clamp(.5 - .5 * dot(a.yz, b.yz), 0.0, 1.0);
    if (k <= .000001) return a.x < b.x ? a : b;
    float h = clamp(.5 + .5 * (a.x - b.x) / k, 0.0, 1.0);
    return float3(mix(a.x, b.x, h) - k * h * (1.0 - h), mix(a.yz, b.yz, h));
}
"""


internal const val DesktopMenuField = NativeGlassSdfFunctions + MenuFieldUniforms + MenuFieldStart + MenuFieldEnd
internal const val DesktopGroupedMenuField = NativeGlassSdfFunctions + NativeToolbarContactField +
    MenuFieldUniforms + MenuFieldGroupedUniforms + MenuFieldStart + MenuFieldGroupedSource + MenuFieldEnd
