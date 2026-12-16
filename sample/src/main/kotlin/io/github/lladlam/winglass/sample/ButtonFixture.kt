package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioButtonSize
import io.github.lladlam.winglass.ui.GlasmioIconButton

@Composable
internal fun ButtonFixture(dark: Boolean) = GlasmioTheme(dark) {
    var clicks by remember { mutableIntStateOf(0) }
    var event by remember { mutableStateOf("Ready") }
    val ink = if (dark) Color(0xFFF1F5FC) else Color(0xFF172440)
    val palette = if (dark) listOf(Color(0xFF253052), Color(0xFF48407B), Color(0xFF435C81))
        else listOf(Color(0xFFE3F2F9), Color(0xFFD7CBF5), Color(0xFFB9DDE1))
    fun dispatch(action: String) { clicks++; event = action }
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(palette))
                val top = 152.dp.toPx()
                val maxY = size.height - 96.dp.toPx()
                val width = 22.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawRect(ink.copy(alpha = .09f), Offset(x, top), Size(width / 3, (maxY - top).coerceAtLeast(0f)))
                    x += width
                }
                var y = top
                while (y < maxY) {
                    drawLine(ink.copy(alpha = .14f), Offset(0f, y), Offset(size.width, y))
                    y += 16.dp.toPx()
                }
            }
        },
        overlayContent = {
            Text("WinGlass / button dynamics", Modifier.offset(64.dp, 50.dp), color = ink,
                fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Press, drag and release. Tab then Enter to activate. Hold + to test long click.",
                Modifier.offset(65.dp, 99.dp), color = ink, fontSize = 14.sp)
            GlasmioButton({ dispatch("Regular") }, Modifier.offset(72.dp, 206.dp).width(214.dp),
                size = GlasmioButtonSize.Large, nativeNavigationFlex = true) { Text("Regular") }
            GlasmioButton({ dispatch("Prominent") }, Modifier.offset(322.dp, 206.dp).width(214.dp),
                size = GlasmioButtonSize.Large, emphasis = GlassEmphasis.Prominent,
                nativeNavigationFlex = true) { Text("Prominent") }
            GlasmioIconButton("plus", "Add", { dispatch("Icon click") }, Modifier.offset(572.dp, 208.dp),
                onLongClick = { dispatch("Icon long click") }, nativeNavigationFlex = true)
            GlasmioIconButton("heart", "Favorite", { dispatch("Heart") }, Modifier.offset(647.dp, 208.dp),
                emphasis = GlassEmphasis.Prominent, nativeNavigationFlex = true)
            GlasmioButton({ dispatch("Destructive") }, Modifier.offset(72.dp, 315.dp).width(125.dp),
                size = GlasmioButtonSize.Medium, destructive = true) { Text("Delete") }
            GlasmioButton({ dispatch("Unexpected disabled click") }, Modifier.offset(225.dp, 315.dp).width(125.dp),
                size = GlasmioButtonSize.Medium, enabled = false) { Text("Disabled") }
            Text("Action count: $clicks     Last action: $event", Modifier.offset(65.dp, 427.dp), color = ink,
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
    )
}
