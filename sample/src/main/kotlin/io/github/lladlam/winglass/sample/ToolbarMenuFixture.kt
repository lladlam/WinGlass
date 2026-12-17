// SPDX-License-Identifier: Apache-2.0
package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.glass.glasmioMenuAnchor
import io.github.lladlam.winglass.glass.rememberGlasmioMenuAnchorState
import io.github.lladlam.winglass.scaffold.GlasmioToolbarActionStyle
import io.github.lladlam.winglass.ui.*

@Composable
internal fun ToolbarMenuFixture(
    dark: Boolean, rtl: Boolean, reduced: Boolean, separated: Boolean, stripes: Boolean = false,
) {
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        GlasmioTheme(isDark = dark, appearance = GlassAppearance(reduceTransparency = reduced)) {
            GlasmioBackdropHost(Modifier.fillMaxSize(), sampledContent = {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(if (dark) Color(0xff242039) else Color(0xffe6ebf4))
                    if (stripes) {
                        val i = 22.dp.toPx()
                        for (c in 0..(size.width / i).toInt()) {
                            drawRect(
                                if (dark) Color(0xff8c7896) else Color(0xff385977),
                                Offset(c * i, 0f), Size(i * .36f, size.height),
                            )
                        }
                    }
                }
            }) {
                var expanded by remember { mutableStateOf(false) }
                var result by remember { mutableStateOf("Ready") }
                val anchor = rememberGlasmioMenuAnchorState()
                Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.spacedBy(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    GlasmioToolbarActionGroup(style = if (separated) GlasmioToolbarActionStyle.Separated else GlasmioToolbarActionStyle.Merged) {
                        GlasmioIconButton(onClick = { result = "Sibling clicked" }) {
                            Box(Modifier.size(13.dp, 19.dp).background(Color(0xFF00F010)))
                        }
                        GlasmioMenu(expanded, { expanded = it }, itemCount = 3, menuAnchorState = anchor, anchor = {
                            GlasmioIconButton(onClick = { expanded = true },
                                modifier = Modifier.glasmioMenuAnchor(anchor)
                                    .glasmioMenuGesture(onOpenMenu = { expanded = true }, mouseLongPress = true)) {
                                Box(Modifier.size(13.dp, 19.dp).background(Color(0xFFFF0670)))
                            }
                        }) { backdrop, close ->
                            GlasmioMenuItem("Favorite", { result = "Selected Favorite"; close() }, backdrop = backdrop)
                            GlasmioMenuItem("Duplicate", { result = "Selected Duplicate"; close() }, backdrop = backdrop)
                            GlasmioMenuItem("Delete", { result = "Selected Delete"; close() }, backdrop = backdrop)
                        }
                    }
                    Text(result)
                }
            }
        }
    }
}
