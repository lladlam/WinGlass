# WinGlass × Glasmio 光学对齐实验

- WinGlass 基线：`219cd894ca531d70eaef08ed3e58e02b1886e94c`。通过授权 GitHub API 取得所有 123 个文件并按返回的 Git blob SHA-1 校验。源码快照不包含私有仓库的原始 Git 历史。
- Glasmio 基线：[`c0c1950`](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)，本地完整 Git 克隆。保留 Apache-2.0 和来源声明。
- 范围：WinGlass 的 Compose Desktop 窗口内采样。不是 ClassIsland Fusion 插件，也不会抓取窗口外或桌面壁纸。

## 已对齐的算法

| Glasmio 上游 | WinGlass 桌面实现 |
| --- | --- |
| `NativeGlassMipPyramid.kt` 的 Compute13Tap | 保留 13 个偏移及权重，逐级二分；在同一个源帧内每级只生成一次，玻璃实例共享 |
| `NavigationGlassFilter.kt` 的 LOD 与光学组合 | 半径转 LOD、相邻级插值、随边缘深度变化的模糊、内折射 → 原坐标填充 → 外折射 |
| `NativeGlassRefraction.kt` | 保留有符号位移及根号曲线，Clear 不混外折射 |
| `NavigationMaterialRenderer.kt` | 普通和 Clear 的亮度、饱和度及暗色压光参数，显式 tint / 自适应颜色沿用 WinGlass 行为 |
| 桌面回退契约 | 缺失背景或降低透明度时仍用不透明表面；原有低层 `GlassSurface` 接口和九点旧路径不变 |

## 不能视为整个项目逐像素一致

现阶段保留桌面圆角光场、抗锯齿和高光；窗口源采样和 mip 中间层是 Skia 8 位 SDR 光栅，而 Android 端还有硬件纹理、色彩空间、HDR、原生图集和单独的窗口捕获策略。后续移植见 [控件光学](OPTICS-CONTROLS.zh-CN.md) 和 [菜单融合](OPTICS-MENU.zh-CN.md)；与 Android 设备的字体、颜色管理和合成细节仍有区别。相同测试图案的折射像素可以对照，不代表真实 Android、Windows 界面跨设备全帧一致。多级模糊避免每个控件重复生成 mip，但会在运动画面上增加共享栅格工作，本版不承诺降低实际显示延迟。

## 重跑

JDK 21。Windows 运行 `.\gradlew.bat :winglass:test :sample:test`，Linux 运行 `./gradlew :winglass:test :sample:test`。样例报告位于 `sample/build/reports/winglass-catalog.png`。光学测试检查 SkSL 编译、奇数尺寸 mip、重复请求帧内缓存、换帧后颜色和 37 个折射像素的标量参考。比较真实 Android / Windows 截图时应在相同物理像素尺寸、确定性背景、固定布局、相同 SDR 色彩空间下采样，分别比较玻璃中心、轮廓、文字及外部背景；不同 DPI 的图不要缩放后冒充像素一致。

附带 `tools/compare_pixels.py`（依赖 Pillow）。例如：
`python tools/compare_pixels.py android.png windows.png --roi 120 180 500 260 --tolerance 1 --heatmap delta.png`。
输出 RGBA 完全一致数、超容差数、最大/平均通道误差；不同尺寸直接报错。画面不经自动对齐、重采样或色彩校正。

## 这次的实测结果

- Linux/JDK 21：WinGlass 库 108 项、样例 1 项全部通过，含新加的 Compose 实时场景测试。
- Skia 端用程序生成的颜色梯度，逐点检验 37 个像素：与 Glasmio 位移公式的参考值各相差不超过 1 个 8 位色阶。这里只验证内折射位移，不是 Android/Windows 原生截图逐像素对齐。
- 附录的同环境 1080×720 实拍样例为**旧 WinGlass / 新 WinGlass**的无头 Skia 渲染（不是 Android 截图）。777,600 个像素中 765,903 个完全一致，11,612 个超出 1 色阶，最大差 8 色阶。
- 没有 Windows 硬件或 Android 真机验证，因此没有端到端延迟和全界面跨平台一致性结论。
