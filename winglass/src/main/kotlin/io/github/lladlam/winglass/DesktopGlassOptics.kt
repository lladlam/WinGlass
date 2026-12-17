// Ported from Glasmio, Copyright 2026 NEORUAA (Apache-2.0).
// Reference: c0c1950, NativeGlassMipPyramid.kt, NavigationGlassFilter.kt, NativeGlassRefraction.kt.
package io.github.lladlam.winglass

import io.github.lladlam.winglass.glass.GlassDiffusionFillWeights
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.NativeControlForegroundFunctions
import io.github.lladlam.winglass.glass.NativeControlDisplacementFunctions
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.max

internal const val DesktopGlassMaxLevels = 5
internal fun desktopGlassLod(radius: Float): Float {
    val scaledRadius = max(if (radius.isFinite()) radius else 0f, 0f) * 1.6f
    return log2(if (scaledRadius < 2f) 1f + scaledRadius * .5f else scaledRadius)
}
internal fun desktopGlassRequiredLevel(blur: Float, fill: Float): Int =
    ceil(desktopGlassLod(max(blur, fill)).coerceIn(0f, DesktopGlassMaxLevels.toFloat())).toInt()

internal data class DesktopMaterialSpec(
    val material: NavigationGlassMaterial,
    val dark: Boolean,
    val diffusion: Float,
    val useNativeFace: Boolean,
    val controlStyle: NativeControlLensStyle? = null,
    val lift: Float = 0f,
)

internal data class DesktopOptics(
    val innerHeight: Float,
    val innerAmount: Float,
    val outerHeight: Float,
    val outerAmount: Float,
    val outerOpacity: Float,
    val blurDistance: Float,
    val blurAlpha0: Float,
    val blurAlpha1: Float,
    val blurRadius: Float,
    val fillRadius: Float,
    val fillWeights: GlassDiffusionFillWeights,
    val saturation: Float,
    val black: Float,
    val white: Float,
    val luminanceRollOff: Float,
    val dark: Boolean,
    val clear: Boolean,
    val controlKind: Float = 0f,
    val lift: Float = 0f,
    val belowAmount: Float = 0f,
    val aberration: Float = 0f,
    val edgeDarkFraction: Float? = null,
)

internal data class DesktopGlassLevel(
    val shader: Shader, val width: Int, val height: Int,
    val workingRange: GlassWorkingPrecision = GlassWorkingPrecision.Sdr8,
)

/** One lazy pyramid for the current source frame, shared by every material sampling the host. */
internal class DesktopGlassMipPyramid : AutoCloseable {
    private val levels = mutableListOf<DesktopGlassLevel>()
    private val buffers = mutableListOf<Surface>()
    private var bufferRange: GlassWorkingPrecision? = null
    private var builtLevels = 0

    fun clearFrame() {
        levels.forEach { it.shader.close() }
        levels.clear()
    }

    fun levels(source: DesktopGlassLevel, wanted: Int): List<DesktopGlassLevel> {
        if (bufferRange != source.workingRange) {
            close()
            bufferRange = source.workingRange
        }
        while (levels.size < wanted) {
            val i = levels.size
            val input = levels.lastOrNull() ?: source
            if (input.width == 1 && input.height == 1) break
            val width = max(1, input.width / 2)
            val height = max(1, input.height / 2)
            val old = buffers.getOrNull(i)
            val buffer = if (old != null && old.width == width && old.height == height) old else {
                val created = input.workingRange.makeSurface(width, height)
                if (old == null) buffers.add(created) else {
                    old.close()
                    buffers[i] = created
                }
                created
            }
            RuntimeShaderBuilder(downsampleEffect).use { builder ->
                builder.child("inputImage", input.shader)
                builder.uniform("stepSize", input.width.toFloat() / width, input.height.toFloat() / height)
                builder.makeShader().use { shader ->
                    Paint().use { paint ->
                        paint.shader = shader
                        paint.blendMode = org.jetbrains.skia.BlendMode.SRC
                        buffer.canvas.drawRect(Rect.makeWH(width.toFloat(), height.toFloat()), paint)
                    }
                }
            }
            if (TraceGlassMip) println("WG_MIP_BUILD pyramid=${System.identityHashCode(this)} count=${++builtLevels} level=${i + 1}")
            levels.add(DesktopGlassLevel(buffer.makeImageSnapshot().use { image ->
                image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            }, width, height, input.workingRange))
        }
        return levels
    }

    override fun close() {
        clearFrame()
        buffers.forEach { it.close() }
        buffers.clear()
        bufferRange = null
    }
}

private val downsampleEffect by lazy { RuntimeEffect.makeForShader(DesktopDownsampleShader) }

