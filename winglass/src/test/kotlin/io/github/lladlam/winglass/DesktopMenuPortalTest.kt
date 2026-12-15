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
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopMenuPortalTest {
    @Test fun transformsKeepThePhysicalCenterStable() {
        val final = Rect(100f, 100f, 400f, 220f)
        val moving = Rect(200f, 40f, 240f, 104f)
        val transform = desktopMenuContentTransform(final, moving, 1.15f)
        val placedCenter = transform.topLeft + Offset(
            final.width * transform.scale.x / 2f, final.height * transform.scale.y / 2f,
        )
        assertTrue((placedCenter - moving.center).getDistance() < .0001f)
    }

    @Test fun portalUsesContourClipAndDisplacesOnlyNearTheRim() {
        val bounds = Rect(12f, 0f, 52f, 40f)
        val geometry = DesktopMenuGeometry(LiquidMenuMorphFrame(bounds, 0f, 0f, 1f, 1f), Offset.Zero)
        RuntimeEffect.makeForShader(desktopMenuPortalShader()).use { effect ->
            RuntimeEffect.makeForShader(
                "half4 main(float2 p) { return half4(half3(p.x / 64.0), 1.0); }",
            ).use { ramp ->
                RuntimeShaderBuilder(ramp).use { r ->
                    r.makeShader().use { input ->
                        RuntimeShaderBuilder(effect).use { builder ->
                            builder.bindMenuGeometry(geometry)
                            builder.child("menuContent", input)
                            builder.uniform("contentOrigin", 0f, 0f)
                            builder.uniform("contentScale", 1f, 1f)
                            builder.uniform("padding", 0f, 0f)
                            builder.uniform("portal", 12f, -10f, 1f, 0f)
                            builder.makeShader().use { shader ->
                                Surface.makeRasterN32Premul(64, 40).use { surface ->
                                    Paint().use { paint ->
                                        paint.shader = shader
                                        surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(64f, 40f), paint)
                                    }
                                    surface.makeImageSnapshot().use { image ->
                                        Bitmap.makeFromImage(image).use { bitmap ->
                                            fun red(x: Int) = (bitmap.getColor(x, 20) ushr 16) and 255
                                            assertEquals(0, bitmap.getColor(10, 20) ushr 24)
                                            assertTrue(red(13) > 68, "Left rim should sample inward")
                                            assertTrue(red(50) < 185, "Right rim should sample inward")
                                            assertTrue(kotlin.math.abs(red(32) - 129) <= 2)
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

    @Test fun smoothedMaterialAndShadowVariantsCompile() {
        RuntimeEffect.makeForShader(desktopMenuPortalShader(DesktopMenuGaussianFieldShader)).close()
        RuntimeEffect.makeForShader(desktopMenuShadowShader).close()
        for (levels in 0..DesktopGlassMaxLevels) {
            RuntimeEffect.makeForShader(desktopOpticalShader(levels, menu = true, smoothed = true)).close()
        }
    }
}
