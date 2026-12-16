package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.math.PI
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopButtonMotionTest {
    @Test fun liftUsesUpstreamPhysicalSizingAndIsDensityInvariant() {
        val compact = desktopButtonTransform(Size(100f, 34f), 1f, 1f, Offset.Zero, false)
        val hiDpi = desktopButtonTransform(Size(200f, 68f), 2f, 1f, Offset.Zero, false)
        assertEquals(1.16f, compact.scaleX, .0001f)
        assertEquals(compact, hiDpi)
        val expanded = desktopButtonTransform(Size(240f, 160f), 1f, 1f, Offset.Zero, true)
        assertEquals(1f + 4f / 240f, expanded.scaleX, .0001f)
    }

    @Test fun dragUsesTanhAndSeparateXAndYStretch() {
        val size = Size(96f, 32f)
        val neutral = desktopButtonTransform(size, 1f, .65f, Offset.Zero, false)
        val right = desktopButtonTransform(size, 1f, .65f, Offset(120f, 0f), false)
        val left = desktopButtonTransform(size, 1f, .65f, Offset(-120f, 0f), false)
        val down = desktopButtonTransform(size, 1f, .65f, Offset(0f, 120f), false)
        assertTrue(right.translation.x in 0f..32f)
        assertEquals(-right.translation.x, left.translation.x, .0001f)
        assertEquals(right.scaleX, left.scaleX, .0001f)
        assertEquals(neutral.scaleY, right.scaleY, .0001f)
        assertEquals(neutral.scaleX, down.scaleX, .0001f)
        assertTrue(down.scaleY > neutral.scaleY)
    }

    @Test fun flexUsesIndependentMeasuredSpringCurvesAndRawOvershootOnlyWhenRequested() {
        fun stiffness(seconds: Double) = (4 * PI * PI / (seconds * seconds)).toFloat()
        val small = desktopButtonSpring(true, true, 44f)
        val large = desktopButtonSpring(false, true, 160f)
        assertEquals(stiffness(.262), small.stiffness, .0001f)
        assertEquals(.625f, small.dampingRatio, .0001f)
        assertEquals(stiffness(.36), large.stiffness, .0001f)
        assertEquals(.6f, large.dampingRatio, .0001f)
        assertEquals(DesktopButtonSpring(.5f, 300f), desktopButtonSpring(false, false, 300f))
        val size = Size(96f, 32f)
        val full = desktopButtonTransform(size, 1f, 1f, Offset.Zero, false)
        val clipped = desktopButtonTransform(size, 1f, 1.15f, Offset.Zero, false)
        val elastic = desktopButtonTransform(size, 1f, 1.15f, Offset.Zero, true)
        assertEquals(full, clipped)
        assertTrue(elastic.scaleX > full.scaleX)
    }

    @Test fun rasterGlowUsesDestinationColorAndRespondsToPointerAndRelease() {
        RuntimeEffect.makeForShader(DesktopButtonPressMask).use { mask ->
            RuntimeEffect.makeForBlender(DesktopButtonPressBlend).use { blend ->
                blend.makeBlender(null).use { blender ->
                    fun render(progress: Float, center: Float, radius: Float): List<Int> {
                        Surface.makeRasterN32Premul(80, 14).use { surface ->
                            surface.canvas.clear(0xFF314963.toInt())
                            RuntimeShaderBuilder(mask).use { b ->
                                b.uniform("pressCenter", center, 7f)
                                b.uniform("pressRadius", radius, radius)
                                b.uniform("pressOpacity", .12f * progress, progress)
                                b.uniform("pressDodgeGain", desktopButtonDodgeGain(false, null))
                                b.makeShader().use { shader ->
                                    Paint().use { paint ->
                                        paint.shader = shader
                                        paint.blender = blender
                                        surface.canvas.drawRect(Rect.makeWH(80f, 14f), paint)
                                    }
                                }
                            }
                            surface.makeImageSnapshot().use { image ->
                                Bitmap.makeFromImage(image).use { bitmap ->
                                    return (0 until 80).map { x -> bitmap.getColor(x, 7) }
                                }
                            }
                        }
                    }
                    fun blue(rgb: Int) = rgb and 255
                    val rest = render(0f, 20.5f, 7.5f)
                    val left = render(1f, 20.5f, 7.5f)
                    val right = render(1f, 60.5f, 7.5f)
                    val release = render(.15f, 20.5f, 30f)
                    assertTrue(rest.all { it == 0xFF314963.toInt() })
                    assertTrue(blue(left[20]) > blue(left[60]) + 10)
                    assertTrue(blue(right[60]) > blue(right[20]) + 10)
                    assertTrue(blue(release[20]) in (blue(rest[20]) + 1) until blue(left[20]))
                    assertTrue(left.all { it ushr 24 == 255 })
                    assertTrue(desktopButtonDodgeGain(false, Color.Black) > desktopButtonDodgeGain(false, Color.White))
                }
            }
        }
    }
}
