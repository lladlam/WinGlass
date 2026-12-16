package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.ui.GlasmioVolumeSlider
import kotlin.math.roundToInt

@Composable
internal fun VolumeFixture(dark: Boolean) = WinGlassTheme(dark = dark) {
    var leftToRight by remember { mutableFloatStateOf(.25f) }
    var rightToLeft by remember { mutableFloatStateOf(.60f) }
    var commits by remember { mutableIntStateOf(0) }
    val text = if (dark) Color.White else Color(0xff172137)
    Column(
        Modifier.fillMaxSize().background(if (dark) Color(0xff14233a) else Color(0xffdce6f7)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.width(360.dp).padding(top = 112.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("音量  /  Volume", color = text)
            GlasmioVolumeSlider(leftToRight, { leftToRight = it }, Modifier.fillMaxWidth()
                .semantics { contentDescription = "左到右音量" }, onValueChangeFinished = { commits++; println("VolumeFixture commit=$commits") })
            Text("LTR ${(leftToRight * 100).roundToInt()}%  /  完成 $commits", color = text)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                GlasmioVolumeSlider(rightToLeft, { rightToLeft = it }, Modifier.fillMaxWidth()
                    .semantics { contentDescription = "右到左音量" }, onValueChangeFinished = { commits++; println("VolumeFixture commit=$commits") })
            }
            Text("RTL ${(rightToLeft * 100).roundToInt()}%", color = text)
            GlasmioVolumeSlider(.45f, {}, Modifier.fillMaxWidth()
                .semantics { contentDescription = "停用音量" }, enabled = false)
        }
    }
}

internal object VolumeFixtureRunner {
    @JvmStatic
    fun main(args: Array<String>) = androidx.compose.ui.window.application {
        androidx.compose.ui.window.Window(
            onCloseRequest = ::exitApplication,
            title = "WinGlass volume fixture",
            state = androidx.compose.ui.window.rememberWindowState(width = 900.dp, height = 650.dp),
        ) {
            VolumeFixture("--dark" in args)
        }
    }
}
