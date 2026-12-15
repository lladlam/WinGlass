package io.github.lladlam.winglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.core.GlassAppearance
import io.github.lladlam.winglass.core.IosTypography
import io.github.lladlam.winglass.core.LocalGlassColors
import io.github.lladlam.winglass.glass.GlassEmphasis
import io.github.lladlam.winglass.icons.SfIcon
import io.github.lladlam.winglass.icons.SfSymbol
import io.github.lladlam.winglass.preference.GlasmioEditTextPreference
import io.github.lladlam.winglass.preference.GlasmioListPreference
import io.github.lladlam.winglass.preference.GlasmioSwitchPreference
import io.github.lladlam.winglass.scaffold.GlasmioAdaptiveNavigationScaffold
import io.github.lladlam.winglass.scaffold.GlasmioOverscrollHost
import io.github.lladlam.winglass.scaffold.navigation.GlasmioNavDisplay
import io.github.lladlam.winglass.scaffold.navigation.GlasmioNavHeaderMotion
import io.github.lladlam.winglass.ui.GlasmioAlertButtonRole
import io.github.lladlam.winglass.ui.GlasmioAlertButtonSpec
import io.github.lladlam.winglass.ui.GlasmioAlertDialog
import io.github.lladlam.winglass.ui.GlasmioBottomSheet
import io.github.lladlam.winglass.ui.GlasmioButton
import io.github.lladlam.winglass.ui.GlasmioCascadingMenu
import io.github.lladlam.winglass.ui.GlasmioCascadingMenuItem
import io.github.lladlam.winglass.ui.GlasmioColorPicker
import io.github.lladlam.winglass.ui.GlasmioGroupedList
import io.github.lladlam.winglass.ui.GlasmioIconButton
import io.github.lladlam.winglass.ui.GlasmioListRow
import io.github.lladlam.winglass.ui.GlasmioListSwipeAction
import io.github.lladlam.winglass.ui.GlasmioListSwipeActions
import io.github.lladlam.winglass.ui.GlasmioMessageBubble
import io.github.lladlam.winglass.ui.GlasmioMessageContextMenu
import io.github.lladlam.winglass.ui.GlasmioMessageReaction
import io.github.lladlam.winglass.ui.GlasmioPopover
import io.github.lladlam.winglass.ui.GlasmioReorderableGroup
import io.github.lladlam.winglass.ui.GlasmioSearchBar
import io.github.lladlam.winglass.ui.GlasmioSegmentedControl
import io.github.lladlam.winglass.ui.GlasmioSlider
import io.github.lladlam.winglass.ui.GlasmioStepper
import io.github.lladlam.winglass.ui.GlasmioSwitch
import io.github.lladlam.winglass.ui.GlasmioTabItem
import io.github.lladlam.winglass.ui.GlasmioTextField
import io.github.lladlam.winglass.ui.GlasmioTextSelectionHost
import io.github.lladlam.winglass.ui.GlasmioTooltip
import java.util.prefs.Preferences

private enum class Page(val title: String, val icon: SfSymbol) {
    Controls("控件", SfSymbol.Layers),
    Glass("材质", SfSymbol.Sparkles),
    Messages("消息", SfSymbol.Heart),
    Settings("设置", SfSymbol.Settings),
}

