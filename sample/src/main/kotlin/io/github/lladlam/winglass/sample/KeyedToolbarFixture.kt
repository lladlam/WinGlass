package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.ui.*

@Composable
internal fun ToolbarContourFixture(rtl: Boolean, reduced: Boolean) =
    GlasmioTheme(isDark = false, appearance = GlassAppearance(reduceTransparency = reduced)) {
        var phase by remember { mutableStateOf(false) }
        var presses by remember { mutableIntStateOf(0) }
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            GlasmioBackdropHost(
                Modifier.fillMaxSize(),
                sampledContent = { Box(Modifier.fillMaxSize().background(Color(0xff96b7c4))) },
                overlayContent = {
                    GlasmioToolbarActionHost(Modifier.align(Alignment.TopStart).padding(70.dp, 74.dp)) {
                        GlasmioRetainedToolbarActions(listOf(
                            GlasmioToolbarSlot("press", visualKey = phase) {
                                GlasmioButton({ presses++ }) {
                                    Box(Modifier.size(18.dp).background(Color(0xffec270b)))
                                    Text("Steady")
                                }
                            },
                        ))
                    }
                    GlasmioButton({ phase = !phase }, Modifier.align(Alignment.TopStart).padding(70.dp, 160.dp)) {
                        Text("Pulse")
                    }
                    Text("Presses: $presses", Modifier.align(Alignment.TopStart).padding(70.dp, 225.dp))
                },
            )
        }
    }

@Composable
internal fun KeyedToolbarFixture(rtl: Boolean) = GlasmioTheme(isDark = false, appearance = GlassAppearance(reduceTransparency = true)) {
    var expanded by remember { mutableStateOf(false) }
    var marked by remember { mutableIntStateOf(0) }
    var insertedMarked by remember { mutableIntStateOf(0) }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        GlasmioBackdropHost(
            Modifier.fillMaxSize(),
            sampledContent = { Box(Modifier.fillMaxSize().background(Color(0xfff0f0f5))) },
            overlayContent = {
                GlasmioToolbarActionHost(Modifier.align(Alignment.TopStart).padding(70.dp, 74.dp)) {
                    val toggle = GlasmioToolbarSlot("toggle") {
                        GlasmioButton({ expanded = !expanded }) { Text("Toggle") }
                    }
                    val retained = GlasmioToolbarSlot("retained") {
                        GlasmioButton({ marked++ }) {
                            Box(Modifier.size(18.dp).background(Color(0xffec270b)))
                            Text("Retained")
                        }
                    }
                    val inserted = GlasmioToolbarSlot("inserted") {
                        GlasmioButton({ insertedMarked++ }) {
                            Box(Modifier.size(18.dp).background(Color(0xff0a9d40)))
                            Text("Inserted wide")
                        }
                    }
                    GlasmioRetainedToolbarActions(if (expanded) listOf(toggle, inserted, retained) else listOf(toggle, retained))
                }
                Column(Modifier.align(Alignment.TopStart).padding(75.dp, 154.dp)) {
                    Text("Presses: $marked")
                    Text("Inserted presses: $insertedMarked")
                }
            },
        )
    }
}
