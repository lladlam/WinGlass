package io.github.lladlam.winglass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.glass.NativeControlForegroundFunctions
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

class NativeDesktopContourTest {
    @Test
    fun cornersUsePhysicalOrderInRtlAndClampToShortEdge() {
        val size = Size(120f, 48f)
        val density = Density(2f)
        val shape = RoundedCornerShape(1.dp, 2.dp, 3.dp, 50.dp)
        val outline = shape.createOutline(size, LayoutDirection.Rtl, density)
        assertContentEquals(floatArrayOf(4f, 2f, 24f, 6f),
            desktopGlassCornerRadii(shape, outline, size, LayoutDirection.Rtl, density))
    }

    @Test
    fun sevenBandForegroundAgreesWithIndependentChannelWeights() {
        val program = """
            float4 nativeControlForegroundSource(float2 p) {
                float value = clamp(p.x / 64.0, 0.0, 1.0);
                return float4(value, value, value, 1.0);
            }
        """.trimIndent() + NativeControlForegroundFunctions + """
            half4 main(float2 p) {
                return half4(nativeControlForegroundForRaster(p, float4(0.0, 0.0, 1.0, 1.0),
                    float4(1.0, 0.0, 0.0, 1.0), float3(0.0), float2(1.0, 0.0),
                    float3(6.0, -1.0, 1.0), float2(1.0, 0.0),
                    float4(-10.0, 0.0, 1.0, 0.0), 1.0, 1.0));
            }
        """.trimIndent()
        RuntimeEffect.makeForShader(program).use { effect ->
            RuntimeShaderBuilder(effect).use { builder ->
                builder.makeShader().use { shader ->
                    Surface.makeRasterN32Premul(64, 2).use { surface ->
                        Paint().use { paint ->
                            paint.shader = shader
                            surface.canvas.drawRect(Rect.makeWH(64f, 2f), paint)
                        }
                        surface.makeImageSnapshot().use { snap ->
                            Bitmap.makeFromImage(snap).use { pixels ->
                                for (x in 10..53) {
                                    val c = pixels.getColor(x, 0)
                                    val midpoint = x + .5f
                                    val red = (c ushr 16) and 255
                                    val green = (c ushr 8) and 255
                                    val blue = c and 255
                                    // The weights have unit sums and moments +14/3, 0 and -14/3 pixels.
                                    val offsets = listOf(14f/3f, 0f, -14f/3f)
                                    for ((i, got) in listOf(red, green, blue).withIndex()) {
                                        assertTrue(abs(got - (midpoint + offsets[i]) / 64f * 255f) <= 2f,
                                            "x=$x channel=$i: $(listOf(red, green, blue))")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