@Composable
internal fun DesktopCatalog() {
    val settings = remember { Preferences.userRoot().node("io/github/lladlam/winglass/sample") }
    var page by remember { mutableStateOf(Page.Controls) }
    var dark by remember { mutableStateOf(settings.getBoolean("dark", false)) }
    var opaque by remember { mutableStateOf(settings.getBoolean("opaque", false)) }
    var refract by remember { mutableStateOf(settings.getBoolean("refract", true)) }
    var adaptive by remember { mutableStateOf(settings.getBoolean("adaptive", false)) }
    var diffusion by remember { mutableStateOf(settings.getFloat("diffusion", .5f)) }
    var displayName by remember { mutableStateOf(settings.get("displayName", "WinGlass")) }

    GlasmioTheme(
        dark, appearance = GlassAppearance(
            liquidGlassEnabled = refract, reduceTransparency = opaque,
            adaptiveColorScheme = adaptive, glassDiffusion = diffusion,
        ),
    ) {
        GlasmioAdaptiveNavigationScaffold(
            items = Page.entries.map { GlasmioTabItem(it, it.title, it.icon) },
            selected = page,
            onSelected = { page = it },
        ) { padding ->
            when (page) {
                Page.Controls -> ControlsPage(padding)
                Page.Glass -> Box(Modifier.fillMaxSize().padding(padding)) { MaterialGallery() }
                Page.Messages -> CatalogPage(padding, "消息") { MessagesPage() }
                Page.Settings -> CatalogPage(padding, "设置") {
                    GlasmioGroupedList {
                        GlasmioSwitchPreference(
                            title = { Text("深色主题") }, checked = dark, showTopSeparator = false,
                            onCheckedChange = { dark = it; settings.putBoolean("dark", it) },
                        )
                        GlasmioSwitchPreference(
                            title = { Text("降低透明度") }, checked = opaque,
                            onCheckedChange = { opaque = it; settings.putBoolean("opaque", it) },
                        )
                        GlasmioSwitchPreference(
                            title = { Text("折射") }, checked = refract,
                            onCheckedChange = { refract = it; settings.putBoolean("refract", it) },
                        )
                        GlasmioSwitchPreference(
                            title = { Text("背景自适应") }, checked = adaptive,
                            onCheckedChange = { adaptive = it; settings.putBoolean("adaptive", it) },
                        )
                        GlasmioListPreference(
                            title = { Text("玻璃浓度") },
                            selectedValue = diffusion, values = listOf(0f, .5f, 1f),
                            valueText = { "${(it * 100).toInt()}%" },
                            onValueSelected = { diffusion = it; settings.putFloat("diffusion", it) },
                        )
                        GlasmioEditTextPreference(
                            title = { Text("显示名称") }, value = displayName,
                            onValueChange = { displayName = it; settings.put("displayName", it) },
                            isInputValid = { it.isNotBlank() && it.length <= 40 },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogPage(padding: PaddingValues, title: String, content: @Composable ColumnScope.() -> Unit) {
    GlasmioOverscrollHost(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 780.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            Text(title, style = IosTypography.largeTitle)
            content()
        }
    }
}

@Composable
private fun ControlsPage(padding: PaddingValues) {
    val stack = remember { mutableStateListOf("控件") }
    val motion = remember { GlasmioNavHeaderMotion("控件") }
    GlasmioNavDisplay(
        backStack = stack, motion = motion, modifier = Modifier.fillMaxSize(),
        onBack = { if (stack.size > 1) stack.removeLast() },
    ) { key ->
        NavEntry(key) {
            CatalogPage(padding, key) {
                if (key == "控件") {
                    GlasmioButton({ stack.add("导航详情") }, emphasis = GlassEmphasis.Prominent) { Text("打开导航详情") }
                    ControlSamples()
                } else {
                    Text("从左边缘向右拖动，或点击下方按钮返回。")
                    GlasmioButton({ stack.removeLast() }) { Text("返回") }
                }
            }
        }
    }
}

@Composable
private fun ControlSamples() {
    var enabled by remember { mutableStateOf(true) }
    var volume by remember { mutableStateOf(.42f) }
    var count by remember { mutableStateOf(1) }
    var option by remember { mutableStateOf("A") }
    var query by remember { mutableStateOf(TextFieldValue()) }
    var searchActive by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("试试中文输入法") }
    var modal by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var swatch by remember { mutableStateOf(Color(0xFF3578EB)) }
    var rows by remember { mutableStateOf(listOf("甲", "乙", "丙")) }
    var revealed by remember { mutableStateOf(false) }

    GlasmioSearchBar(
        query, { query = it }, searchActive, { searchActive = it },
        onClose = { searchActive = false; query = TextFieldValue() }, "搜索", "关闭搜索",
    )
    GlasmioGroupedList {
        GlasmioListRow("开关", trailing = { GlasmioSwitch(enabled, { enabled = it }) }, showTopSeparator = false)
        GlasmioListRow("步进器", detail = count.toString(), trailing = { GlasmioStepper(count, { count = it }, range = 0..20) })
        GlasmioTextField(input, { input = it }, placeholder = "输入文字")
    }
    GlasmioSlider(volume, { volume = it }, enabled = enabled)
    GlasmioSegmentedControl(listOf("A", "B", "C"), option, { option = it }) { Text(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlasmioButton({ modal = "alert" }) { Text("警告") }
        GlasmioButton({ modal = "sheet" }) { Text("弹出面板") }
        GlasmioButton({ modal = "color" }) { Text("颜色", color = swatch) }
        GlasmioCascadingMenu(
            menu, { menu = it },
            items = listOf(
                GlasmioCascadingMenuItem("设置", children = listOf(
                    GlasmioCascadingMenuItem("切换开关", onClick = { enabled = !enabled }),
                    GlasmioCascadingMenuItem("回到 A", onClick = { option = "A" }),
                )),
            ),
            anchor = { GlasmioButton({ menu = true }) { Text("菜单") } },
        )
    }
    GlasmioPopover(
        visible = modal == "popover", onDismissRequest = { modal = "" },
        anchor = { GlasmioButton({ modal = "popover" }) { Text("气泡") } },
    ) { Text("窗口边缘会限制气泡的位置。", Modifier.padding(12.dp)) }
    GlasmioTooltip("指针悬停提示") {
        GlasmioIconButton("info.circle", "说明", { modal = "alert" })
    }
    GlasmioReorderableGroup(
        rows, { rows = it }, "拖动排序", "上移", "下移",
    ) { row -> Text(row, Modifier.weight(1f)) }
    GlasmioListSwipeActions(
        revealed, { revealed = it },
        actions = { GlasmioListSwipeAction("trash", { revealed = false }, Color(0xFFD93936), label = "收起") },
    ) { GlasmioListRow("向左拖动以显示动作", showTopSeparator = false) }
    GlasmioAlertDialog(
        onDismissRequest = { modal = "" }, title = "WinGlass",
        message = "这个对话框采样窗口内的实时背景。", visible = modal == "alert",
        buttons = listOf(
            GlasmioAlertButtonSpec("取消", { modal = "" }, GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("确定", { modal = "" }),
        ),
    )
    GlasmioBottomSheet(
        onDismissRequest = { modal = "" }, skipPartiallyExpanded = false,
        visible = modal == "sheet", title = "可拖动面板",
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("拖动顶部手柄可切换停靠高度。")
            GlasmioButton({ modal = "" }) { Text("关闭") }
        }
    }
    GlasmioColorPicker(modal == "color", swatch, { swatch = it }, { modal = "" }, title = "颜色")
}

@Composable
private fun MessagesPage() {
    var active by remember { mutableStateOf(false) }
    var reaction by remember { mutableStateOf<String?>(null) }
    var removed by remember { mutableStateOf(false) }
    GlasmioTextSelectionHost { Text("文字可直接用鼠标选中，再用 Ctrl+C 复制。") }
    GlasmioMessageBubble(outgoing = false) { Text("欢迎体验 Windows 版。") }
    if (!removed) {
        GlasmioMessageContextMenu(
            outgoing = true, expanded = active, onExpandedChange = { active = it },
            actions = listOf(GlasmioCascadingMenuItem("删除", "trash", destructive = true, onClick = { removed = true })),
            reactions = listOf(
                GlasmioMessageReaction("heart", "爱心", "❤️"),
                GlasmioMessageReaction("thumb", "赞", "👍"),
                GlasmioMessageReaction("laugh", "笑", "😄"),
            ),
            selectedReaction = reaction, onReaction = { reaction = if (reaction == it.id) null else it.id },
        ) { open ->
            GlasmioMessageBubble(outgoing = true, modifier = Modifier.combinedClickable(onClick = open, onLongClick = open)) {
                Text("点击或长按这条消息")
                reaction?.let { Text("回应：$it") }
            }
        }
    }
}
