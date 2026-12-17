# WinGlass：Sheets 目录真实入口

对照固定的 Glasmio c0c1950b757e48cba9e44ec153e54452b48d37a3：Android sample/MainActivity.kt 的 SheetsDemo，以及 IosSheets.kt、IosToolbars.kt、IosOverlays.kt。本次改的是 **Home → Sheets**，不是另设一个能通过的演示夹具。

- Sheet 使用同一个有状态的惰性列表和工具栏滚动进度；滚动源由 GlasmioSheetScrollSource 提供。居中的 Sheet 工具栏固定在顶部，Close 保留图标语义及交互入口。
- 正文在顶栏和固定 Done 按钮下面滚动。列表顶端使用宿主测得的工具栏内边距；底端预留按钮高度及其上下边距，最后一行不会被挡住。桌面宿主在外层已应用导航／安全区 inset，列表不重复加一次。
- 进入大档位以后，底板保持不透明。仅在允许效果、普通实色底板、列表已经开始经过顶栏时，复用局部渐进模糊，从实色底和当前正文重绘顶部条带。不恢复整张底板捕获，也不把标题、Close 或抓手放进采样；自定义底板仍走原有路径。降低透明度走实色显示，不捕获条带。Done 沿用显眼按钮自身的材质，不称它采样了下面那一行。
- 开关和输入采用保存状态；Action Sheet 使用标题、说明和三条分组动作，点任一动作只关闭目录演示，不会真正分享或复制外部数据。

Linux 证据来自 --glasmio-catalog 的实际 Compose 窗口。qa/run-sheets-route.sh 驱动鼠标、滚轮和 Esc，PNG 是原始截屏；OCR 和 RGB 数据只用作断言，不改变图片。输入使用测试数据 win glass，未读取其他窗口。此处不代表 Windows／Android 硬件像素、触控、HDR、实际刷新率或延迟已验收。

窄窗复现了独立问题：旧版把动画中的可见高度当作 fitContent 的最大测量高度，紧凑外框缩放后再次测量，又把更小的高度存入锚点，最后几乎只剩抓手。拟合高度现在由窗口可用高度约束，测出来的像素高度先除以当前横向缩放，再写回自然锚点。普通拖动档位保持原测量方式。抓手视觉改为源端 60×4 dp，仍保留桌面可点击的命中区域。

QA 环境：Gradle 生成实际仓库的样例 classpath，Xvfb 用软件 Skia 绘制。需 Python Pillow、Tesseract 和 XTest；放开关、滚轮和键盘的脚本在 qa/。深色 RTL 走独立测试配置，把 qa/sheets-rtl-prefs.xml 放到临时 QA_PREFS 目录的 .java/.userPrefs/io/github/lladlam/winglass/pinned-glasmio-demo/prefs.xml 即可复现，不读取个人配置。通过 JAVA_TOOL_OPTIONS=-Dwinglass.qa.traceTopTabOptics=true 记录渲染条带；计数不是帧率。

900×650 浅色 LTR 实窗：上拉抓手时标题 y356→89；随后列表滚到底，Done 始终在 y608，Item 20 位于 y542，可见且不被按钮遮挡。滚动时新增 12 次 850×102 px 条带采样，面板底板快照计数在同一段保持 21；静置 850 ms 没再增加。重新打开保留关闭的 Notifications 和输入。独立 520×650 深色 RTL 降透明条件下，也从 Controls 的实际按钮打开了 Colors，切换 Grid → Spectrum 并用 Esc 关闭。

520×650 深色 RTL 降透明实窗通过开关和输入保留、Close、Done、Esc、拖动展开及滚到底；不产生条带或面板底板采样。Action Sheet 的 Share、Duplicate、Cancel 分别打开再关闭；Duplicate 面板打开时在 520→900→520 之间调整窗口尺寸，动作仍可用。基线和修复后暗色原图均收录。Gradle 通过 334 项 JVM 测试，另有 11 项 Python 检查。
