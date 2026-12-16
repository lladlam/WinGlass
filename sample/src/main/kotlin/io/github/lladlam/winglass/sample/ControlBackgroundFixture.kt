package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.glass.GlassControlLens
import io.github.lladlam.winglass.glass.NativeControlLensStyle
import io.github.lladlam.winglass.glass.render.backdrops.rememberCanvasBackdrop
import io.github.lladlam.winglass.ui.glasmioControlBackground

internal object ControlBackgroundFixtureRunner {
    @JvmStatic
    fun main(args: Array<String>) = application {
        Window(onCloseRequest = ::exitApplication, title = "WinGlass control background fixture",
            state = rememberWindowState(width = 900.dp, height = 650.dp)) {
            BackgroundFixture()
        }
    }
}

@Composable
private fun BackgroundFixture() = WinGlassTheme(dark = false) {
    val explicit = rememberCanvasBackdrop(Color(0xffef3092))
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = { Box(Modifier.fillMaxSize().background(Color(0xff2866cc))) },
        overlayContent = {
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.size(180.dp, 84.dp)
                    .glasmioControlBackground(Brush.horizontalGradient(listOf(Color(0xff18af29), Color(0xff8be218)))),
                    contentAlignment = Alignment.Center) {
                    GlassControlLens(NativeControlLensStyle.SwitchThumb, 1f, Modifier.size(55.dp, 43.dp)) {}
                }
                Box(Modifier.size(180.dp, 84.dp).glasmioControlBackground(Color(0xff18af29)),
                    contentAlignment = Alignment.Center) {
                    GlassControlLens(NativeControlLensStyle.SwitchThumb, 1f, Modifier.size(55.dp, 43.dp), explicit) {}
                }
            }
        },
    )
}
