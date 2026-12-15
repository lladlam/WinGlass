# WinGlass

WinGlass 是 [Glasmio](https://github.com/NEORUAA/Glasmio) 的 Windows 桌面移植，使用 Kotlin、Compose Desktop 和 Skia。它提供应用窗口内的 Liquid Glass 控件。

## 在 Windows 上运行

需要 JDK 21。在仓库根目录运行：

```powershell
.\gradlew.bat :sample:run
.\gradlew.bat :winglass:test
```

滚动画廊可查看固定工具栏下的实时采样；工具栏可以切换折射、低透明度和浅色/深色主题。

## 在 Compose Desktop 中使用

把 `winglass` 作为 Gradle 项目依赖（本仓库的 `sample` 已配置）。导入 `io.github.lladlam.winglass` 中的组件：

```kotlin
WinGlassTheme {
    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        sampledContent = {
            Box(Modifier.fillMaxSize().background(Color(0xFF8BBEFF)))
        },
        overlayContent = {
            GlassButton(
                onClick = { /* ... */ },
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text("Continue")
            }
        },
    )
}
```

`sampledContent` 用于绘制不透明的页面背景；`overlayContent` 放置需要读取该背景的 `GlassSurface` 或 `GlassButton`。请把两个层放在同一 Compose 窗口和绘制通道中。嵌套玻璃控件共享同一背景源；独立窗口、弹出层和桌面壁纸不在采样范围内。

当前移植了背景分层 API 的设计、基础模糊与边缘折射、文字样式表和文本按钮。背景先栅格化到一个共享的 Skia 缓冲区，玻璃控件再从同一快照采样。Glasmio 的完整控件目录、复杂材质与过渡动画尚未移植，也未验证与原版的逐像素一致性。

## 上游与许可

基于 [Glasmio `c0c1950`](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)。见 [LICENSE](LICENSE) 和 [NOTICE](NOTICE)。
