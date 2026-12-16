package io.github.lladlam.winglass.scaffold

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

class DesktopScrollEdgeTest {
    private fun render(reveal: Float, offset: Float = 0f): IntArray {
        Surface.makeRasterN32Premul(64, 80).use { source ->
            source.canvas.clear(0xff101010.toInt())
            Paint().use { ink ->
                ink.color = 0xffff2020.toInt()
                source.canvas.drawRect(Rect.makeLTRB(32f, 0f, 64f, 80f), ink)
            }
            source.makeImageSnapshot().use { src ->
                src.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { backdrop ->
                    desktopScrollEdgeShader(backdrop, Offset(offset, 0f), Offset(1f, 0f), Offset(0f, 1f),
                        60f, 10f, reveal).use { shader ->
                        Surface.makeRasterN32Premul(64, 62).use { output ->
                            output.canvas.clear(0)
                            Paint().use { p ->
                                p.shader = shader
                                output.canvas.drawRect(Rect.makeWH(64f, 62f), p)
                            }
                            output.makeImageSnapshot().use { snap ->
                                Bitmap.makeFromImage(snap).use { pix ->
                                    return intArrayOf(pix.getColor(29, 12), pix.getColor(29, 59),
                                        pix.getColor(1, 12), pix.getColor(29, 61))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun topBandBlursActualColoredContentAndLowerEdgeDisappears() {
        val pixels = render(1f)
        fun red(c: Int) = (c ushr 16) and 255
        assertTrue(red(pixels[0]) > red(pixels[2]) + 15, "red bleed into left of original hard edge")
        assertTrue(pixels[1] ushr 24 < pixels[0] ushr 24)
        assertEquals(0, pixels[3] ushr 24)
    }

    @Test fun revealAndWindowOffsetsRemainIndependent() {
        val start = render(0f)
        assertTrue(start.all { it ushr 24 == 0 })
        val partial = render(.5f)
        assertTrue(partial[0] ushr 24 in 126..130)
        val shifted = render(1f, -12f)
        assertEquals(0xff101010.toInt(), shifted[0])
    }
}
