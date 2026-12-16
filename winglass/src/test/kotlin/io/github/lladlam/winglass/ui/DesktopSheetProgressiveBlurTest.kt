package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import io.github.lladlam.winglass.scaffold.desktopScrollEdgeShader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface

class DesktopSheetProgressiveBlurTest {
    private fun line(shader: (Shader) -> Shader, sourceX: Int = 32): List<Int> {
        val w = 65
        val h = 62
        Surface.makeRasterN32Premul(w, h).use { origin ->
            origin.canvas.clear(0xFF000000.toInt())
            Paint().use {
                it.color = 0xFFFFFFFF.toInt()
                origin.canvas.drawRect(Rect.makeLTRB(sourceX.toFloat(), 0f, sourceX + 1f, h.toFloat()), it)
            }
            origin.makeImageSnapshot().use { image ->
                image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { input ->
                    shader(input).use { effect ->
                        Surface.makeRasterN32Premul(w, h).use { rendered ->
                            rendered.canvas.clear(0)
                            Paint().use {
                                it.shader = effect
                                rendered.canvas.drawRect(Rect.makeWH(w.toFloat(), h.toFloat()), it)
                            }
                            rendered.makeImageSnapshot().use { snap ->
                                Bitmap.makeFromImage(snap).use { bitmap ->
                                    return (0 until w).map { x -> (bitmap.getColor(x, 14) ushr 16) and 255 }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun sampledGaussianHasNoDetachedPositiveLobes() {
        val old = line({ desktopScrollEdgeShader(it, Offset.Zero, Offset(1f, 0f),
            Offset(0f, 1f), 62f, 10f, 1f) }).drop(32).take(13)
        val gaussian = line({ desktopSheetProgressiveShader(it, false, 65f, 62f, 10f, 1f) })
        val right = gaussian.drop(32).take(13)
        assertTrue(old.zipWithNext().any { (a, b) -> a < b }, old.toString())
        assertTrue(right.zipWithNext().all { (a, b) -> a >= b }, right.toString())
        assertEquals(right, gaussian.take(33).reversed().take(13))
        assertTrue(right[1] > 0 && right[8] > 0 && right[11] == 0, right.toString())
    }

    @Test fun inBoundsWeightsRetainEdgeLightAndRevealZeroIsTransparent() {
        val edge = line({ desktopSheetProgressiveShader(it, false, 65f, 62f, 10f, 1f) }, sourceX = 0)
        assertTrue(edge[0] > 25 && edge[3] > 0 && edge[11] == 0, edge.take(13).toString())
        val off = line({ desktopSheetProgressiveShader(it, true, 62f, 62f, 10f, 0f) })
        assertTrue(off.all { it == 0 }, off.toString())
    }
}
