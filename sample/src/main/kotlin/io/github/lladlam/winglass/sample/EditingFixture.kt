package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.LocalGlassColors

@Composable
internal fun EditingFixture(dark: Boolean) {
    WinGlassTheme(dark = dark) {
        val colors = LocalGlassColors.current
        GlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { Column(Modifier.fillMaxSize().background(colors.elevatedBackground)) {} },
            overlayContent = {
                Column(Modifier.fillMaxSize().padding(60.dp)) {
                    Text("Desktop editing", color = colors.content)
                    GlasmioTextEditingDemo()
                    Text("Click here to dismiss", color = colors.content)
                }
            },
        )
    }
}
