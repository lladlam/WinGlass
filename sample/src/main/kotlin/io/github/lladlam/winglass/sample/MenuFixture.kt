package io.github.lladlam.winglass.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.GlassButton
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.ui.GlasmioCascadingMenu
import io.github.lladlam.winglass.ui.GlasmioCascadingMenuItem
import io.github.lladlam.winglass.ui.GlasmioMenu
import io.github.lladlam.winglass.ui.GlasmioMenuItem
import io.github.lladlam.winglass.ui.GlasmioMenuSeparator

@Composable
internal fun MenuFixture(dark: Boolean, cascade: Boolean = false, initiallyOpen: Boolean = false) = WinGlassTheme(dark = dark) {
    var open by remember(initiallyOpen) { mutableStateOf(initiallyOpen) }
    var selection by remember { mutableStateOf("菜单") }
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(if (dark) Color(0xff141a2b) else Color(0xffe9ebf3))
                val colors = listOf(Color(0xff719bde), Color(0xff9e76c7), Color(0xffe08f67), Color(0xff79beb5))
                val step = 54.dp.toPx()
                for (i in 0..(size.width / step).toInt()) {
                    drawRect(colors[i % colors.size].copy(alpha = if (dark) .66f else 1f),
                        Offset(i * step, 0f), Size(step * .64f, size.height))
                }
                for (i in 0..(size.height / step).toInt()) {
                    drawLine(if (dark) Color(0xff36435b) else Color(0xfffaf7ee),
                        Offset(0f, i * step), Offset(size.width, i * step), strokeWidth = 3.dp.toPx())
                }
            }
        },
        overlayContent = {
            Box(Modifier.align(Alignment.TopCenter).offset(y = 144.dp)) {
                if (cascade) {
                    GlasmioCascadingMenu(open, { open = it }, listOf(
                        GlasmioCascadingMenuItem("选项", children = listOf(
                            GlasmioCascadingMenuItem("复制", onClick = { selection = "已复制" }),
                        )),
                        GlasmioCascadingMenuItem("删除", destructive = true, onClick = { selection = "删除" }),
                    )) {
                        GlassButton({ open = !open }, Modifier.size(130.dp, 44.dp)) { Text(selection) }
                    }
                } else GlasmioMenu(open, { open = it }, itemCount = 4, forceBelowAnchor = true,
                    centerHorizontally = true,
                    anchor = { GlassButton({ open = !open }, Modifier.size(130.dp, 44.dp)) {
                        Text(selection)
                    } },
                ) { _, close ->
                    GlasmioMenuItem("关于", { selection = "关于"; close() }, systemName = "info.circle")
                    GlasmioMenuItem("复制", { selection = "复制"; close() }, systemName = "doc.on.doc")
                    GlasmioMenuSeparator()
                    GlasmioMenuItem("删除", { selection = "删除"; close() }, systemName = "trash", destructive = true)
                }
            }
        },
    )
}
