package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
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
private val nativeGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count)) }
}

private val menuGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, menu = true)) }
}

private val smoothMenuGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, menu = true, smoothed = true)) }
}

private val groupedMenuGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, menu = true, groupedMenu = true)) }
}
private val groupedSmoothMenuGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, menu = true, smoothed = true, groupedMenu = true)) }
}

private val pressedGroupedMenuGlassEffects = Array(2) { soft ->
    Array(DesktopGlassMaxLevels + 1) { count ->
        lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, menu = true,
            smoothed = soft != 0, groupedMenu = true, toolbarPress = true)) }
    }
}

private val pressedStandaloneMenuGlassEffects = Array(2) { soft ->
    Array(DesktopGlassMaxLevels + 1) { count ->
        lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, menu = true,
            smoothed = soft != 0, toolbarPress = true)) }
    }
}

private val controlContentGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, controlContent = true)) }
}

private val toolbarGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, toolbar = true)) }
}

private val toolbarPressGlassEffects = Array(DesktopGlassMaxLevels + 1) { count ->
    lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count, toolbar = true, toolbarPress = true)) }
}

private val affineToolbarGlassEffects = Array(2) { pressed ->
    Array(DesktopGlassMaxLevels + 1) { count ->
        lazy { RuntimeEffect.makeForShader(desktopOpticalShader(count,
            toolbar = true, toolbarPress = pressed != 0, toolbarAffine = true)) }
    }
}

