package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors

/** Deterministic public demo, not an Android reference image or a GPU timing probe. */
@Composable
internal fun MessageFixture(dark: Boolean, rtl: Boolean) = GlasmioTheme(isDark = dark) {
    val colors = LocalGlassColors.current
    val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        GlassBackdropHost(Modifier.fillMaxSize(), sampledContent = {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(
                    if (dark) listOf(Color(0xff191f38), Color(0xff292043), Color(0xff1b3741))
                    else listOf(Color(0xffe0e9fa), Color(0xfff6e3ef), Color(0xffe2f3e7)),
                ))
                var x = 0f
                while (x < size.width) {
                    drawLine(colors.secondaryContent.copy(alpha = .13f), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    x += 28.dp.toPx()
                }
            }
        }, overlayContent = {
            Column(Modifier.fillMaxSize()) {
                Text("Messages", Modifier.padding(start = 22.dp, top = 24.dp, bottom = 8.dp),
                    style = IosTypography.largeTitle, color = colors.content)
                GlasmioMessageBubblesDemo(Modifier.weight(1f), testArtwork = true)
            }
        })
    }
}
