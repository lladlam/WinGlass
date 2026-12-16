# 桌面背景采样来源

对照 [Glasmio c0c1950 背景来源](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3/glasmio-glass/src/main/java/io/github/neoruaa/glasmio/glass/render/backdrops)。WinGlass 的同窗 `GlassBackdropHost` 仍直接重用共享光栅和多级采样。额外的来源用于 `GlassSurface`、小控件与 `GlasmioBackdropProvider`：

- `rememberCanvasBackdrop` 接受本地颜色或 Compose Canvas 绘图；`rememberCombinedBackdrop` 按传入顺序叠合，正确释放观察。
- `rememberLayerBackdrop`/静态形式、`Modifier.layerBackdrop`、`conditionalLayerBackdrop` 与 `glassBackdropSource` 可显式记录应用自己的一棵 Compose 子树。可限制采集高度、允许记录一次同时可见重放。采样面和 mip 可依桌面工作精度走 SDR 或 F16。
- `rememberRasterizedBackdrop` 重用四分之一分辨率源；`rememberSharedGlassBackdrop` 重用二分之一分辨率源，底层按合成顺序绘制。只对采样降低分辨率，不降低界面文字和轮廓。
- `rememberCrossWindowBackdrop` 只在显式包装的、应用自己提供的快照上做屏幕坐标换算。默认 layer 不能读另一窗口，脱离和不可换算坐标停止采样。**从不调用系统截屏、桌面采集或其它进程窗口采集**。`rememberStationaryBackdrop` 使用调用方提供的未动画坐标作为采样锚，非 Android 的私有硬件矩阵反演层。
- `rememberSidebarBackgroundExtensionBackdrop` 在相邻侧边绘制有限反射区域，保留底图。桌面仍未逐像素复刻 Android HWUI 的位置相关模糊、硬件分帧缓存、完整 deferred detached 合成、RenderThread 光照及动态背景采集。分窗口实机渲染仍需 Windows 验证；两个伪坐标根的测试只说明明确启用后能读取已提供的应用源。

自定义来源进入通用材质与控件镜片，尚未接入菜单融合与共享工具栏的专用高速管线（这些仍走现有同窗宿主）。不要在刚被记录的采样子树中再对同一个 source 做折射；应把玻璃放在独立层。同一 `LayerBackdrop` 建议只绑定一个源节点。主动标记不采集时丢弃该节点的缓存，不读旧图。