internal fun desktopOpticalShader(levels: Int, menu: Boolean = false, smoothed: Boolean = false,
    controlContent: Boolean = false, toolbar: Boolean = false, toolbarPress: Boolean = false,
    toolbarAffine: Boolean = false, groupedMenu: Boolean = false): String =
    GlassUniforms + (when {
        toolbarAffine -> DesktopToolbarAffineShader
        toolbar -> DesktopToolbarUnionShader
        menu && groupedMenu && smoothed -> DesktopGroupedMenuGaussianFieldShader
        menu && groupedMenu -> DesktopGroupedMenuField
        menu && smoothed -> DesktopMenuGaussianFieldShader
        menu -> DesktopMenuField
        else -> DesktopNativeContour
    }) + DesktopNativeEdges +
        desktopGlassSamplingSource(levels) + DesktopOpticalTransfer + desktopControlOptics(controlContent) +
        (if (toolbarPress) DesktopToolbarPressFunctions else "") + desktopNativeMain(toolbarPress, toolbarAffine)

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
    adaptiveDarkFraction: Float? = null,
    optics: DesktopOptics? = null,
    cornerRadii: FloatArray? = null,
    allowOuterStroke: Boolean = false,
    frame: BackdropFrame? = null,
    menu: DesktopMenuGeometry? = null,
    menuGaussian: DesktopMenuGaussianCache? = null,
    controlContent: Shader? = null,
    controlContentPadding: Float = 0f,
    toolbar: DesktopToolbarUnion? = null,
): Boolean {
    val sameRoot = source.findRootCoordinates() === surface.findRootCoordinates()
    fun map(position: Offset): Offset = if (sameRoot) source.localPositionOf(surface, position)
        else source.screenToLocal(surface.localToScreen(position))
    val origin = map(Offset.Zero)
    val axisX = map(Offset(1f, 0f)) - origin
    val axisY = map(Offset(0f, 1f)) - origin
    if (!origin.isValid() || !axisX.isValid() || !axisY.isValid()) {
        drawRoundRect(tint.copy(alpha = 1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner))
        return false
    }
    val zoom = magnification.coerceIn(0.1f, 10f)
    val halfWidth = size.width / 2f
    val halfHeight = size.height / 2f
    val sampleCenter = if (sampleTarget == null) origin + axisX * halfWidth + axisY * halfHeight
        else source.windowToLocal(sampleTarget)
    val sampleOrigin = sampleCenter - (axisX * halfWidth + axisY * halfHeight) / zoom + (frame?.sampleOffset ?: Offset.Zero)
    if (!sampleOrigin.isValid()) {
        drawRoundRect(tint.copy(alpha = 1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner))
        return false
    }
    val color = tint.convert(ColorSpaces.Srgb)
    val src = frame?.sourceLevel()
    val native = optics?.takeIf { src != null }
    val levels = if (native != null && src != null) {
        frame.opticalMips.levels(src, desktopGlassRequiredLevel(native.blurRadius, native.fillRadius))
    } else emptyList()
    val effect = when {
        native == null -> glassEffect
        toolbar?.affine != null -> affineToolbarGlassEffects[if (toolbar.press != null) 1 else 0][levels.size].value
        toolbar?.press != null -> toolbarPressGlassEffects[levels.size].value
        toolbar != null -> toolbarGlassEffects[levels.size].value
        menu?.toolbarPress != null -> (if (menu.toolbarOutline == null) pressedStandaloneMenuGlassEffects
            else pressedGroupedMenuGlassEffects)[if (menuGaussian == null) 0 else 1][levels.size].value
        menu?.toolbarOutline != null && menuGaussian != null -> groupedSmoothMenuGlassEffects[levels.size].value
        menu?.toolbarOutline != null -> groupedMenuGlassEffects[levels.size].value
        menu != null && menuGaussian != null -> smoothMenuGlassEffects[levels.size].value
        menu != null -> menuGlassEffects[levels.size].value
        controlContent != null -> controlContentGlassEffects[levels.size].value
        else -> nativeGlassEffects[levels.size].value
    }
    RuntimeShaderBuilder(effect).use { builder ->
        builder.child("backdrop", backdrop)
        if (native != null && controlContent != null && menu == null && toolbar == null) {
            builder.child("controlContent", controlContent)
            builder.uniform("controlContentPadding", controlContentPadding)
        }
        builder.uniform("origin", sampleOrigin.x, sampleOrigin.y)
        builder.uniform("axisX", axisX.x / zoom, axisX.y / zoom)
        builder.uniform("axisY", axisY.x / zoom, axisY.y / zoom)
        builder.uniform("extent", halfWidth, halfHeight)
        if (native != null && src != null) {
            val radii = cornerRadii ?: floatArrayOf(corner, corner, corner, corner)
            if (toolbar != null) {
                builder.bindToolbarUnion(toolbar)
                toolbar.press?.let { builder.bindToolbarPress(it) }
            }
            else if (menu == null) builder.uniform("cornerRadii", radii[0], radii[1], radii[2], radii[3])
            else {
                builder.bindMenuGeometry(menu)
                menu.toolbarPress?.let { builder.bindToolbarPress(it) }
                menuGaussian?.bind(builder)
            }
            builder.uniform("nativeEdgeDark", native.edgeDarkFraction ?: if (native.dark) 1f else 0f)
            builder.uniform("nativeEdgeClear", if (native.clear) 1f else 0f)
            builder.uniform("outerStrokeEnabled", if (allowOuterStroke) 1f else 0f)
            builder.uniform("controlProfile", native.controlKind, native.lift, native.belowAmount, native.aberration)
            levels.forEachIndexed { index, level ->
                builder.child("mip${index + 1}", level.shader)
                builder.uniform("mipScale${index + 1}",
                    level.width.toFloat() / src.width, level.height.toFloat() / src.height)
            }
            builder.bindDesktopOptics(native)
        } else {
            builder.uniform("corner", corner)
            builder.uniform("blur", blur)
            builder.uniform("refraction", refraction)
        }
        builder.uniform("edgeWidth", 1.dp.toPx())
        builder.uniform("tint", color.red, color.green, color.blue, color.alpha)
        builder.uniform("adaptive", if (adaptiveAppearance) 1f else 0f)
        builder.uniform("adaptiveLightWeight", adaptiveDarkFraction?.let { 1f - it.coerceIn(0f, 1f) } ?: -1f)
        builder.makeShader().use { shader ->
            Paint().use { paint ->
                paint.shader = shader
                val inset = if (native != null && allowOuterStroke) 1.5.dp.toPx() else 0f
                val bounds = toolbar?.paintBounds ?: menu?.paintBounds
                val rect = if (bounds == null) Rect.makeLTRB(-inset, -inset, size.width + inset, size.height + inset)
                    else Rect.makeLTRB(bounds.left, bounds.top, bounds.right, bounds.bottom)
                val sparse = toolbar?.sparsePaintBounds(density).orEmpty()
                if (sparse.isEmpty()) drawContext.canvas.skiaCanvas.drawRect(rect, paint)
                else {
                    // Winding fill unions the rectangular support; draw the
                    // material only once, even where two support bands overlap.
                    val support = Path().apply { sparse.forEach { addRect(it) } }
                    clipPath(support) { drawContext.canvas.skiaCanvas.drawRect(rect, paint) }
                }
            }
        }
    }
    return native != null && controlContent != null && menu == null && toolbar == null
}

