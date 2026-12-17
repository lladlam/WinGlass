package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface

class DesktopMenuToolbarContourTest {
    private val group = ToolbarMenuOutline(
        listOf(Rect(-48f, -22f, -4f, 22f), Rect(4f, -22f, 48f, 22f)),
        Size(96f, 44f), 36f,
    )
    private val outgoing = Rect(13f, 8f, 109f, 52f)
    private val far = Rect(16f, 91f, 126f, 131f)

    private fun geometry(opacity: Float, mapped: Rect = outgoing, smooth: Float = 0f) =
        DesktopMenuGeometry(
            LiquidMenuMorphFrame(far, 22f, 20f, 0f, 0f, sourceLobe = mapped,
                sourceRadiusX = mapped.height / 2f, sourceRadiusY = mapped.height / 2f,
                smoothing = smooth, sourceOpacity = opacity),
            Offset.Zero, group,
        )

    private fun render(g: DesktopMenuGeometry, gaussian: Boolean, proofName: String? = null): List<Int> {
        val field = if (gaussian) DesktopGroupedMenuGaussianFieldShader else DesktopGroupedMenuField
        return DesktopMenuGaussianCache().use { cache ->
            if (gaussian) assertNotNull(cache.update(g))
            RuntimeEffect.makeForShader(field + """
                half4 main(float2 p) {
                    float d = glassBoundaryField(p).x;
                    return half4(clamp(.5 + d / 48., 0., 1.), 0., 0., 1.);
                }
            """).use { effect ->
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.bindMenuGeometry(g)
                    if (gaussian) cache.bind(builder)
                    builder.makeShader().use { shader ->
                        Surface.makeRasterN32Premul(150, 150).use { surface ->
                            Paint().use { paint ->
                                paint.shader = shader
                                surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(150f, 150f), paint)
                            }
                            surface.makeImageSnapshot().use { image ->
                                org.jetbrains.skia.Bitmap.makeFromImage(image).use { pixels ->
                                    val b = g.outgoing!!
                                    val y = (b.top + .1f * b.height).toInt()
                                    val center = b.center
                                    fun red(x: Int, y: Int) = (pixels.getColor(x, y) ushr 16) and 255
                                    if (proofName != null) System.getenv("WIN_GLASS_CONTOUR_PROOF")?.let { destination ->
                                        val mask = BufferedImage(150, 150, BufferedImage.TYPE_INT_RGB)
                                        for (yy in 0 until mask.height) for (xx in 0 until mask.width) {
                                            mask.setRGB(xx, yy, if (red(xx, yy) < 128) 0xD4E7FA else 0x24223B)
                                        }
                                        ImageIO.write(mask, "png", Path.of(destination, "$proofName.png").toFile())
                                    }
                                    listOf(red(center.x.toInt(), y),
                                        red((center.x + b.width * .27f).toInt(), y),
                                        red(center.x.toInt(), center.y.toInt()))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun menuSourceKeepsTheToolbarNotchAndConnectedBridgeUntilAbsorbed() {
        val retained = render(geometry(1f), false, "same-frame-retained")
        val absorbed = render(geometry(0f), false, "same-frame-capsule")
        if (System.getenv("WIN_GLASS_CONTOUR_PROOF") != null) println("source notch midpoint, kept=${retained[0]} old-capsule=${absorbed[0]}; edge threshold=128")
        assertTrue(retained[0] > 132, "interbutton notch is outside: $retained")
        assertTrue(retained[1] < 122 && retained[2] < 122, "lobes and bridge are inside: $retained")
        assertTrue(absorbed[0] < 122, "ordinary capsule has no notch: $absorbed")
        val midway = render(geometry(.5f), false)
        assertTrue(midway[0] in (absorbed[0]+1) until retained[0], "contour blends continuously: $midway")
    }

    @Test fun gaussianAndAnalyticPathsBothKeepTheProjectedNotch() {
        val narrow = Rect(38f, 9f, 108f, 60f)
        val g = geometry(1f, narrow, 1.4f)
        for (gaussian in listOf(false, true)) {
            val p = render(g, gaussian, if (gaussian) "projected-gaussian" else "projected-analytic")
            assertTrue(p[0] > 129 && p[1] < 124 && p[2] < 126, "$gaussian: $p")
        }
    }
}
