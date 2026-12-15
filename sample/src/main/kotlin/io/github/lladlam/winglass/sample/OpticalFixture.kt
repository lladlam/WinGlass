package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.glass.GlassControlLens
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.NavigationGlassMaterial

/** A deterministic scene for aligned captures. No photographs, system wallpaper or private data. */
@Composable
internal fun OpticalFixture(dark: Boolean, resting: Boolean) {
    val ink = if (dark) Color(0xFFF3F7FF) else Color(0xFF14253B)
    val body = if (dark) Color(0xFF202738) else Color.White
    val base = if (dark) Color(0xFF17253B) else Color(0xFFDCEAF6)
    val lift = if (resting) 0f else 1f
    val chipInk = if (dark) Color(0xFFF3F7FF) else Color(0xFF152837)
    GlasmioTheme(dark, appearance = GlassAppearance(liquidGlassEnabled = true)) {
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(base)
                    val y0 = 110.dp.toPx()
                    val y1 = 374.dp.toPx()
                    val colors = if (dark) listOf(Color(0xFF4DE0BC), Color(0xFF326BDD), Color(0xFF9067EF),
                        Color(0xFFF869A6), Color(0xFFFDB268), Color(0xFFFCEEA4)) else
                        listOf(Color(0xFF3BB5D5), Color(0xFF4579DC), Color(0xFF785DE3),
                            Color(0xFFEC74A3), Color(0xFFF89A62), Color(0xFFFFD881))
                    drawRect(Brush.horizontalGradient(colors), Offset(0f, y0), Size(size.width, y1-y0))
                    val step = 14.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(Color.White.copy(alpha = .39f), Offset(x, y0), Offset(x, y1), 1.dp.toPx())
                        x += step
                    }
                    var y = y0
                    while (y < y1) {
                        drawLine(Color(0xFF0C1B2C).copy(alpha = .38f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        y += step
                    }
                    val lo = 426.dp.toPx()
                    val hi = 530.dp.toPx()
                    drawRect(Brush.horizontalGradient(colors.reversed()), Offset(0f, lo), Size(size.width, hi-lo))
                    x = 0f
                    while (x < size.width) {
                        drawLine(if ((x / step).toInt() % 2 == 0) Color.White else Color(0xFF17253B),
                            Offset(x, lo), Offset(x, hi), 1.dp.toPx())
                        x += step / 2
                    }
                }
            },
            overlayContent = {
                Text("WinGlass / Optical fixture", Modifier.offset(30.dp, 22.dp), color = ink,
                    fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text("Pinned background • sRGB • " + (if (dark) "Dark" else "Light") +
                    " • " + if (resting) "Rest" else "Lift = 1", Modifier.offset(32.dp, 68.dp),
                    color = ink.copy(alpha = .75f), fontSize = 14.sp)
                GlassSurface(
                    Modifier.offset(60.dp, 151.dp).size(340.dp, 167.dp),
                    material = NavigationGlassMaterial.RegularLarge, cornerRadius = 49.dp,
                ) {
                    Text("Regular", Modifier.align(Alignment.Center).padding(12.dp),
                        color = chipInk, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
                }
                GlassSurface(
                    Modifier.offset(501.dp, 151.dp).size(338.dp, 167.dp),
                    material = NavigationGlassMaterial.Clear, cornerRadius = 69.dp,
                ) {
                    Text("Clear", Modifier.align(Alignment.Center).padding(12.dp),
                        color = Color(0xFF162D3D), fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("Interactive control optics", Modifier.offset(31.dp, 390.dp), color = ink,
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                GlassControlLens(NativeControlLensStyle.SwitchThumb, lift,
                    Modifier.offset(94.dp, 461.dp).size(58.dp, 42.dp), restingColor = body) {}
                GlassControlLens(NativeControlLensStyle.SliderThumb, lift,
                    Modifier.offset(268.dp, 462.dp).size(68.dp, 40.dp), restingColor = body) {}
                GlassControlLens(NativeControlLensStyle.SegmentedIndicator, lift,
                    Modifier.offset(428.dp, 456.dp).size(169.dp, 53.dp),
                    restingColor = body.copy(alpha = .45f)) {
                    Text("A | B", Modifier.align(Alignment.Center), color = ink, fontSize = 17.sp)
                }
                GlassControlLens(NativeControlLensStyle.TabBarIndicator, lift,
                    Modifier.offset(662.dp, 454.dp).size(167.dp, 56.dp),
                    restingColor = body.copy(alpha = .38f)) {
                    Text("●  Tab", Modifier.align(Alignment.Center), color = ink, fontSize = 17.sp)
                }
                for ((i, label) in listOf("Switch", "Slider", "Segment", "Tab").withIndex()) {
                    val x = listOf(95, 278, 478, 723)[i]
                    Text(label, Modifier.offset(x.dp, 541.dp), color = ink, fontSize = 14.sp)
                }
            },
        )
    }
}
