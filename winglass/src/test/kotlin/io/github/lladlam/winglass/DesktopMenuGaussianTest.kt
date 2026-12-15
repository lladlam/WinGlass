package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopMenuGaussianTest {
    @Test fun gaussianTexturePreservesSignedDistanceAndAnalyticFallback() {
        val geometry = DesktopMenuGeometry(
            LiquidMenuMorphFrame(Rect(10f, 12f, 42f, 36f), 8f, 8f, 0f, 0f, smoothing = 3f), Offset.Zero,
        )
        DesktopMenuGaussianCache().use { cache ->
            assertNotNull(cache.update(geometry))
            RuntimeEffect.makeForShader(DesktopMenuGaussianFieldShader + """
                half4 main(float2 p) {
                    float d = glassBoundaryField(p).x;
                    return half4(clamp(.5 + d / 64., 0., 1.), 0., 0., 1.);
                }
            """).use { effect ->
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.uniform("incoming", 26f, 24f, 16f, 12f)
                    builder.uniform("incomingRadii", 8f, 8f)
                    builder.uniform("outgoing", 0f, 0f, 0f, 0f)
                    builder.uniform("outgoingRadii", 0f, 0f)
                    builder.uniform("merge", 0f, 0f)
                    cache.bind(builder)
                    builder.makeShader().use { shader ->
                        Surface.makeRasterN32Premul(64, 48).use { surface ->
                            Paint().use { paint ->
                                paint.shader = shader
                                surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(64f, 48f), paint)
                            }
                            surface.makeImageSnapshot().use { image ->
                                Bitmap.makeFromImage(image).use { pixels ->
                                    fun red(x: Int, y: Int) = (pixels.getColor(x,y) ushr 16) and 255
                                    assertTrue(red(25,24) < 100, "negative interior distance survived F16")
                                    assertTrue(red(60,24) > 175, "outside the texture uses the analytic contour")
                                }
                            }
                        }
                    }
                }
            }
            assertNull(cache.update(geometry.copy(frame = geometry.frame.copy(smoothing = 0f))))
        }
    }
}
