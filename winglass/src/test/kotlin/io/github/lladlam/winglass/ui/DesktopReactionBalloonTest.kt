package io.github.lladlam.winglass.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.lladlam.winglass.DesktopToolbarUnionShader
import io.github.lladlam.winglass.bindToolbarUnion
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopReactionBalloonTest {
    @OptIn(androidx.compose.ui.InternalComposeUiApi::class)
    @Before fun installSkia() { registerSkikoComposeImplementation() }

    @Test fun shaderAndOpaqueFallbackMergeOnlyCloseOpposingEdges() {
        val touching = pair(.5f)
        val parted = pair(5f)
        assertTrue(coverage(touching, shader = true) > 160)
        assertTrue(coverage(touching, shader = false) > 128)
        assertEquals(0, coverage(parted, shader = true))
        assertEquals(0, coverage(parted, shader = false))
    }

    @Test fun onlyNonemptyLobesAreBoundAndScreenCoordinatesDoNotFlip() {
        val balloon = DesktopReactionBalloon(
            DesktopReactionGeometry(Rect.Zero, listOf(
                DesktopReactionLobe(Offset(9f, 17f), 0f),
                DesktopReactionLobe(Offset(13f, 27f), 4f),
            ), 1.66f), ReactionBridgeBuilder(), 64.24f,
        )
        val d = Density(2f)
        val union = requireNotNull(balloon.opticalUnion(d))
        assertEquals(listOf(Rect(18f, 46f, 34f, 62f)), union.capsules)
        assertEquals(balloon.createOutline(Size(100f, 100f), LayoutDirection.Ltr, d).bounds,
            balloon.createOutline(Size(100f, 100f), LayoutDirection.Rtl, d).bounds)
        assertFalse(DesktopReactionGeometry(Rect.Zero, emptyList(), 3.9f).isNotEmpty)
    }

    private fun pair(gap: Float) = DesktopReactionBalloon(
        DesktopReactionGeometry(Rect.Zero, listOf(
            DesktopReactionLobe(Offset(30.5f - 8f - gap / 2f, 16.5f), 8f),
            DesktopReactionLobe(Offset(30.5f + 8f + gap / 2f, 16.5f), 8f),
        ), 3.9f), ReactionBridgeBuilder(), 64.24f,
    )

    private fun coverage(balloon: DesktopReactionBalloon, shader: Boolean): Int {
        Surface.makeRasterN32Premul(64, 34).use { surface ->
            surface.canvas.clear(0)
            if (shader) RuntimeEffect.makeForShader(DesktopToolbarUnionShader + """
                half4 main(float2 p) {
                    float a = clamp(0.5 - glassBoundaryField(p).x, 0.0, 1.0);
                    return half4(a, a, a, a);
                }
                """).use { effect ->
                RuntimeShaderBuilder(effect).use { builder ->
                    builder.bindToolbarUnion(requireNotNull(balloon.opticalUnion(Density(1f))))
                    builder.makeShader().use { material ->
                        Paint().use { paint ->
                            paint.shader = material
                            surface.canvas.drawRect(org.jetbrains.skia.Rect.makeWH(64f, 34f), paint)
                        }
                    }
                }
            } else CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr,
                surface.canvas.asComposeCanvas(), Size(64f, 34f),
            ) {
                drawOutline(balloon.createOutline(size, layoutDirection, this), Color.White)
            }
            surface.makeImageSnapshot().use { image ->
                Bitmap.makeFromImage(image).use { return it.getColor(30, 16) ushr 24 }
            }
        }
    }
}
