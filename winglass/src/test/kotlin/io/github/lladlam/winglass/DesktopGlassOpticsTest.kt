package io.github.lladlam.winglass

import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopGlassOpticsTest {
    @Test
    fun allShaderVariantsCompile() {
        RuntimeEffect.makeForShader(DesktopDownsampleShader).close()
        (0..DesktopGlassMaxLevels).forEach { levels ->
            RuntimeEffect.makeForShader(desktopOpticalShader(levels)).close()
            RuntimeEffect.makeForShader(desktopOpticalShader(levels, controlContent = true)).close()
        }
    }

    @Test
    fun selectedControlForegroundIsASeparatePremultipliedPlane() {
        org.jetbrains.skia.Shader.makeColor(0xFF0000FF.toInt()).use { page ->
            // An opaque red glyph in the middle of an otherwise transparent foreground.
            RuntimeEffect.makeForShader("""
                half4 main(float2 p) {
                    return p.x >= 29.0 && p.x < 51.0 && p.y >= 21.0 && p.y < 39.0
                        ? half4(1.0, 0.0, 0.0, 1.0) : half4(0.0);
                }
            """.trimIndent()).use { labelCode ->
                RuntimeShaderBuilder(labelCode).use { labelBuilder ->
                    labelBuilder.makeShader().use { label ->
                        RuntimeEffect.makeForShader(desktopOpticalShader(0, controlContent = true)).use { code ->
                            RuntimeShaderBuilder(code).use { lens ->
                                lens.child("backdrop", page)
                                lens.child("controlContent", label)
                                lens.uniform("origin", 0f, 0f)
                                lens.uniform("axisX", 1f, 0f)
                                lens.uniform("axisY", 0f, 1f)
                                lens.uniform("extent", 40f, 30f)
                                lens.uniform("cornerRadii", 0f, 0f, 0f, 0f)
                                lens.uniform("nativeEdgeClear", 1f)
                                lens.uniform("nativeEdgeDark", 0f)
                                lens.uniform("outerStrokeEnabled", 0f)
                                lens.uniform("controlProfile", 2f, 1f, 9f, 60f / 19f)
                                lens.uniform("edgeWidth", 1f)
                                lens.uniform("tint", 0f, 1f, 0f, .5f)
                                lens.uniform("adaptive", 0f)
                                lens.uniform("lens", 1f / 6f, -9f, 1f, 0f)
                                lens.uniform("frosting", 0f, -30f, 0f, 0f)
                                lens.uniform("fillRecipe", 0f, 0f, 0f, 0f)
                                lens.uniform("outerOpacity", 0f)
                                lens.uniform("faceResponse", 0f, 0f, 1f, 0f)
                                lens.makeShader().use { draw ->
                                    Surface.makeRasterN32Premul(80, 60).use { surface ->
                                        Paint().use { paint ->
                                            paint.shader = draw
                                            surface.canvas.drawRect(Rect.makeWH(80f, 60f), paint)
                                        }
                                        surface.makeImageSnapshot().use { image ->
                                            org.jetbrains.skia.Bitmap.makeFromImage(image).use { pixels ->
                                                assertEquals(0xFFFF0000.toInt(), pixels.getColor(40, 29), "glyph is not tinted")
                                                val backing = pixels.getColor(15, 29)
                                                assertTrue((backing and 255) in 126..129, "transparent glyph preserves blue")
                                                assertTrue(((backing ushr 8) and 255) in 126..129, "body coating remains")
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
    }

    @Test
    fun capturedRegularLodPolicyAndBoundArePreserved() {
        assertEquals(0f, desktopGlassLod(0f))
        assertEquals(1f, desktopGlassLod(1.25f))
        assertEquals(3f, desktopGlassLod(5f))
        assertEquals(4, desktopGlassRequiredLevel(5f, 8f))
        assertEquals(5, desktopGlassRequiredLevel(100f, 8f))
    }

    @Test
    fun mipGridHandlesOddSizesAndSourceReplacement() {
        Surface.makeRasterN32Premul(17, 9).use { input ->
            DesktopGlassMipPyramid().use { pyramid ->
                fun render(color: Int) {
                    pyramid.clearFrame()
                    input.canvas.clear(color)
                    input.makeImageSnapshot().use { base ->
                        base.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { shader ->
                            val source = DesktopGlassLevel(shader, 17, 9)
                            val first = pyramid.levels(source, 1).first()
                            val levels = pyramid.levels(source, 5)
                            assertTrue(first === levels.first(), "a second surface must reuse the first conversion")
                            assertEquals(listOf(8 to 4, 4 to 2, 2 to 1, 1 to 1), levels.map { it.width to it.height })
                            Surface.makeRasterN32Premul(1, 1).use { output ->
                                Paint().use { paint ->
                                    paint.shader = levels.last().shader
                                    output.canvas.drawRect(Rect.makeWH(1f, 1f), paint)
                                }
                                output.makeImageSnapshot().use { result ->
                                    org.jetbrains.skia.Bitmap.makeFromImage(result).use { bitmap ->
                                        assertEquals(color, bitmap.getColor(0, 0))
                                    }
                                }
                            }
                        }
                    }
                }
                render(0xFFFF0000.toInt())
                render(0xFF0000FF.toInt())
            }
        }
    }

    @Test
    fun skiaRefractionMatchesGlasmioTransferAtPixelCenters() {
        // No post-processing: red directly encodes x, so each pixel measures sampled x.
        val gradient = "half4 main(float2 p) { return half4(p.x / 160.0, 0.0, 0.0, 1.0); }"
        RuntimeEffect.makeForShader(gradient).use { raw ->
            RuntimeShaderBuilder(raw).use { gradBuilder ->
                gradBuilder.makeShader().use { source ->
                    RuntimeEffect.makeForShader(desktopOpticalShader(0)).use { optics ->
                        RuntimeShaderBuilder(optics).use { lens ->
                            lens.child("backdrop", source)
                            lens.uniform("origin", 32f, 0f)
                            lens.uniform("axisX", 1f, 0f)
                            lens.uniform("axisY", 0f, 1f)
                            lens.uniform("extent", 40f, 30f)
                            lens.uniform("cornerRadii", 0f, 0f, 0f, 0f)
                            lens.uniform("nativeEdgeClear", 1f)
                            lens.uniform("nativeEdgeDark", 0f)
                            lens.uniform("outerStrokeEnabled", 0f)
                            lens.uniform("controlProfile", 0f, 0f, 0f, 0f)
                            lens.uniform("edgeWidth", 1f)
                            lens.uniform("tint", 0f, 0f, 0f, 0f)
                            lens.uniform("adaptive", 0f)
                            lens.uniform("lens", 1f / 15f, -30f, 1f / 16f, 16f)
                            lens.uniform("frosting", 0f, -30f, 0f, 0f)
                            lens.uniform("fillRecipe", 0f, 0f, 0f, 0f)
                            lens.uniform("outerOpacity", 0f)
                            lens.uniform("faceResponse", 0f, 0f, 1f, 0f)
                            lens.makeShader().use { sampled ->
                                Surface.makeRasterN32Premul(80, 60).use { surface ->
                                    Paint().use { paint ->
                                        paint.shader = sampled
                                        surface.canvas.drawRect(Rect.makeWH(80f, 60f), paint)
                                    }
                                    surface.makeImageSnapshot().use { result ->
                                        org.jetbrains.skia.Bitmap.makeFromImage(result).use { pixels ->
                                            for (x in 3..39) {
                                                val depth = (x + .5f) / 15f
                                                val u = depth.coerceIn(0f, 1f)
                                                val want = 255f * (32f + x + .5f + 30f * (1f - sqrt(u * (2f - u)))) / 160f
                                                val got = (pixels.getColor(x, 29) ushr 16) and 255
                                                assertTrue(abs(got - want) <= 1f, "x=$x; expected $want, got $got")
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
    }
}
