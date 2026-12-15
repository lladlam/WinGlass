# 玻璃动态范围：工作精度与窗口输出分开

WinGlass 默认仍使用原来的 8 位 SDR 路径。若应用需要在折射、扩散和 mip 降采样的中间状态保留亮于 SDR 白点（RGB > 1）或负通道值，使用：

```kotlin
ProvideGlassDynamicRange(hdrEnabled = true, desiredHeadroom = 0f) {
    val range = currentGlassDynamicRange()
    // range.workingPrecision == GlassWorkingPrecision.ExtendedSrgbF16
    // range.presentation == GlassPresentation.ComposeSdr
    GlassBackdropHost(sampledContent = { /* 应用内背景 */ }, overlayContent = { /* 玻璃 */ })
}
```

- 折射源与共享 mip 链都使用非归一化的 `RGBA_F16`，不是会限制通道范围的 `RGBA_F16NORM`。工作空间仍是光学系数所用的扩展 gamma sRGB。16 位浮点是工作缓冲区格式，不是线性 scRGB 输出色彩空间。
- `desiredHeadroom` 是调用方请求的线性亮度比。Glasmio 的约定是 0 = 自动，非零范围 1～10000；此处保留请求，不对 SDR 输出施加增益。显示器能力、可用亮度和已应用亮度未由宿主探测，故状态为 `null` 而不是猜测结果。
- JVM 测试会读取 Skia 浮点像素，校验 1.6 和 −0.15 在源与各级 mip 中保留，也验证默认 SDR 的截断表现。用 8 位 PNG 无法验证这些值或显示器发光亮度。

## Windows 原生 HDR 还需要的验证

普通 Compose Desktop/Skiko 窗口仍交付 SDR 内容。系统即使开启 HDR，也不代表应用提交了 HDR。在完整宿主中需使用支持高级色彩的交换链，例如采用 FP16 线性 scRGB 的 DXGI 路径，把完整窗口画面从工作空间转换到该输出，并监听窗口跨屏与高级色彩状态变化。仅把某块光栅换成 F16 或查询显示器规格，不算完成。需要 Windows + HDR 显示器实测，确认交换链协商、亮度和切回 SDR 时的行为。

参考：[Glasmio 窗口动态范围策略](https://github.com/NEORUAA/Glasmio/blob/c0c1950b757e48cba9e44ec153e54452b48d37a3/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/GlassDynamicRange.kt)、[Microsoft DirectX 高级色彩文档](https://learn.microsoft.com/en-us/windows/win32/direct3darticles/high-dynamic-range)。

针对本仓库使用的 Skiko 0.156.1，Windows [D3D12 窗口及 DirectComposition 后端](https://github.com/JetBrains/skiko/blob/16bca5bed16bb926b6ae62c0a3fd937a7a159690/skiko/src/awtMain/cpp/windows/directXRenderer.cc#L88-L130) 固定使用 `DXGI_FORMAT_R8G8B8A8_UNORM`；[Skia 目标颜色类型](https://github.com/JetBrains/skiko/blob/16bca5bed16bb926b6ae62c0a3fd937a7a159690/skiko/src/awtMain/kotlin/org/jetbrains/skiko/renderer/Direct3DRenderer.kt#L154-L171) 也固定为 RGBA_8888 / sRGB。不能只改 WinGlass 的一处颜色类型。真正的 Windows 验收需：

1. 带高级色彩的 Windows 显示器，运行同一场景；验证窗口从 SDR 到 HDR 再回 SDR 时，交换链格式和色彩空间同步切换。
2. 检查线性 1.0 和 1.6 的测试色块及折射图层仍保持差别。Windows.Graphics.Capture 使用 RGBA_F16 验证合成数据，实测发光亮度则需校准仪器。
3. 用同尺寸、同缩放、未压缩的 SDR PNG 做普通画面对照，不将此类截图当作 HDR 证据。

`gradlew.bat :sample:run --args="--range-probe"` 启动工作缓冲区探针。原始图案使用 gamma sRGB 通道值 1.0 和 1.6；当前 Compose 支路明确标记 `ComposeSdr`，不能把窗口 PNG 中的结果解释为显示设备 HDR。将来验收真实 scRGB 输出时，应同时记录线性值、交换链状态和 SDR 白电平。
