package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Rect
import org.jetbrains.skia.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.test.assertContentEquals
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

    @OptIn(androidx.compose.ui.InternalComposeUiApi::class)
    @Test fun tapbackSparsePaintRetainsEveryCoveredPixelAndOutwardStroke() {
        registerSkikoComposeImplementation()
        val shaderSource = DesktopToolbarUnionShader + "uniform float edgeWidth;\n" + DesktopNativeEdges + """
            half4 main(float2 p) {
                float3 field = glassBoundaryField(p);
                float coverage = nativeGlassShapeCoverage(field, 1.0);
                float keyFill = nativeGlassStrokeKeyFill(field, edgeWidth, 1.0, -0.275);
                return half4(clamp(coverage + keyFill, 0.0, 1.0));
            }
        """
        RuntimeEffect.makeForShader(shaderSource).use { effect ->
            for (scale in listOf(1f, 1.75f)) for (gap in listOf(-5f, 0f, 5f)) {
                val capsules = listOf(
                    Rect(8f, 4f, 510f, 68f),
                    Rect(245f, 64f + gap, 289f, 108f + gap),
                    Rect(276f, 96f + gap, 292f, 112f + gap),
                    Rect(290f, 110f + gap, 298f, 118f + gap),
                ).map { Rect(it.left * scale, it.top * scale, it.right * scale, it.bottom * scale) }
                val union = DesktopToolbarUnion(capsules, 3.9f * scale, sparsePaint = true)
                val clips = union.sparsePaintBounds(scale)
                val full = union.paintBounds
                fun occupied(rect: Rect) = rect.width * rect.height
                assertTrue(clips.sumOf { occupied(it).toDouble() } < occupied(full) * .84)
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.uniform("edgeWidth", scale)
                    builder.bindToolbarUnion(union)
                    builder.makeShader().use { effectShader ->
                        val w = 920
                        val h = 230
                        fun render(sparse: Boolean): IntArray = Surface.makeRasterN32Premul(w, h).use { surface ->
                            surface.canvas.clear(0)
                            Paint().use { paint ->
                                paint.shader = effectShader
                                val paintRect = org.jetbrains.skia.Rect.makeLTRB(full.left,full.top,full.right,full.bottom)
                                if (sparse) {
                                    val support = Path().apply { clips.forEach { addRect(it) } }
                                    CanvasDrawScope().draw(Density(scale), LayoutDirection.Ltr,
                                        surface.canvas.asComposeCanvas(), Size(w.toFloat(),h.toFloat()),
                                    ) { clipPath(support) { surface.canvas.drawRect(paintRect,paint) } }
                                } else surface.canvas.drawRect(paintRect, paint)
                            }
                            surface.makeImageSnapshot().use { image ->
                                Bitmap.makeFromImage(image).use { bitmap ->
                                    IntArray(w * h) { bitmap.getColor(it % w, it / w) }
                                }
                            }
                        }
                        assertContentEquals(render(false), render(true), "density=$scale gap=$gap")
                    }
                }
            }
        }
        val normal = DesktopToolbarUnion(listOf(Rect(0f,0f,20f,20f), Rect(23f,0f,43f,20f)), 6f)
        assertTrue(normal.sparsePaintBounds(1f).isEmpty())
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