internal const val DesktopDownsampleShader = """
uniform shader inputImage;
uniform float2 stepSize;
half4 main(float2 p) {
    float2 c = (floor(p) + .5) * stepSize;
    float2 x = float2(stepSize.x, 0.0);
    float2 y = float2(0.0, stepSize.y);
    half4 inner = inputImage.eval(c-y) + inputImage.eval(c-x)
        + inputImage.eval(c+y) + inputImage.eval(c+x);
    half4 diag = inputImage.eval(c-x-y) + inputImage.eval(c-x+y)
        + inputImage.eval(c+x-y) + inputImage.eval(c+x+y);
    half4 outer = inputImage.eval(c-2.0*x) + inputImage.eval(c-2.0*y)
        + inputImage.eval(c+2.0*y) + inputImage.eval(c+2.0*x);
    half4 value = inner * .0902099609375 + inputImage.eval(c) * .10546875
        + diag * .07708740234375 + outer * .05633544921875;
    value.rgb = half3(abs(value.r) < .00010001659393310547 ? 0.0 : value.r,
        abs(value.g) < .00010001659393310547 ? 0.0 : value.g,
        abs(value.b) < .00010001659393310547 ? 0.0 : value.b);
    return value;
}
"""

internal fun desktopGlassSamplingSource(levels: Int): String = buildString {
    for (i in 1..levels) appendLine("uniform shader mip$i; uniform float2 mipScale$i;")
    appendLine("""
        float desktopLod(float radius) {
            float scaledRadius = max(radius, 0.0) * 1.6;
            return max(log2(scaledRadius < 2.0 ? 1.0 + scaledRadius * .5 : scaledRadius), 0.0);
        }
        float2 sourcePoint(float2 p) { return origin + axisX * p.x + axisY * p.y; }
        half4 sampleLevel(float2 p, int level) {
    """.trimIndent())
    for (i in 1..levels) appendLine("if (level == $i) return mip$i.eval(p * mipScale$i);")
    appendLine("return backdrop.eval(p); }")
    appendLine("""
        half4 samplePyramid(float2 p, float lod) {
            float2 q = sourcePoint(p);
            float bounded = clamp(lod, 0.0, ${levels}.0);
            int low = int(floor(bounded));
            float mixWeight = fract(bounded);
            half4 base = sampleLevel(q, low);
            if (mixWeight > 0.0) return mix(base, sampleLevel(q, low + 1), half(mixWeight));
            return base;
        }
    """.trimIndent())
}

internal const val DesktopOpticalTransfer = """
uniform float4 lens; // inner inverse height, inner signed amount, outer inverse height, outer signed amount
uniform float4 frosting; // main radius, distance breakpoint in dp, blur alpha low and high
uniform float4 fillRecipe; // fill radius, darken, lighten, normal
uniform float outerOpacity;
uniform float4 faceResponse; // saturation (0 disables), black, white, luminance roll-off
float luminance(float3 color) { return dot(color, float3(.2126, .7152, .0722)); }
half4 applyFaceResponse(half4 sampleColor) {
    if (faceResponse.x <= 0.0) return sampleColor;
    float alpha = float(sampleColor.a);
    float3 color = float3(sampleColor.rgb) / max(alpha, .000001);
    float luma = luminance(color);
    if (faceResponse.w > 0.0) {
        float gain = clamp(1.0 - luma * faceResponse.w, 0.0, 1.0);
        color = mix(float3(luma * gain), color * gain, 1.0 + .3 * (1.0 - gain));
        luma = luminance(color);
    }
    color = luma * (faceResponse.z - faceResponse.y) + faceResponse.y + (color - luma) * faceResponse.x;
    return half4(color * alpha, alpha);
}

float desktopDisplacement(float sd, float inverseHeight, float amount) {
    float u = clamp(-sd * inverseHeight, 0.0, 1.0);
    return amount * (1.0 - clamp(sqrt(u * (2.0 - u)), 0.0, 1.0));
}
float blurAt(float sd) {
    float d = sd / max(edgeWidth, .00001);
    return d < -1.0 ? mix(frosting.z, frosting.w,
        clamp((d - frosting.y) / max(-1.0 - frosting.y, .00001), 0.0, 1.0))
        : (d < 0.0 ? mix(frosting.w, .5, d + 1.0) : 1.0);
}
half4 opticalRay(float2 p, float sd, float2 normal, float2 profile) {
    float displacement = desktopDisplacement(sd, profile.x, profile.y);
    return samplePyramid(p + normal * displacement, desktopLod(frosting.x * blurAt(sd + displacement)));
}
half4 opticalColor(float2 p, float sd, float2 normal) {
    half4 inner = opticalRay(p, sd, normal, lens.xy);
    float3 straight = float3(inner.rgb) / max(float(inner.a), .000001);
    if (fillRecipe.x > 0.0 && dot(fillRecipe.yzw, float3(1.0)) > 0.0) {
        float lod = desktopLod(fillRecipe.x);
        float2 shift = float2(lod * .25);
        half4 pair = (samplePyramid(p-shift, lod) + samplePyramid(p+shift, lod)) * .5;
        float3 fill = float3(pair.rgb) / max(float(pair.a), .000001);
        straight = min(straight, fill) * fillRecipe.y + max(straight, fill) * fillRecipe.z
            + (1.0 - fillRecipe.y - fillRecipe.z) * straight;
        straight = mix(straight, fill, fillRecipe.w);
    }
    half4 result = half4(half3(straight) * inner.a, inner.a);
    float outerWeight = outerOpacity * clamp((sd + edgeWidth) / edgeWidth, 0.0, 1.0);
    if (outerWeight > 0.0) result = mix(result, opticalRay(p, sd, normal, lens.zw), half(outerWeight));
    return applyFaceResponse(result);
}
"""

