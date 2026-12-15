package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Rect
import io.github.lladlam.winglass.glass.LiquidMenuMorphMotion
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopMenuFieldTest {
    @Test fun menuCompilesAtEveryMipDepth() {
        for (levels in 0..DesktopGlassMaxLevels) RuntimeEffect.makeForShader(
            desktopOpticalShader(levels, menu = true),
        ).close()
    }

    @Test fun opposedEdgesFuseWithoutFillingRectangularAllocation() {
        val source = "const float edgeWidth = 1.0;\n" + DesktopMenuField + DesktopNativeEdges + """
            half4 main(float2 p) {
                return half4(nativeGlassShapeCoverage(glassBoundaryField(p), 1.0));
            }
        """
        fun alpha(smooth: Float, x: Int, y: Int): Int {
            RuntimeEffect.makeForShader(source).use { effect ->
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.uniform("incoming", 20.5f, 24.5f, 10f, 12f)
                    builder.uniform("outgoing", 44.5f, 24.5f, 10f, 12f)
                    builder.uniform("incomingRadii", 5f, 8f)
                    builder.uniform("outgoingRadii", 5f, 8f)
                    builder.uniform("merge", smooth, 1f)
                    builder.makeShader().use { shader ->
                        Surface.makeRasterN32Premul(64, 48).use { surface ->
                            Paint().use { paint ->
                                paint.shader = shader
                                surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(64f, 48f), paint)
                            }
                            surface.makeImageSnapshot().use { image ->
                                Bitmap.makeFromImage(image).use { pixels -> return pixels.getColor(x,y) ushr 24 }
                            }
                        }
                    }
                }
            }
        }
        assertEquals(0, alpha(0f, 32, 24), "hard union leaves the four-pixel gap untouched")
        assertEquals(255, alpha(16f, 32, 24), "opposing normals bridge the gap")
        assertEquals(255, alpha(16f, 20, 24))
        assertEquals(255, alpha(16f, 44, 24))
        assertEquals(0, alpha(16f, 32, 4))
    }

    @Test fun motionSettlesAtMeasuredBodyAndAllowsInterruptedCollapse() {
        val anchor = Rect(300f, 140f, 430f, 184f)
        val target = Rect(285f, 190f, 445f, 360f)
        val motion = LiquidMenuMorphMotion()
        motion.initialize(anchor, target, 24f)
        motion.retarget(true)
        motion.advanceBy(.05f)
        assertTrue(motion.frame.smoothing > 0f)
        assertTrue(motion.frame.sourceLobe!!.width < anchor.width)
        motion.retarget(false)
        motion.advanceBy(.05f)
        motion.retarget(true)
        repeat(240) { motion.advanceBy(1f / 120f) }
        assertTrue(motion.isExpandedSettled)
        assertEquals(target, motion.frame.bounds)
        assertEquals(1f, motion.frame.contentProgress, .001f)
    }
}
