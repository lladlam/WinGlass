package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Rect
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopToolbarUnionTest {
    @Test fun rowsAndGapsKeepIndependentMaterialRuns() {
        val a = Rect(5f, 8f, 35f, 38f)
        val b = Rect(43f, 8f, 73f, 38f)
        val c = Rect(99f, 17f, 129f, 47f)
        assertEquals(listOf(listOf(a, b), listOf(c)), desktopToolbarRuns(listOf(c,b,a), 8f))
        assertEquals(listOf(16, 2), desktopToolbarRuns((0 until 18).map { a.translate(androidx.compose.ui.geometry.Offset(it * 38f, 0f)) }, 8f).map { it.size })
    }

    @Test fun threeMemberFieldRendersARealNeckAndCanDetach() {
        val caps = listOf(Rect(8f, 12f, 38f, 42f), Rect(46f, 12f, 76f, 42f), Rect(84f, 12f, 114f, 42f))
        val program = DesktopToolbarUnionShader + """
            half4 main(float2 p) {
                float3 field = glassBoundaryField(p);
                float aa = max(.0001, abs(field.y) + abs(field.z));
                return half4(clamp(.5 - field.x / aa, 0.0, 1.0));
            }
        """
        fun alpha(smoothing: Float, x: Int, y: Int): Int {
            RuntimeEffect.makeForShader(program).use { effect ->
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.bindToolbarUnion(DesktopToolbarUnion(caps, smoothing))
                    builder.makeShader().use { shader ->
                        Surface.makeRasterN32Premul(122, 54).use { surface ->
                            Paint().use { paint ->
                                paint.shader = shader
                                surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(122f, 54f), paint)
                            }
                            surface.makeImageSnapshot().use { snap ->
                                Bitmap.makeFromImage(snap).use { return it.getColor(x,y) ushr 24 }
                            }
                        }
                    }
                }
            }
        }
        assertEquals(0, alpha(0f, 42, 27))
        assertTrue(alpha(36f, 42, 27) > 220)
        assertTrue(alpha(36f, 80, 27) > 220)
        assertEquals(0, alpha(36f, 80, 2))
    }
}
