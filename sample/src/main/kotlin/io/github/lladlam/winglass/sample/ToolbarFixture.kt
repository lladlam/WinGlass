package io.github.lladlam.winglass.sample

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.GlassBackdropHost
import io.github.lladlam.winglass.WinGlassTheme
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioSearchToolbar
import io.github.lladlam.winglass.ui.GlasmioSheetButton
import io.github.lladlam.winglass.ui.GlasmioTopBar
import io.github.lladlam.winglass.ui.GlasmioTopBarStyle

@Composable internal fun ToolbarFixture(dark: Boolean) = WinGlassTheme(dark = dark) {
    var expanded by remember { mutableStateOf(false) }
    var style by remember { mutableStateOf(GlasmioTopBarStyle.TwoLine) }
    var value by remember { mutableStateOf(TextFieldValue()) }
    var lastSearch by remember { mutableStateOf("") }
    val progress by animateFloatAsState(if (expanded) 1f else 0f, spring(dampingRatio = .8f, stiffness = 380f))
    val colors = LocalGlassColors.current
    GlassBackdropHost(
        Modifier.fillMaxSize(),
        sampledContent = {
            Canvas(Modifier.fillMaxSize()) {
                val palette = if (dark) listOf(Color(0xff263756), Color(0xff493a64), Color(0xff214e51))
                    else listOf(Color(0xffc2d8fa), Color(0xffe1c4ed), Color(0xffafe1d9))
                repeat(12) { i ->
                    val width = size.width / 12
                    drawRect(palette[i % 3], Offset(i * width, 0f), Size(width, size.height))
                }
            }
        },
        overlayContent = {
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)) {
                GlasmioTopBar("玻璃工具栏与过长的标题 / Glass toolbar with a longer title",
                    subtitle = "折叠与搜索 · Collapse and search", style = style, collapseProgress = 1f - progress,
                    navigation = { GlasmioIconButton("chevron.left", "Back", { expanded = false }) },
                    actions = { GlasmioIconButton("ellipsis", "Change toolbar layout", {
                        style = GlasmioTopBarStyle.entries[(style.ordinal + 1) % GlasmioTopBarStyle.entries.size]
                    }) },
                )
                GlasmioSearchToolbar(value, { value = it }, { lastSearch = it },
                    { expanded = false; value = TextFieldValue() }, "关闭搜索", "搜索",
                    modifier = Modifier.fillMaxWidth(),
                    autoFocus = expanded, morphProgress = progress,
                    collapsedContent = { Box(Modifier.align(Alignment.Center)) { Text("点击下方按钮打开搜索", color = colors.content) } },
                )
                GlasmioSheetButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起搜索" else "打开搜索") }
                if (lastSearch.isNotEmpty()) Text("搜索：$lastSearch", color = colors.content)
            }
        },
    )
}
