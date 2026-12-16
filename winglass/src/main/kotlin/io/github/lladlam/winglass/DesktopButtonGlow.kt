// Press highlight mask and transfer ported from Glasmio c0c1950, Copyright 2026 NEORUAA, Apache-2.0.
package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.math.pow

private val pressMaskEffect by lazy { RuntimeEffect.makeForShader(DesktopButtonPressMask) }
private val pressBlender by lazy { RuntimeEffect.makeForBlender(DesktopButtonPressBlend).makeBlender(null) }

internal fun desktopButtonDodgeGain(dark: Boolean, tint: Color?): Float {
    val white = if (tint != null) {
        val rgb = tint.convert(ColorSpaces.Srgb)
        val luma = (.2126f * rgb.red + .7152f * rgb.green + .0722f * rgb.blue).coerceIn(0f, 1f)
        .7f - .45f * luma.pow(1.25f)
    } else if (dark) .75f else .4f
    return 1f / (1f - white)
}

internal fun DrawScope.drawDesktopButtonGlow(
    position: Offset, progress: Float, dissipation: Float, dark: Boolean, tint: Color?,
) {
    if (progress <= .001f || size.isEmpty() || !position.x.isFinite() || !position.y.isFinite()) return
    val t = desktopButtonSizeProgress(size, density)
    val opacity = progress.coerceIn(0f, 1f)
    val radius = minOf(size.minDimension * .75f, 80f * density) * (1f + 3f * dissipation.coerceIn(0f, 1f))
    val gain = desktopButtonDodgeGain(dark, tint)
    RuntimeShaderBuilder(pressMaskEffect).use { builder ->
        builder.uniform("pressCenter", position.x.coerceIn(0f, size.width), position.y.coerceIn(0f, size.height))
        builder.uniform("pressRadius", radius, radius)
        builder.uniform("pressOpacity", opacity * (1f - t),
            opacity * if (size.maxDimension / density < 120f) 1f else .3f - .1f * t)
        builder.uniform("pressDodgeGain", gain)
        builder.makeShader().use { shader ->
            Paint().use { paint ->
                paint.shader = shader
                paint.blender = pressBlender
                drawContext.canvas.skiaCanvas.drawRect(Rect.makeWH(size.width, size.height), paint)
            }
        }
    }
}

internal const val NativeVibrantColorMatrixTransferFunctions = """
float4 nativeVibrantColorMatrixApply(float4 mask, float4 sampledBackdrop,
    float4 row0, float4 row1, float4 row2, float4 row3, float4 bias, float2 clampParameters) {
    float4 inputColor = float4(sampledBackdrop.rgb / max(sampledBackdrop.a, 0.000001), sampledBackdrop.a);
    float4 transformed = float4(dot(row0, inputColor), dot(row1, inputColor),
        dot(row2, inputColor), dot(row3, inputColor)) + bias;
    float matrixAlpha = clamp(transformed.a, 0.0, 1.0);
    float4 result = float4(transformed.rgb * matrixAlpha, matrixAlpha) * mask.a;
    if (clampParameters.x > 0.0) {
        float3 straight = result.rgb / max(result.a, 0.000001);
        if (clampParameters.y > 0.0) {
            float maximum = max(max(straight.r, straight.g), straight.b);
            if (maximum > clampParameters.x) straight *= clampParameters.x / maximum;
        } else {
            straight = clamp(straight, float3(-0.75), float3(clampParameters.x));
        }
        result.rgb = straight * result.a;
    }
    return result;
}
float4 nativeVibrantColorMatrixApplyOver(float4 mask, float4 sampledBackdrop, float4 destination,
    float4 row0, float4 row1, float4 row2, float4 row3, float4 bias, float2 clampParameters) {
    float4 source = nativeVibrantColorMatrixApply(mask, sampledBackdrop,
        row0, row1, row2, row3, bias, clampParameters);
    return source + destination * (1.0 - source.a);
}
"""

internal const val NativePressGlowApplyFunctions = """
half4 nativeApplyPressGlow(half4 target, float bigOpacity, float littleOpacity, float gain) {
    float4 result = float4(target);
    result = nativeVibrantColorMatrixApplyOver(float4(0.0, 0.0, 0.0, bigOpacity), result, result,
        float4(1.1575000286, -0.1430999935, -0.0143999998, 0.0),
        float4(-0.0425000004, 1.0569999218, -0.0144999996, 0.0),
        float4(-0.0425999984, -0.1429999918, 1.1855999231, 0.0),
        float4(0.0, 0.0, 0.0, 1.0), float4(.0499999970, .0499999970, .0499999970, 0.0), float2(0.0, 0.0));
    result = nativeVibrantColorMatrixApplyOver(float4(0.0, 0.0, 0.0, littleOpacity), result, result,
        float4(float3(1.3937, -0.3577, -0.0360) * gain, 0.0),
        float4(float3(-0.1063, 1.1424, -0.0361) * gain, 0.0),
        float4(float3(-0.1064, -0.3575, 1.4639) * gain, 0.0),
        float4(0.0, 0.0, 0.0, 1.0), float4(0.0), float2(0.0, 0.0));
    return half4(result);
}
"""

internal const val NativePressMaskStart = """
uniform float2 pressCenter;
uniform float2 pressRadius;
uniform float2 pressOpacity;
uniform float pressDodgeGain;
"""
internal const val NativePressMaskEnd = """
float nativePressShadow(float2 p) {
    float normalizedDistance = length((p - pressCenter) / max(pressRadius, float2(0.0001)));
    float x = min(normalizedDistance, 5.0);
    float z = x * x;
    // Collect the original eight-point Gauss-Legendre quadrature's fixed degree-eight
    // Bessel expansion into powers of x squared, preserving its nodes and truncation.
    float integral = 3.32834397e-16;
    integral = integral * z + 9.64113704e-14;
    integral = integral * z + 2.17530282e-11;
    integral = integral * z + 3.68878572e-9;
    integral = integral * z + 4.48217776e-7;
    integral = integral * z + 0.0000364921361;
    integral = integral * z + 0.00179845968;
    integral = integral * z + 0.0451020040;
    integral = integral * z + 0.393469334;
    return clamp(exp(-0.5 * z) * integral, 0.0, 1.0);
}
"""

internal const val DesktopButtonPressMask = NativePressMaskStart + NativePressMaskEnd + """
half4 main(float2 p) {
    // The button's optical surface clips this draw to its actual outline.
    return half4(pressOpacity.x, pressOpacity.y * nativePressShadow(p), pressDodgeGain / (1.0 + pressDodgeGain), 1.0);
}
"""

internal const val DesktopButtonPressBlend = NativeVibrantColorMatrixTransferFunctions + NativePressGlowApplyFunctions + """
half4 main(half4 src, half4 dst) {
    if (src.r <= 0.0 && src.g <= 0.0) return dst;
    return nativeApplyPressGlow(dst, float(src.r), float(src.g), float(src.b) / max(1.0 - float(src.b), .00001));
}
"""
