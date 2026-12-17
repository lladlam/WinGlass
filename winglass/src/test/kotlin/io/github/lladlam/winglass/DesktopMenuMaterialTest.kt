package io.github.lladlam.winglass

import androidx.compose.ui.graphics.Color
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

    @Test fun adaptiveGroupHandsOffItsPresentedFractionAndSettlesToTheDestination() {
        for ((environmentDark, sourceTone) in listOf(false to 1f, true to 0f, false to .72f)) {
            fun at(progress: Float): DesktopMenuGeometry {
                val g = geometry(progress)
                return g.copy(toolbarOutline = requireNotNull(g.toolbarOutline).copy(adaptiveToneAtAcquisition = sourceTone))
            }
            val start = at(0f)
            assertEquals(desktopToolbarContactOptics(44f, 1f, sourceTone >= .5f, diffusion,
                adaptiveFraction = sourceTone), start.menuFaceOptics(1f, environmentDark, diffusion))
            val destination = if (environmentDark) 1f else 0f
            val quick = at(.05f)
            assertTrue(abs(requireNotNull(quick.menuOpticalDarkFraction(environmentDark)) - (sourceTone + destination) * .5f) < .001f)
            assertEquals(destination, at(.1f).menuOpticalDarkFraction(environmentDark))
            assertEquals(null, at(1f).menuOpticalDarkFraction(environmentDark))
            assertEquals(regularGlassDiffusionFaceFill(environmentDark, diffusion), at(1f).menuFaceTint(environmentDark, diffusion))
            assertEquals(at(1f).copy(toolbarOutline = null).menuFaceOptics(1f, environmentDark, diffusion),
                at(1f).menuFaceOptics(1f, environmentDark, diffusion))
            assertEquals(start.menuFaceTint(environmentDark, diffusion),
                start.copy(frame = start.frame.copy(sourceOpacity = .2f)).menuFaceTint(environmentDark, diffusion))
        }
    }

    private val stripes = """
        half4 main(float2 p) {
            float f = step(.36, fract(p.x / 11.0 + p.y / 41.0));
            return half4(mix(float3(.12,.24,.38), float3(.74,.54,.68), f), 1.);
        }
    """

    private fun render(
        grouped: Boolean, g: DesktopMenuGeometry, optics: DesktopOptics, proof: String,
        tint: Color = regularGlassDiffusionFaceFill(true, diffusion),
    ): IntArray {
        val w = 124
        val h = 75
        return RuntimeEffect.makeForShader(stripes).use { stripesShader ->
            RuntimeShaderBuilder(stripesShader).use { background ->
                background.makeShader().use { backdrop ->
                    val code = desktopOpticalShader(0, menu = grouped, toolbar = !grouped, groupedMenu = grouped,
                        toolbarPress = g.toolbarPress != null)
                    RuntimeEffect.makeForShader(code).use { effect ->
                        RuntimeShaderBuilder(effect).use { b ->
                            b.child("backdrop", backdrop)
                            b.uniform("origin", 0f, 0f)
                            b.uniform("axisX", 1f, 0f)
                            b.uniform("axisY", 0f, 1f)
                            b.uniform("extent", 62f, 37.5f)
                            if (grouped) b.bindMenuGeometry(g) else
                                b.bindToolbarUnion(DesktopToolbarUnion(group.capsules.map { it.translate(outgoing.center) }, group.smoothness))
                            g.toolbarPress?.let { b.bindToolbarPress(it) }
                            b.uniform("nativeEdgeDark", optics.edgeDarkFraction ?: if (optics.dark) 1f else 0f)
                            b.uniform("nativeEdgeClear", 0f)
                            b.uniform("outerStrokeEnabled", 1f)
                            b.uniform("controlProfile", 0f, 0f, 0f, 0f)
                            b.uniform("edgeWidth", 1f)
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

    @Test fun controlledSkiaDarkGroupMatchesTheStartingMenuInsteadOfFlashingLight() {
        val start = geometry(0f)
        val matching = start.copy(toolbarOutline = group.copy(adaptiveToneAtAcquisition = 1f))
        val source = render(false, start, desktopToolbarContactOptics(44f, 1f, true, diffusion, adaptiveFraction = 1f),
            "07-adaptive-original")
        val old = render(true, start, start.menuFaceOptics(1f, false, diffusion),
            "08-adaptive-old", start.menuFaceTint(false, diffusion))
        val actual = render(true, matching, matching.menuFaceOptics(1f, false, diffusion),
            "09-adaptive-new", matching.menuFaceTint(false, diffusion))
        // Same backdrop in all cases. Measure interiors away from the Gaussian/analytic contour rim.
        val interior = (23..45).flatMap { y -> ((25..49) + (75..99)).map { x -> y * 124 + x } }
        fun delta(frame: IntArray) = interior.sumOf { i ->
            listOf(0, 8, 16).sumOf { n -> abs((source[i] ushr n and 255) - (frame[i] ushr n and 255)) }
        }
        val previous = delta(old)
        val retained = delta(actual)
        if (System.getenv("WIN_GLASS_MATERIAL_PROOF") != null)
            println("Adaptive dark toolbar into light menu; same backdrop RGB absolute difference $previous -> $retained")
        assertTrue(previous > 3000)
        assertTrue(retained * 4 < previous, "$previous vs $retained")
    }

    private val held = ToolbarSharedPress(Offset(-28f, -4f), Offset(33f, 33f), Offset(.35f, .85f),
        4f, Rect(-48f, -22f, -4f, 22f), true)

    @Test fun pressedLightTransfersAtTheSamePixelsOnTheSameMaterial() {
        val start = geometry(0f)
        val optics = start.menuFaceOptics(1f, true, diffusion)
        val projected = requireNotNull(ToolbarMenuOpeningLight().project(start) { held })
        val lit = start.copy(toolbarPress = projected)
        val toolbar = render(false, lit, optics, "04-held-toolbar")
        val oldPortal = render(true, start, optics, "05-no-handoff-light")
        val newPortal = render(true, lit, optics, "06-transferred-light")
        val aware = (18..47).flatMap { y -> (21..53).map { x -> y * 124 + x } }
        fun delta(a: IntArray, b: IntArray) = aware.sumOf { i ->
            listOf(0, 8, 16).sumOf { n -> abs((a[i] ushr n and 255) - (b[i] ushr n and 255)) }
        }
        val baseline = delta(toolbar, oldPortal)
        val actual = delta(toolbar, newPortal)
        if (System.getenv("WIN_GLASS_MATERIAL_PROOF") != null)
            println("Held highlight handoff, ROI 33×30: RGB abs difference $baseline -> $actual")
        assertTrue(baseline > 3000)
        assertTrue(actual * 4 < baseline, "source and portal jump: $baseline vs $actual")
    }

    @Test fun retainedPressProjectsInBothDirectionsAndDoesNotReappearOnClose() {
        for (mirror in listOf(1f, -1f)) {
            val old = held.copy(center = Offset(held.center.x * mirror, held.center.y))
            val light = ToolbarMenuOpeningLight()
            val start = geometry(0f)
            val first = requireNotNull(light.project(start) { old })
            assertEquals(outgoing.center + old.center, first.center)
            val moving = start.copy(frame = start.frame.copy(
                sourceLobe = Rect(100f, 50f, 148f, 116f), sourceOpacity = .25f,
            ), origin = Offset(10f, 15f))
            val later = requireNotNull(light.project(moving) { error("owner switched") })
            assertEquals(Offset(114f + old.center.x * .5f, 68f + old.center.y * 1.5f), later.center)
            assertEquals(Offset(16.5f, 49.5f), later.radius)
            assertEquals(old.opacity * .25f, later.opacity)
            assertEquals(later.opacity, light.project(start) { error("acquired twice") }?.opacity)
            assertEquals(null, light.project(geometry(1f, 0f)) { error("acquired twice") })
            assertEquals(null, light.project(start) { error("glow replay") })
        }
    }


    @Test fun liftingOneMemberPreservesItsLayoutGroupButTransfersItsActualContour() {
        val left = Rect(0f, 0f, 44f, 44f)
        val right = Rect(52f, 0f, 96f, 44f)
        val enlarged = Rect(42f, -9f, 104f, 53f)
        val separate = Rect(144f, 0f, 188f, 44f)
        val group = desktopToolbarKeyedRuns(listOf(ToolbarMenuMember("c", separate),
            ToolbarMenuMember("a", left), ToolbarMenuMember("b", enlarged, right)), 8f)
        assertEquals(listOf(listOf("a", "b"), listOf("c")), group.map { row -> row.map { it.key } })
        val actual = requireNotNull(toolbarMenuSource(group, right))
        assertEquals(Rect(0f, -9f, 104f, 53f), actual.bounds)
        assertEquals(enlarged, actual.capsules.last().translate(actual.bounds.center))
        assertEquals(null, toolbarMenuSource(group, separate))

        val pose = desktopButtonTransform(Size(44f, 44f), 1f, 1f, Offset(-17f, 6f), false)
        val center = Offset(22f, 22f)
        val p = Offset(18f, 38f)
        val result = desktopUnpressPoint(p, center, pose)
        val offset = result - center
        val roundTrip = Offset(offset.x * pose.scaleX, offset.y * pose.scaleY) + center + pose.translation
        assertTrue((p - roundTrip).getDistance() < .0001f)
    }

}
