package io.github.lladlam.winglass

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlassDynamicRangeTest {
    @Test fun requestIsNotMistakenForNativeHdrPresentation() {
        val default = desktopGlassDynamicRange(false, 0f)
        assertEquals(GlassWorkingPrecision.Sdr8, default.workingPrecision)
        assertNull(default.desiredHeadroom)
        val requested = desktopGlassDynamicRange(true, 2.5f)
        assertTrue(requested.hdrRequested)
        assertEquals(2.5f, requested.desiredHeadroom)
        assertEquals(GlassWorkingPrecision.ExtendedSrgbF16, requested.workingPrecision)
        assertEquals(GlassPresentation.ComposeSdr, requested.presentation)
        assertNull(requested.appliedHeadroom)
        assertNull(requested.displaySupportsHdr)
        assertNull(requested.availableDisplayHeadroom)
        for (value in listOf(Float.NaN, Float.POSITIVE_INFINITY, -.1f, .5f, 10001f)) {
            assertFailsWith<IllegalArgumentException> { desktopGlassDynamicRange(true, value) }
        }
    }

    @Test fun f16BackdropAndMipsPreserveValuesOutsideSdrChannelBounds() {
        val precision = GlassWorkingPrecision.ExtendedSrgbF16
        BackdropFrame(precision).let { frame ->
            try {
                val input = frame.bufferFor(16, 8)
                assertEquals(ColorType.RGBA_F16, input.imageInfo.colorType)
                assertDc(input, floatArrayOf(1.6f, -.15f, .4f, 1f), produce = true)
                frame.shader = input.makeImageSnapshot().use {
                    it.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
                }
                val src = requireNotNull(frame.sourceLevel())
                val levels = frame.opticalMips.levels(src, 5)
                assertEquals(listOf(8 to 4, 4 to 2, 2 to 1, 1 to 1),
                    levels.map { it.width to it.height })
                assertTrue(levels.all { it.workingRange == precision })
                precision.makeSurface(1, 1).use { out ->
                    for (level in listOf(src) + levels) {
                        blit(out, level.shader)
                        assertDc(out, floatArrayOf(1.6f, -.15f, .4f, 1f))
                    }
                }
            } finally { frame.releaseBuffer() }
        }
    }

    @Test fun defaultBufferStillUsesEightBitAndClipsOnOutput() {
        val frame = BackdropFrame()
        try {
            val sdr = frame.bufferFor(1, 1)
            assertEquals(4, sdr.imageInfo.bytesPerPixel)
            constant { shader -> blit(sdr, shader) }
            sdr.makeImageSnapshot().use { image ->
                Bitmap.makeFromImage(image).use { pixels ->
                    val c = pixels.getColor(0, 0)
                    assertEquals(255, (c ushr 16) and 255)
                    assertEquals(0, (c ushr 8) and 255)
                }
            }
        } finally { frame.releaseBuffer() }
    }

    private fun constant(block: (Shader) -> Unit) {
        RuntimeEffect.makeForShader("half4 main(float2 p) { return half4(1.6, -.15, .4, 1.0); }").use { effect ->
            RuntimeShaderBuilder(effect).use { builder -> builder.makeShader().use(block) }
        }
    }

    private fun blit(out: Surface, shader: Shader) {
        Paint().use { paint ->
            paint.shader = shader
            paint.blendMode = org.jetbrains.skia.BlendMode.SRC
            out.canvas.drawRect(Rect.makeWH(out.width.toFloat(), out.height.toFloat()), paint)
        }
    }

    private fun assertDc(surface: Surface, expected: FloatArray, produce: Boolean = false) {
        if (produce) constant { shader -> blit(surface, shader) }
        surface.makeImageSnapshot().use { image ->
            Bitmap.makeFromImage(image).use { pixels ->
                val sample = surface.imageInfo.withWidthHeight(1, 1)
                val data = ByteBuffer.wrap(requireNotNull(pixels.readPixels(sample, 8, 0, 0)))
                    .order(ByteOrder.nativeOrder())
                expected.forEachIndexed { index, channel ->
                    assertEquals(channel, java.lang.Float.float16ToFloat(data.short), .015f,
                        "Premultiplied channel $index")
                }
            }
        }
    }
}
