# WinGlass

[Glasmio](https://github.com/NEORUAA/Glasmio) 的 Windows 桌面移植，基于 Kotlin、Compose Multiplatform Desktop、Skia、Navigation 3 和 Miuix 的导航运动模型。玻璃控件直接采样**同一窗口内正在绘制的页面背景**。

## 运行

需要 JDK 21。Windows PowerShell 在仓库根目录执行：

```powershell
.\gradlew.bat :sample:test
.\gradlew.bat :sample:run
```

`sample` 是交互式组件目录，包含「控件」「材质」「消息」「设置」四个页面，支持窗口尺寸自适应、浅色/深色、透明/不透明、折射、背景自适应和玻璃浓度。设置保存在 Windows 用户首选项里。材质页的色带在固定玻璃工具栏后滚动；开启「背景自适应」后，工具栏会根据下方颜色调整涂层。

```powershell
.\gradlew.bat :winglass:test
```

测试覆盖玻璃像素采样、Skia 运行时着色器、主题文字样式、弹簧动画、Sheet 布局和导航手势仲裁。`sample:test` 将完整目录渲染到 `sample/build/reports/winglass-catalog.png`，可以直接打开查看。

## 库 API

`winglass` 是可被其他 Compose Desktop 项目依赖的 JVM 库。公开 API 不再使用 `io.github.neoruaa.glasmio` 包名，导入 `io.github.lladlam.winglass.*` 下对应模块即可。

```kotlin
WinGlassTheme {
    GlassBackdropHost(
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
```

- `sampledContent` 画不透明背景，`overlayContent` 放玻璃。窗口外、其他原生窗口和桌面壁纸不能直接采样；弹窗/Sheet 由 `GlassBackdropHost` 在 Compose 场景内托管。
- `GlassBackdropHost` 也用 `GlasmioBackdropHost` 的名字提供。`GlassSurface` 的 tint、blur、折射强度、浓度由 `GlassAppearance` 和 `NavigationGlassMaterial` 控制。
- 当降低透明度，或控件脱离已采样的宿主时，使用主题不透明表面，仍可通过键盘和读屏操作。

主要入口：

| 模块 | 包 | 内容 |
| --- | --- | --- |
| 主题与文字 | `winglass.core` | `GlasmioTheme`、`GlassAppearance`、`GlassColors`、`GlasmioTextStyles`、安全区与滑动返回排除注册表 |
| 玻璃 | `winglass.glass` | `GlassSurface`、`GlasmioBackdropHost`、`NavigationGlassMaterial`、`GlassDiffusion`、菜单锚点、弹窗/搜索弹簧 |
| 控件与布局 | `winglass.ui` | 按钮、图标按钮、卡片、开关、滑杆、分段控制、文本输入、步进器、列表、分组表、滑动操作、搜索栏、菜单、层叠菜单、Popover、Tooltip、颜色选择器、弹窗、Sheet、消息气泡与回应菜单、可排序列表 |
| 导航 | `winglass.scaffold` | 自适应底栏/顶栏、侧栏、标题搜索、导航回退菜单、过度滚动、下拉刷新、滚动条、Navigation 3 转场与滑动返回 |
| 偏好设置 | `winglass.preference` | 首选项行、整行/仅开关切换、列表选择对话框、可校验文本对话框 |
| 图标 | `winglass.icons` | Material 回退解析、`SfSymbol`、可注入字体与名称解析；可传入宿主合法持有的字体 |
| 演示 | `sample` | 可运行组件目录与三栏/底栏自适应窗口 |

## 与 Android 原版的边界

这是 Windows 桌面实现，不是 Android 应用的打包或安卓模拟层。

- Glasmio 的 Android `RuntimeShader`/`RenderEffect`/HardwareBuffer/AGSL 管线不能直接加载到 Windows。WinGlass 用共享 Skia 背景快照和运行时着色器实现实时模糊、圆角裁切、边缘折射和高光；材质变体保留测量参数，但光学结果**并非原版逐像素一致**（见 [光学对齐实验](OPTICS-PARITY.zh-CN.md)），也不包括原项目的 HDR、原生 mip 图集、完整液态菜单融合和可变字体图标字形。
- 窗口背景采样限于 WinGlass 的 `GlassBackdropHost`。系统级弹出窗口、Android 输入法、系统状态栏、灵动岛/刘海修复和系统返回手势没有 Windows 等价实现；桌面端保留 Esc 关闭、鼠标滚轮、鼠标/触控拖动和本地首选项。
- “全部”指仓库中已有的主要控件类别、主题、交互与导航流程都提供了桌面入口和演示；Android 专用的平台胶水及未移植的逐帧 GPU 素材不等价迁移。外置 Apple 字体、SF Symbols 字形和示例壁纸未复制进库；演示使用 Windows 默认字体与 Material 回退图标，SF 字体名仅作为可选宿主资源解析。
- 自适应和纸面运动参数（滚动、弹性拖拽排序、Sheet 连续停靠、Navigation 3 停留/退出、关闭手势仲裁等）来自上游搬运代码及测试；GPU 图像效果是新实现。

## 来源与许可

基于 [Glasmio `c0c1950`](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)（Apache-2.0），连续圆角几何来自 [Capsule 2.1.3](https://github.com/Kyant0/Capsule)（Apache-2.0）。迁移后的源码头保留来源标注，详见 [NOTICE](NOTICE) 与 [LICENSE](LICENSE)。Glasmio 原仓库保留在 `D:\Glasmio`（本地参照，不属本仓库）。

设备验收：[真机截图与严格像素对照](OPTICS-DEVICE-ACCEPTANCE.zh-CN.md) · [窗口动态范围](OPTICS-HDR.zh-CN.md)。
