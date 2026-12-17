# 目录 Navigation 页移植

按 Glasmio `c0c1950` 的 `NavigationDemo` 替换此前的通用标签栏示意。正常目录入口用实际滚动列表，保存选中项、紧凑开关与工具栏样式。

- 主栏是 Home / Favorites 与合并的尾项 Search。开启 Compact Tab Bar 后，主栏收成 48dp；当前 Favorites 的心形保留，Search 独立成按钮。沿用源端的 `0.8 / 438.64908 / 0.0001` 弹簧参数。紧凑时可选 Search，点主胶囊展开不会丢选中项。没有新增全局导航重定向。
- Toolbars 选择器有 Default、CompactLargeTitle、LargeTitle、TwoLine、TwoLineLeading 五项，展示源端固定的 Title / Subtitle / More。Default 与 TwoLine 在有副标题时同布局，符合源端分支；More 与源演示一样是无动作的占位按钮。
- 实拍 Linux 浅色 LTR 和深色 RTL 降低透明度：从 Home 进入，点击 Favorites，切紧凑、选 Search、点胶囊展开；实际逐项选择工具栏样式，切到 520×650 后仍保留 Search / TwoLineLeading。测试同时检查页面状态与原始截图中工具栏区域的变化。
- 333 项 JVM 测试、11 项 Python 测试通过。Linux 实拍不校验 Android/Windows 的原生字体、设备触控、合成延迟或 HDR。

浅色 Linux 实拍序列中，主胶囊从约 866px 缩到约 240px 的中途画面，再收至 48px，同时尾项 Search 从主栏移出。这是三个可见状态，不是对目标设备的帧率或动画时延测量。
