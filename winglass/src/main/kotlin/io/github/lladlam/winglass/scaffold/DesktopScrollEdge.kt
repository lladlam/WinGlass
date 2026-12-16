// The reveal profile follows Glasmio c0c1950 (Apache-2.0); sampled on desktop
// with a bounded two-ring kernel instead of Android's separable HWUI pass.
package io.github.lladlam.winglass.scaffold

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

private val scrollEdgeEffect by lazy {
    RuntimeEffect.makeForShader("""
        uniform shader content;
        uniform float2 origin;
        uniform float2 axisX;
        uniform float2 axisY;
        uniform float height;
        uniform float maxRadius;
        uniform float reveal;
        half4 sampleAt(float2 p) {
            return content.eval(origin + p.x * axisX + p.y * axisY);
        }
        half4 main(float2 p) {
            float extent = clamp((1.0 - p.y / height) / 0.58, 0.0, 1.0);
            float radius = extent * maxRadius;
            float strength = clamp(radius / 1.5, 0.0, 1.0) * reveal;
            if (strength <= 0.0) return half4(0.0);
            float r = radius * 0.52;
            float t = radius * 0.96;
            half4 sum = sampleAt(p) * 4.0;
            sum += 2.0 * (sampleAt(p + float2(r,0)) + sampleAt(p - float2(r,0)) +
                          sampleAt(p + float2(0,r)) + sampleAt(p - float2(0,r)));
            sum += sampleAt(p + float2(r,r)) + sampleAt(p - float2(r,r)) +
                   sampleAt(p + float2(r,-r)) + sampleAt(p + float2(-r,r));
            sum += 0.25 * (sampleAt(p + float2(t,0)) + sampleAt(p - float2(t,0)) +
                           sampleAt(p + float2(0,t)) + sampleAt(p - float2(0,t)));
            return sum * (strength / 17.0);
        }
    """.trimIndent())
}

internal fun desktopScrollEdgeShader(
    content: Shader, origin: Offset, axisX: Offset, axisY: Offset,
    height: Float, radius: Float, reveal: Float,
): Shader = RuntimeShaderBuilder(scrollEdgeEffect).use {
    it.child("content", content)
    it.uniform("origin", origin.x, origin.y)
    it.uniform("axisX", axisX.x, axisX.y)
    it.uniform("axisY", axisY.x, axisY.y)
    it.uniform("height", height.coerceAtLeast(1f))
    it.uniform("maxRadius", radius.coerceAtLeast(0f))
    it.uniform("reveal", reveal.coerceIn(0f, 1f))
    it.makeShader()
}

internal fun DrawScope.drawDesktopScrollEdge(
    content: Shader, source: LayoutCoordinates, destination: LayoutCoordinates, radius: Float, reveal: Float,
) {
    if (!source.isAttached || !destination.isAttached || reveal <= .001f || size.height <= 0f) return
    val origin = source.localPositionOf(destination, Offset.Zero)
    val x = source.localPositionOf(destination, Offset(1f, 0f)) - origin
    val y = source.localPositionOf(destination, Offset(0f, 1f)) - origin
    if (!listOf(origin.x, origin.y, x.x, x.y, y.x, y.y).all(Float::isFinite)) return
    desktopScrollEdgeShader(content, origin, x, y, size.height, radius, reveal).use { shader ->
        Paint().use { paint ->
            paint.shader = shader
            drawContext.canvas.skiaCanvas.drawRect(Rect.makeWH(size.width, size.height), paint)
        }
    }
}
