package io.github.lladlam.winglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.lladlam.winglass.glass.LiquidMenuMorphFrame
import io.github.lladlam.winglass.glass.regularGlassDiffusionFaceFill
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface

class DesktopMenuMaterialTest {
    private val group = ToolbarMenuOutline(
        listOf(Rect(-48f, -22f, -4f, 22f), Rect(4f, -22f, 48f, 22f)),
        Size(96f, 44f), 36f,
    )
    private val outgoing = Rect(14f, 13f, 110f, 57f)
    private val incoming = Rect(58f, 31f, 66f, 39f)
    private val diffusion = .32f

    private fun geometry(t: Float, sourceOpacity: Float = 1f, density: Float = 1f): DesktopMenuGeometry {
        fun Rect.px() = Rect(left * density, top * density, right * density, bottom * density)
        val outline = group.copy(capsules = group.capsules.map { it.px() },
            size = Size(group.size.width * density, group.size.height * density), smoothness = group.smoothness * density)
        return DesktopMenuGeometry(
            LiquidMenuMorphFrame(incoming.px(), 4f * density, 4f * density, t, 1f,
                sourceLobe = outgoing.px(), sourceRadiusX = 22f * density, sourceRadiusY = 22f * density,
                sourceOpacity = sourceOpacity, lensHeight = 12f * density, lensAmount = -9f * density,
                portalBlur = 3f * density),
            Offset.Zero, outline,
        )
    }

    @Test fun handoffMatchesExactToolbarAtBothEndsAndLeavesOrdinaryMenusAlone() {
        for (dark in listOf(false, true)) for (density in listOf(1f, 1.5f, 2f)) {
            val source = geometry(0f, density = density)
            val toolbar = desktopToolbarContactOptics(44f * density, density, dark, diffusion)
            assertEquals(toolbar, source.menuFaceOptics(density, dark, diffusion))
            assertEquals(0f, source.extraMenuLensWeight)
            val ending = source.copy(frame = source.frame.copy(contentProgress = 1f), toolbarOutline = null)
            assertEquals(ending.menuFaceOptics(density, dark, diffusion),
                ending.copy(toolbarOutline = source.toolbarOutline).menuFaceOptics(density, dark, diffusion))
            assertEquals(1f, source.copy(toolbarOutline = null).extraMenuLensWeight)
            assertEquals(1f, source.copy(frame = source.frame.copy(sourceLobe = null)).menuMaterialProgress)
        }
    }

    @Test fun extraLensUnwindsWhenReversingEvenIfIconOpacityIsNotSettled() {
        val sequence = listOf(0f, .02f, .05f, .15f, 1f, .15f, .05f, .02f, 0f)
        val strengths = sequence.map { geometry(it, sourceOpacity = .63f).extraMenuLensWeight }
        val expected = listOf(0f, .2f, .5f, 1f, 1f, 1f, .5f, .2f, 0f)
        assertTrue(strengths.zip(expected).all { (a,b) -> abs(a-b) < .0001f })
        val start = geometry(0f, sourceOpacity = .25f).menuFaceOptics(1f, true, diffusion)
        val near = geometry(.01f).menuFaceOptics(1f, true, diffusion)
        val far = geometry(.2f).menuFaceOptics(1f, true, diffusion)
        assertTrue(start.luminanceRollOff < near.luminanceRollOff && near.luminanceRollOff < far.luminanceRollOff)
        assertTrue(abs(near.blurRadius - start.blurRadius) < abs(far.blurRadius - start.blurRadius))
    }

    private val stripes = """
        half4 main(float2 p) {
            float f = step(.36, fract(p.x / 11.0 + p.y / 41.0));
            return half4(mix(float3(.12,.24,.38), float3(.74,.54,.68), f), 1.);
        }
    """

    private fun render(grouped: Boolean, g: DesktopMenuGeometry, optics: DesktopOptics, proof: String): IntArray {
        val w = 124
        val h = 75
        return RuntimeEffect.makeForShader(stripes).use { stripesShader ->
            RuntimeShaderBuilder(stripesShader).use { background ->
                background.makeShader().use { backdrop ->
                    val code = desktopOpticalShader(0, menu = grouped, toolbar = !grouped, groupedMenu = grouped)
                    RuntimeEffect.makeForShader(code).use { effect ->
                        RuntimeShaderBuilder(effect).use { b ->
                            b.child("backdrop", backdrop)
                            b.uniform("origin", 0f, 0f)
                            b.uniform("axisX", 1f, 0f)
                            b.uniform("axisY", 0f, 1f)
                            b.uniform("extent", 62f, 37.5f)
                            if (grouped) b.bindMenuGeometry(g) else
                                b.bindToolbarUnion(DesktopToolbarUnion(group.capsules.map { it.translate(outgoing.center) }, group.smoothness))
                            b.uniform("nativeEdgeDark", 1f)
                            b.uniform("nativeEdgeClear", 0f)
                            b.uniform("outerStrokeEnabled", 1f)
                            b.uniform("controlProfile", 0f, 0f, 0f, 0f)
                            b.uniform("edgeWidth", 1f)
                            val tint = regularGlassDiffusionFaceFill(true, diffusion)
                            b.uniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
                            b.uniform("adaptive", 0f)
                            b.bindDesktopOptics(optics)
                            b.makeShader().use { shader ->
                                Surface.makeRasterN32Premul(w, h).use { surface ->
                                    Paint().use { paint ->
                                        paint.shader = backdrop
                                        surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()), paint)
                                        paint.shader = shader
                                        surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()), paint)
                                    }
                                    surface.makeImageSnapshot().use { image ->
                                        Bitmap.makeFromImage(image).use { data ->
                                            val rgba = IntArray(w * h) { idx -> data.getColor(idx % w, idx / w) }
                                            System.getenv("WIN_GLASS_MATERIAL_PROOF")?.let { dir ->
                                                val buf = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                                                buf.setRGB(0,0,w,h,rgba,0,w)
                                                ImageIO.write(buf, "png", Path.of(dir, "$proof.png").toFile())
                                            }
                                            rgba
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

    @Test fun sameContourAndBackdropNoLongerJumpToTheMenuMaterialAtHandoff() {
        val g = geometry(0f)
        val toolbar = desktopToolbarContactOptics(44f, 1f, true, diffusion)
        val before = g.copy(toolbarOutline = null).menuFaceOptics(1f,true,diffusion)
        val new = g.menuFaceOptics(1f,true,diffusion)
        val physicalToolbar = render(false, g, toolbar, "01-live-toolbar")
        val oldJump = render(true, g, before, "02-old-handoff")
        val eased = render(true, g, new, "03-matched-handoff")
        fun distance(a: IntArray, b: IntArray): Pair<Int,Int> {
            var count = 0
            var sum = 0
            for (y in 17..52) for (x in 21..102) {
                val i = y * 124 + x
                val diff = listOf(0, 8, 16).sumOf { n -> abs((a[i] ushr n and 255) - (b[i] ushr n and 255)) }
                if (diff > 12) count++
                sum += diff
            }
            return count to sum
        }
        val baseline = distance(physicalToolbar, oldJump)
        val matched = distance(physicalToolbar, eased)
        if (System.getenv("WIN_GLASS_MATERIAL_PROOF") != null)
            println("Identical striped source; ROI 82×36; RGB abs delta old=$baseline, matched=$matched")
        assertTrue(baseline.first > 200, "Expected a visible material jump: $baseline")
        assertTrue(matched.second * 3 < baseline.second, "Material handoff got worse: $baseline versus $matched")
    }
}