// Preserve the shader's page-only branch for controls with no captured foreground.
internal fun desktopControlOptics(portal: Boolean): String = (if (portal) NativeControlDisplacementFunctions + """
uniform shader controlContent;
uniform float controlContentPadding;
half4 composeDesktopControlPortal(float2 p, float3 field, half4 page) {
    float h = max(2.0 * extent.y, .00001);
    float progress = clamp(controlProfile.y, 0.0, 1.0);
    float4 wrapper = nativeControlDisplacementMapForRaster(float4(field, 1.0), max(h * .16 * progress, .00001),
        1.0, 0.0, 0.0, float2(1.0, 0.0), 1.0);
    float2 q = p + wrapper.rg * (-.2 * h * progress);
    float3 contentField = glassBoundaryField(q);
    float4 portal = nativeControlDisplacementMapForRaster(float4(contentField, 1.0), 11.2 * edgeWidth,
        1.0, 0.0, 0.0, float2(1.0, 0.0), 1.0);
    half4 content = controlContent.eval(q + portal.rg * (-17.5 * edgeWidth * progress) + float2(controlContentPadding));
    content *= half(mix(1.0, wrapper.b * portal.b, progress));
    half4 body = half4(tint.rgb * tint.a, tint.a) + page * (1.0 - tint.a);
    return content + body * (1.0 - content.a);
}
half4 desktopGlassFace(half4 material, float3 overlay) { return material; }
""" else """
half4 composeDesktopControlPortal(float2 p, float3 field, half4 page) { return page; }
half4 desktopGlassFace(half4 material, float3 overlay) {
    return half4(overlay * tint.a, tint.a) + material * (1.0 - tint.a);
}
""").let { hooks -> DesktopControlOptics.replace("// PORTAL", hooks) }

// The original spectral kernel and interpolation are kept; the Skia backing samples the
// in-window scene instead of the Android HWUI portal/HardwareBuffer producer.
private const val DesktopControlOptics = """
uniform float4 controlProfile; // small=1 / indicator=2; lift; lower field deflection; aberration magnitude
// PORTAL

half4 controlLensPlane(float2 p) {
    float3 field = glassBoundaryField(p);
    float magnitude = desktopDisplacement(field.x, lens.x, lens.y);
    float below = desktopDisplacement(field.x, 1.0/(36.0*edgeWidth), -controlProfile.z);
    // Approximate the processed plane with the shared Skia source pyramid.
    half4 page = samplePyramid(p + field.yz * (magnitude + below), desktopLod(frosting.x));
    return composeDesktopControlPortal(p, field, page);
}
float4 nativeControlForegroundSource(float2 p) { return float4(controlLensPlane(p)); }
""" + NativeControlForegroundFunctions + """
half4 controlLensColor(float2 p, float3 field) {
    half4 base = controlLensPlane(p);
    if (controlProfile.y <= 0.0 || controlProfile.w <= 0.0) return base;
    float h = max(2.0*extent.y, .00001);
    float4 spectral = nativeControlForegroundForRaster(p, float4(field, 1.0),
        float4(1.0, 0.0, 0.0, 1.0), float3(0.0), float2(1.0, 0.0),
        float3(controlProfile.w, -1.0, h/1.8), float2(.9659258262890683, -.2588190451025207),
        float4(-h/5.0, 0.0, 1.0, 0.0), 1.0, 1.0);
    return half4(spectral) + base * (1.0 - half(spectral.a));
}
"""

private val TraceGlassMip = java.lang.Boolean.getBoolean("winglass.qa.traceGlassMip")
