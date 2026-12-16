package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.ui.GlasmioSegmentedControl
import io.github.lladlam.winglass.ui.GlasmioSlider
import io.github.lladlam.winglass.ui.GlasmioSwitch
import io.github.lladlam.winglass.ui.GlasmioTabBar
import io.github.lladlam.winglass.ui.GlasmioTabItem
import io.github.lladlam.winglass.icons.SfSymbol
import kotlin.math.roundToInt

internal object ControlMotionFixtureRunner {
    @JvmStatic
    fun main(args: Array<String>) = application {
        val dark = "--dark" in args
        Window(onCloseRequest = ::exitApplication, title = "WinGlass control motion fixture",
            state = rememberWindowState(width = 900.dp, height = 650.dp)) {
            ControlMotionFixture(dark = dark)
        }
    }
}

@Composable
internal fun ControlMotionFixture(dark: Boolean) = WinGlassTheme(dark = dark) {
    var switch by remember { mutableStateOf(false) }
    var slider by remember { mutableFloatStateOf(.25f) }
    var segment by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    val text = if (dark) Color.White else Color(0xff18203b)
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = { Box(Modifier.fillMaxSize().background(if (dark) Color(0xff14233a) else Color(0xffdce6f7))) },
        overlayContent = {
            Box(Modifier.align(Alignment.TopCenter).offset(y = 120.dp).width(360.dp)) {
                GlasmioSwitch(switch, { switch = it; println("Switch selected=$it") })
                Text("Switch $switch", Modifier.offset(x = 80.dp, y = 4.dp), color = text)
                GlasmioSlider(slider, { slider = it; println("Slider preview=${(it * 100).roundToInt()}") },
                    Modifier.offset(y = 72.dp), onValueChangeFinished = { println("Slider commit") })
                Text("Slider ${(slider * 100).roundToInt()}%", Modifier.offset(y = 117.dp), color = text)
                GlasmioSegmentedControl(items = listOf(0 to "甲 A", 1 to "乙 B", 2 to "丙 C"),
                    selected = segment, onSelected = { segment = it; println("Segment selected=$it") },
                    modifier = Modifier.offset(y = 170.dp))
                GlasmioTabBar(
                    listOf(GlasmioTabItem(0, "Home", SfSymbol.House),
                        GlasmioTabItem(1, "Music library", SfSymbol.MusicNote),
                        GlasmioTabItem(2, "Info", SfSymbol.InfoCircle)),
                    tab, { tab = it; println("Tab selected=$it") }, Modifier.offset(y = 242.dp),
                )
            }
        },
    )
}
