// Analytic exterior mask ported from Glasmio NavigationDropShadow.kt, copyright 2026 NEORUAA (Apache-2.0).
package io.github.lladlam.winglass

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

private const val MenuShadowBody = """
uniform float4 shadowSpec; // vertical offset, inverse radius, mask alpha, reserved

float gaussianTail(float value) {
    float x = clamp(value, -2.0, 2.0);
    float q = x * x;
    return (((0.00295448 * q - 0.03445430) * q + 0.168213) * q - 0.560546) * x + .5;
}
half4 main(float2 point) {
    float body = 0.0;
    float distance = 0.0;
    for (int pass = 0; pass < 2; ++pass) {
        float d = glassBoundaryField(pass == 0 ? point : point - float2(0.0, shadowSpec.x)).x;
        if (pass == 0) {
            body = d;
            if (body <= -.5) return half4(0.0);
        } else {
            distance = d;
        }
    }
    if (distance * shadowSpec.y >= 2.0) return half4(0.0);
    float cut = clamp(body + .5, 0.0, 1.0);
    return half4(0.0, 0.0, 0.0, shadowSpec.z * cut * gaussianTail(distance * shadowSpec.y));
}
"""

internal val desktopMenuShadowShader = DesktopMenuField + MenuShadowBody
private val menuExteriorMask by lazy { RuntimeEffect.makeForShader(desktopMenuShadowShader) }
private val groupedMenuExteriorMask by lazy { RuntimeEffect.makeForShader(DesktopGroupedMenuField + MenuShadowBody) }

internal fun DrawScope.drawDesktopMenuShadow(menu: DesktopMenuGeometry, alpha: Float = 1f) {
    if (alpha <= 0f) return
    // RegularMedium uses the calibrated 24pt / 0.60 shadow profile; render alpha is 0.3 times profile.
    val bounds = menu.paintBounds.inflate(57f * density)
    RuntimeShaderBuilder(if (menu.toolbarOutline != null) groupedMenuExteriorMask else menuExteriorMask).use { builder ->
        builder.bindMenuGeometry(menu)
        builder.uniform("shadowSpec", 8f * density, 1f / (24f * density), .18f * alpha.coerceAtMost(1f), 0f)
        builder.makeShader().use { shader ->
            Paint().use { paint ->
                paint.shader = shader
                drawContext.canvas.skiaCanvas.drawRect(
                    Rect.makeLTRB(bounds.left, bounds.top, bounds.right, bounds.bottom), paint,
                )
            }
        }
    }
}
