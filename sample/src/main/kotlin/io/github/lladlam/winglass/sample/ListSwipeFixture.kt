package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.ui.GlasmioListSwipeAction
import io.github.lladlam.winglass.ui.GlasmioListSwipeActions
import io.github.lladlam.winglass.ui.GlasmioSwipeActionStyle

@Composable
internal fun ListSwipeFixture(dark: Boolean, rtl: Boolean, leading: Boolean) {
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        WinGlassTheme(dark = dark) {
            var revealed by remember { mutableStateOf(false) }
            var count by remember { mutableIntStateOf(0) }
            val scroll = rememberScrollState()
            val colors = LocalGlassColors.current
            LaunchedEffect(revealed, count, scroll.value) {
                println("SWIPE_FIXTURE $revealed $count ${scroll.value}")
            }
            Column(Modifier.fillMaxSize().background(colors.elevatedBackground).verticalScroll(scroll).padding(60.dp)) {
                Text("Swipe action styles", color = colors.content)
                Spacer(Modifier.height(42.dp))
                GlasmioListSwipeActions(revealed, { revealed = it }, actionsAtStart = leading, actions = {
                    GlasmioListSwipeAction("circle.dashed", { count++; revealed = false }, Color(0xff1574ed),
                        contentDescription = "Blue action")
                    GlasmioListSwipeAction("circle.dashed", { count++; revealed = false }, Color(0xff17ad5b),
                        label = "Pin", style = GlasmioSwipeActionStyle.SymbolAndLabel)
                    GlasmioListSwipeAction("circle.dashed", { count++; revealed = false }, Color(0xffd94032),
                        label = "Remove")
                }) {
                    Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(18.dp).background(Color(0xffed21be)))
                    }
                }
                Spacer(Modifier.height(780.dp))
                Text("End of list", color = colors.content)
            }
        }
    }
}
