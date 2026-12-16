// Desktop Skia adaptation of Glasmio c0c1950's separable progressive blur (Apache-2.0).
package io.github.lladlam.winglass.ui

import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

private const val maxSheetBlurRadiusPx = 32f

private fun sheetProgressivePass(vertical: Boolean): RuntimeEffect {
    val axis = if (vertical) "y" else "x"
    val direction = if (vertical) "float2(0.0, 1.0)" else "float2(1.0, 0.0)"
    val output = if (vertical) "filtered * min(radius / 1.5, 1.0) * reveal" else "filtered"
    return RuntimeEffect.makeForShader("""
        uniform shader content;
        uniform float extent;
        uniform float sweep;
        uniform float maxRadius;
        uniform float reveal;

        bool valid(float2 point) {
            return point.$axis >= 0.5 && point.$axis <= extent - 0.5;
        }

        half4 main(float2 point) {
            float intensity = clamp((1.0 - point.y / sweep) / 0.58, 0.0, 1.0);
            float radius = maxRadius * intensity;
            float reach = floor(radius);
            float sigma = max(radius * 0.5, 1.0);
            float inverseVariance = 1.0 / (sigma * sigma);
            float next = exp(-0.5 * inverseVariance);
            float step = exp(-inverseVariance);
            float weight = 1.0;
            float total = 1.0;
            float4 sum = float4(content.eval(point));
            float2 axis = $direction;
            // Pair adjacent Gaussian taps through bilinear interpolation. At
            // the boundary keep the in-range tap and renormalize instead.
            for (int n = 1; n <= 32; n += 2) {
                float i = float(n);
                if (i > reach) break;
                weight *= next;
                next *= step;
                float a = weight;
                float b = 0.0;
                if (i + 1.0 <= reach) {
                    weight *= next;
                    next *= step;
                    b = weight;
                }
                float pairWeight = a + b;
                float offset = i + b / pairWeight;
                float2 p0 = point - i * axis;
                float2 m = point - (i + 1.0) * axis;
                if (valid(p0)) {
                    if (b > 0.0 && valid(m)) {
                        sum += float4(content.eval(point - offset * axis)) * pairWeight;
                        total += pairWeight;
                    } else {
                        sum += float4(content.eval(p0)) * a;
                        total += a;
                    }
                }
                float2 p1 = point + i * axis;
                float2 p = point + (i + 1.0) * axis;
                if (valid(p1)) {
                    if (b > 0.0 && valid(p)) {
                        sum += float4(content.eval(point + offset * axis)) * pairWeight;
                        total += pairWeight;
                    } else {
                        sum += float4(content.eval(p1)) * a;
                        total += a;
                    }
                }
            }
            half4 filtered = half4(sum / total);
            return $output;
        }
    """.trimIndent())
}

private val sheetHorizontalPass by lazy { sheetProgressivePass(vertical = false) }
private val sheetVerticalPass by lazy { sheetProgressivePass(vertical = true) }

internal fun desktopSheetProgressiveShader(
    content: Shader,
    vertical: Boolean,
    extent: Float,
    sweep: Float,
    radius: Float,
    reveal: Float,
): Shader = RuntimeShaderBuilder(if (vertical) sheetVerticalPass else sheetHorizontalPass).use {
    it.child("content", content)
    it.uniform("extent", extent.coerceAtLeast(1f))
    it.uniform("sweep", sweep.coerceAtLeast(1f))
    it.uniform("maxRadius", radius.coerceIn(0f, maxSheetBlurRadiusPx))
    it.uniform("reveal", reveal.coerceIn(0f, 1f))
    it.makeShader()
}
