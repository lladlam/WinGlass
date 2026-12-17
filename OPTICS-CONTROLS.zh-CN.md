# WinGlass / Glasmio 控件光学移植

WinGlass 基线是 [`b86a73d`](https://github.com/lladlam/WinGlass/commit/b86a73d88de703ed40f0551141946a891dfe64d0)，Glasmio 固定至 [`c0c1950`](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)。这是上一阶段 13 点共享 mip、内外折射和材质响应之后的下一份候选补丁。

## 代码对应关系

- `DesktopNativeContour.kt`：移植 `GlassSdf.kt` 的连续轮廓和独立边界法线，按物理左右角传参并覆盖 RTL；移植 `NativeGlassEdges.kt` 的光照、边缘环衰减和背景相关边缘回填。任意自定义路径仍使用 Compose 路径裁切。
- 控件按交换开关、滑块、分段、选项卡四个角色使用对应的量纲和提升进度；点击、键盘及拖曳仍走原 Compose 组件。分段与选项卡接上 Glasmio 原有七带前景函数；按上游规则，开关和滑块不硬加色散。
- 正式样例的材料页和普通按钮也接入语义玻璃；旧的低层 `GlassSurface` 入口仍兼容。
- 默认只取同一窗口的应用背景，不访问桌面，也不拍摄其他窗口。

## 实际窗口、浮起状态与同图比较

JDK 21。在 WinGlass 根目录：

```powershell
.\gradlew.bat :winglass:test :sample:test
.\gradlew.bat :sample:run --args="--optics-fixture"
.\gradlew.bat :sample:run --args="--optics-fixture --dark"
.\gradlew.bat :sample:run --args="--optics-fixture --rest"
```

Linux 使用 `./gradlew`。不带参数运行正常控件目录。`--optics-fixture` 用固定网格、同一色带和相同坐标显示两个材质及四种控件。它也是正常的 Compose 桌面窗口；模式只固定输入数据和光学状态。对比压缩包里的 PNG 使用的是运行中窗口的像素，不是渲染设计稿，也不是 Windows 或 Android 的截图。

测试包括 37 个内折射位置、44 个输入位置 × 3 色带的独立线性光谱参考、RTL 圆角、真实 Compose 场景的换帧/关闭折射/不透明回退和完整目录的渲染。可用 `tools/compare_pixels.py` 在不缩放的情况下比对两个同尺寸的 RGBA 截图。

## 尚未做到原项目的全界面逐像素复刻

- WinGlass 的采样面仍是 Skia 的窗口内 SDR 纹理。没有直接移植 Android 的 HWUI / HDR / HardwareBuffer 管线、控件带内容的独立 portal 纹理、独立外部阴影层。菜单后续进展见 [菜单融合](OPTICS-MENU.zh-CN.md)。
- 可独立验证移来的数学函数，不等于已经拿到 WinGlass Windows 与 Glasmio Android 的同景截图。完整验收还需要两个真实系统上用同一背景、同一物理像素尺寸及相同颜色空间采集参考，分别计算背景、中心、边缘、控件和动作逐帧偏差。也未验证 Windows 显示延迟。

本轮复测：Linux JDK 21 上库 110 项、样例 1 项均通过。四张原始窗口截屏中，固定图案测试为 900×600、正常目录为 900×650。亮色静止／浮起对照的下方控件区域（900×106）有 21,751 个像素相差超过 1 个 8 位色阶；这是**同一 WinGlass 在两种光学状态的变化**，不是对 Android 的差异数。

## 前景合成补充

抬起的分段指示器和标签指示器会将已选文字、图标绘制到独立透明层，经位移后叠到控制玻璃的光学底面，再进入七波段采样。该路径不重复绘制普通标签；静止态、减少透明度、无可用背景，以及开关和滑杆的小滑块保留原路径。像素测试区分不透明字形、半透明表面和透明背景，并逐一编译六种 mip 配置。带字测试见 `--optics-fixture`，静止对照可加 `--rest`。

此实现仍不是 Android 的 HWUI/HardwareBuffer 图集，不代表预合成底色、阴影或 HDR 的逐像素一致。

## Controls 的全宽调节行

固定上游 `IosLists.kt` 中的 `GlasmioListRow(title, adjustment)` 把数值标签与滑杆分成上下两行：标签先落位，滑杆占满左右各 20 dp 内缩后的宽度。WinGlass 原先把 adjustment 交给横向尾部插槽，目录又限为 72%；这使滑杆只占一截，即使数值标签另一侧还有空白。现仅移植专用 adjustment 重载，目录普通滑杆全宽；常规 list row、音量条、独立 Adaptive Slider 的布局与手势代码不变。普通与 Volume Slider 仍由 Controls 样例共享一个值，不写系统音量。
