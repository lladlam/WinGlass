package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.scaffold.GlasmioAdaptiveNavigationScaffold
import io.github.lladlam.winglass.ui.GlasmioTabItem

internal fun adaptiveScaffoldDemo(args: Array<String>) = application {
    Window(
        title = "WinGlass adaptive scaffold fixture",
        state = rememberWindowState(width = 900.dp, height = 650.dp),
        onCloseRequest = ::exitApplication,
    ) {
        val dark = "--dark" in args
        WinGlassTheme(dark = dark) {
            var selected by remember { mutableStateOf("Library") }
            val items = remember {
                listOf(
                    GlasmioTabItem("Library", "Library", SfSymbol.House),
                    GlasmioTabItem("Search", "Search", SfSymbol.Search),
                    GlasmioTabItem("Favorites", "Favorites", SfSymbol.Heart),
                )
            }
            GlasmioAdaptiveNavigationScaffold(items, selected, onSelected = { selected = it }) { padding ->
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            if (dark) listOf(Color(0xFF182B65), Color(0xFF842F6D), Color(0xFF1B3450))
                            else listOf(Color(0xFFA2BDF4), Color(0xFFF5C0E0), Color(0xFFABC7ED)),
                        ),
                    ).padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(selected, color = LocalGlassColors.current.content, style = IosTypography.largeTitle)
                }
            }
        }
    }
}

internal object AdaptiveScaffoldFixture {
    @JvmStatic fun main(args: Array<String>) { adaptiveScaffoldDemo(args) }
}