internal fun RuntimeShaderBuilder.bindDesktopOptics(native: DesktopOptics) {
    uniform("lens", 1f / native.innerHeight, native.innerAmount,
        1f / native.outerHeight, native.outerAmount)
    uniform("frosting", native.blurRadius, native.blurDistance, native.blurAlpha0, native.blurAlpha1)
    uniform("fillRecipe", native.fillRadius, native.fillWeights.darken,
        native.fillWeights.lighten, native.fillWeights.normal)
    uniform("outerOpacity", native.outerOpacity)
    uniform("faceResponse", native.saturation, native.black, native.white, native.luminanceRollOff)
}

private const val GlassUniforms = """
uniform shader backdrop;
uniform float2 origin;
uniform float2 axisX;
uniform float2 axisY;
uniform float2 extent;
uniform float edgeWidth;
uniform float4 tint;
uniform float adaptive;
uniform float adaptiveLightWeight;

half4 sampleBackdrop(float2 position) {
    return backdrop.eval(origin + axisX * position.x + axisY * position.y);
}

"""

private const val GlassGeometry = """
uniform float corner;
float roundedDistance(float2 point) {
    float2 edge = abs(point) - extent + corner;
    return length(max(edge, 0.0)) + min(max(edge.x, edge.y), 0.0) - corner;
}

"""

private val GlassShader = GlassUniforms + GlassGeometry + """
uniform float blur;
uniform float refraction;

half4 legacyColor(float2 xy, float distance, float2 outward) {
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
    return color;
}
""" + desktopGlassMain("legacyColor(xy, distance, outward)")

private fun desktopGlassMain(face: String) = """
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

    half4 color = $face;
    float3 overlay = tint.rgb;
    if (adaptive > 0.0) {
        float weight = adaptiveLightWeight;
        if (weight < 0.0) {
            half4 center = sampleBackdrop(extent);
            float luminance = dot(float3(center.rgb), float3(0.2126, 0.7152, 0.0722));
            weight = smoothstep(0.34, 0.68, luminance);
        }
        overlay = mix(float3(0.12), float3(0.96), weight);
    }
    half4 tinted = half4(overlay * tint.a, tint.a) + color * (1.0 - tint.a);
    float highlight = (1.0 - smoothstep(0.0, 2.0 * edgeWidth, -distance))
        * mix(0.12, 0.58, max(0.0, dot(outward, float2(-0.44, -0.90))));
    return (tinted * (1.0 - highlight) + half4(highlight)) * coverage;
}
"""

private fun desktopNativeMain(toolbarPress: Boolean, toolbarAffine: Boolean) = """
uniform float outerStrokeEnabled;

half4 main(float2 p) {
    float3 field = glassBoundaryField(p);
    float coverage = nativeGlassShapeCoverage(field, 1.0);
    float threshold = cos(mix(1.8500490071139892, 1.3089969389957472,
        max(nativeEdgeDark, nativeEdgeClear)));
    float stroke = outerStrokeEnabled * nativeGlassStrokeKeyFill(field, edgeWidth, 1.0, threshold);
    if (coverage <= 0.0 && stroke <= 0.0) return half4(0.0);
    half4 material = controlProfile.x > 0.0
        ? controlLensColor(p, field) : opticalColor(p, field.x, ${if (toolbarAffine) "toolbarOpticalNormal(p, field.yz)" else "field.yz"});
    float3 overlay = tint.rgb;
    if (adaptive > 0.0) {
        float weight = adaptiveLightWeight;
        if (weight < 0.0) {
            float luma = dot(float3(sampleBackdrop(extent).rgb), float3(.2126, .7152, .0722));
            weight = smoothstep(.34, .68, luma);
        }
        overlay = mix(float3(.12), float3(.96), weight);
    }
    half4 face = desktopGlassFace(material, overlay);
    if (controlProfile.x <= 0.0) face = nativeGlassBackgroundEdges(face, p);
    ${if (toolbarPress) "face = applySharedToolbarPress(face, p);" else ""}
    if (stroke <= 0.0) return face * coverage;
    half4 raw = sampleBackdrop(p);
    return half4(nativeGlassBackgroundCompletion(float4(face * coverage),
        float3(raw.rgb) / max(float(raw.a), .000001), float3(face.rgb) / max(float(face.a), .000001),
        stroke, 1.0, -.3));
}
"""
