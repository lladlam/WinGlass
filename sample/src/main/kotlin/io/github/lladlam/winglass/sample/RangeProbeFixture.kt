package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.ProvideGlassDynamicRange
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.currentGlassDynamicRange
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.NavigationGlassMaterial
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

private val patches by lazy {
    RuntimeEffect.makeForShader("""
      uniform float cut;
      half4 main(float2 p) {
        return half4(half3(p.x < cut ? 1.0 : 1.6), 1.0);
      }
    """.trimIndent())
}

/** Opt-in float working plane, observed through the real desktop window presentation path. */
@Composable
internal fun RangeProbeFixture() = WinGlassTheme(dark = true) {
    ProvideGlassDynamicRange(hdrEnabled = true) {
        val state = currentGlassDynamicRange()
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Color(0xff101528))
                    val left = size.width * .21f
                    val right = size.width * .79f
                    RuntimeShaderBuilder(patches).use { builder ->
                        builder.uniform("cut", size.width / 2f)
                        builder.makeShader().use { shader ->
                            Paint().use { paint ->
                                paint.shader = shader
                                drawContext.canvas.skiaCanvas.drawRect(
                                    Rect.makeLTRB(left, size.height * .21f, right, size.height * .69f), paint,
                                )
                            }
                        }
                    }
                }
            },
            overlayContent = {
                GlassSurface(
                    modifier = Modifier.align(Alignment.Center).size(270.dp, 94.dp),
                    material = NavigationGlassMaterial.Clear,
                ) {}
                Box(Modifier.align(Alignment.BottomCenter).padding(25.dp)) {
                    Text("${state.workingPrecision} → ${state.presentation} | gamma sRGB inputs 1.0 / 1.6")
                }
            },
        )
    }
}
