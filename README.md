# WinGlass

WinGlass 将 [Glasmio](https://github.com/NEORUAA/Glasmio) 的液态玻璃控件与交互移植到以 Windows 为目标的 Compose Desktop。它基于 Kotlin、Compose Multiplatform、Skia、Navigation 3 和 Miuix 的导航运动模型，直接采样**同一窗口里由 Compose 绘制的背景**，实现模糊、边缘折射和高光。它不是系统级桌面滤镜，也不是 Android 模拟层。

[快速启动](#快速启动) · [控件库 API](#控件库-api) · [验证与边界](#验证与边界) · [English](#english)

## 实际运行截图

![Linux 浅色 900×650 实窗：Liquid Glass 园区插图、玻璃搜索栏与浓度控件](docs/screenshots/liquid-glass-linux-light.png)

*Linux（Xvfb / Compose Desktop），900×650 物理像素，浅色、从左到右，未开启“减少透明度”。实际路径：Settings → Liquid Glass。画面为首图淡入与自动滚动复位后的稳态；插图为程序绘制，不是 Apple 原图。*

![Linux 深色 RTL 520×650 实窗：Colors 的 Grid 色板及不透明度滑杆](docs/screenshots/color-picker-linux-dark-rtl.png)

*Linux（Xvfb / Compose Desktop），520×650 物理像素，深色、从右到左（RTL），已开启“减少透明度”。实际路径：Home → Controls → Color Picker → Grid。截图保留原窗口画面，不用于比较折射强度。*

两张图均来自代码提交 `97ddc2e` 的集成版本，是实际窗口截图，不是设计稿或离屏测试图。

## 快速启动

在仓库根目录使用 **JDK 21** 和仓库自带的 Gradle Wrapper。

Windows PowerShell：

```powershell
.\gradlew.bat :sample:run --args="--glasmio-catalog"
```

Linux（本阶段实际验证的桌面平台）：

```bash
./gradlew :sample:run --args="--glasmio-catalog"
```

`--glasmio-catalog` 打开与截图相同的目录。顶层有 Home、Materials、Settings、About 和 Search 入口；Home 里有 Controls、Navigation、Lists、Menus、Sheets、Typography、Text Editing 和 Messages。窄窗会调整导航布局。可在 Settings 调整深色、减少透明度和 RTL；目录使用 JVM 本地首选项保存设置。不带参数运行 `:sample:run` 则打开另一套独立的桌面演示（`DesktopCatalog`）。

## 控件库 API

`:winglass` 是 JVM 库。同一 Gradle 构建中的 Compose Desktop 应用可像 `:sample` 一样添加 `implementation(project(":winglass"))`。公开包名以 `io.github.lladlam.winglass` 开头，不再使用 Android 原版的包名。

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.lladlam.winglass.core.GlasmioTheme
import io.github.lladlam.winglass.glass.GlassSurface
import io.github.lladlam.winglass.glass.GlasmioBackdropHost
import io.github.lladlam.winglass.glass.NavigationGlassMaterial

@Composable
fun WindowContent() {
    GlasmioTheme {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(Modifier.fillMaxSize().background(Color(0xFF8BBEFF)))
            },
            overlayContent = {
                GlassSurface(
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    material = NavigationGlassMaterial.RegularMedium,
                ) {
                    Text("WinGlass", Modifier.padding(20.dp))
                }
            },
        )
    }
}
```

- `sampledContent` 绘制不透明背景，`overlayContent` 放玻璃；弹窗与 Sheet 等也可由宿主在同一 Compose 场景内托管。不能直接采样墙纸、别的应用或另一个原生窗口。
- 现有代码也可继续使用根包的 `GlassBackdropHost` 和 `WinGlassTheme`。玻璃材质的染色、模糊与折射取决于材质和外观配置。开启减少透明度或无法取得宿主背景时，玻璃回退到主题表面，不依赖折射才能看清。
- 其余 API 按 `core`（主题、文字）、`glass`（材质、背景）、`ui`（控件、菜单、Sheet、消息）、`scaffold`（导航、搜索、滚动）、`preference`（偏好）及 `icons`（回退图标、可选宿主字形）分组。入口详见 [组件清单](COMPONENT-PORT-INVENTORY.zh-CN.md)。

## 验证与边界

这一阶段用 Linux 真窗补测了按钮按压与取消、列表分组和重排、颜色选择、菜单、字号、大档 Sheet、文本编辑、About 以及 Liquid Glass 的淡入。修复包括 RTL 版本号顺序、可键盘调用的重排动作、色格可访问名称，以及续输时保留未修改的链接标注。普通浅色与减少透明度模式都取得了实际淡入中间画面；这**不等于**验证帧率或显示延迟。

集成树在 Linux 通过 **370 项 JVM 测试、11 项 Python 测试**。复跑：

```bash
./gradlew :sample:test :winglass:test
python3 -m unittest discover -s tools -p 'test*.py'
```

PowerShell 中使用 `.\gradlew.bat :sample:test :winglass:test`。其中 `:sample:test` 生成的 `sample/build/reports/winglass-catalog.png` 来自 `ImageComposeScene` 的 **离屏渲染**，不是真窗截图；本 README 的实窗原图在 [screenshots](docs/screenshots/)。

- **设备待验：** Windows 实机外观、Android 真机参考、Windows 原生 HDR、输入到显示的实际延迟及系统屏幕阅读器均未完成验收。已测试若干 Linux 键盘与 Java Accessibility 路径，不能代替系统读屏。自定义 Sheet 背板和隔离字色效果只在专项夹具里对照，未作为目录入口验收。
- **不是逐像素替身：** Android 的 `RuntimeShader`、`RenderEffect`、HardwareBuffer 和系统输入/返回机制不能直接移植。桌面通过 Skia 实现窗口内光学；Extended Precision 只增加玻璃中间缓冲精度，不会开启显示 HDR。项目不分发 Apple 的原图、字体或 SF Symbols 字形，示例使用桌面素材、宿主字体与 Material 回退图标。

继续查阅：[实际页面对照](COMPONENT-PORT-ROUTE-AUDIT.zh-CN.md) · [光学对齐实验](OPTICS-PARITY.zh-CN.md) · [真机验收方法](OPTICS-DEVICE-ACCEPTANCE.zh-CN.md) · [窗口动态范围](OPTICS-HDR.zh-CN.md)。

## 来源与许可

基于 [Glasmio `c0c1950`](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)（Apache-2.0）。连续圆角几何来自 [Capsule 2.1.3](https://github.com/Kyant0/Capsule)（Apache-2.0）。移植源码保留来源标注；参见 [NOTICE](NOTICE) 与 [LICENSE](LICENSE)。

## English

WinGlass is a Windows-targeted Compose Desktop port of Glasmio. It samples Compose content in the same window, not the desktop or other apps. With JDK 21, run `./gradlew :sample:run --args="--glasmio-catalog"` (use `.\gradlew.bat` in PowerShell). For local development, depend on the `:winglass` module.

The screenshots show real Linux windows. Native Windows and Android comparisons, HDR output, input-to-display latency and system screen-reader behavior have not been verified. See the [device acceptance guide](OPTICS-DEVICE-ACCEPTANCE.zh-CN.md).
