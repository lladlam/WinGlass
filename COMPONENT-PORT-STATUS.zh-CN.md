# Glasmio 全 UI 移植闸门

源版本：Glasmio `c0c1950b757e48cba9e44ec153e54452b48d37a3`。最新核验的 GitHub `main` 是 [`e00581e`](https://github.com/lladlam/WinGlass/commit/e00581e7b1080777f80ab81a3091b40c9e95c0fe)，是包含 Sheet 交互及底栏高光、回弹、可选独立折射的阶段提交，并非发布版。

## 本轮代码和可运行入口

另见[可见路线逐页对照](COMPONENT-PORT-ROUTE-AUDIT.zh-CN.md)与[Materials 实窗证据](OPTICS-MATERIALS-CATALOG.zh-CN.md)。

| 范围 | WinGlass 运行入口 | 证据与边界 |
|---|---|---|
| 底栏接触折射 | [底栏实测说明](OPTICS-BOTTOM-CONTACT.zh-CN.md) | 共享接触轮廓、拖动释放、RTL、降低透明度和目录入口已实测；选中镜头已接入独立背板和相邻前景；整组仿射与共用按压高光仍待逐帧复核。 |
| 底栏紧凑／展开 | [紧凑态实测](OPTICS-BOTTOM-COMPACT.zh-CN.md) | 44dp 连续收拢与 0.74 点击交接；真实窄窗详情页展开、暗色 RTL、无透明度及快速反向通过。 |
| 浮动搜索 | [实际入口形变](OPTICS-FLOATING-SEARCH.zh-CN.md) | 同一弹簧从搜索图标的窗口坐标出发；原页面保留；Linux 实测输入、筛选、Esc、取消和打开结果。 |
| 目录进退场 | [实际目录导航](OPTICS-CATALOG-NAVIGATION.zh-CN.md) | 标签独立栈与保存状态；同栈弹簧、短拖取消、长拖提交，搜索结果回到来源页。 |
| 目录标题与滚动 | [固定顶栏与底栏交接](OPTICS-CATALOG-PINNED-HEADER.zh-CN.md) | 真实目录的大／小标题、独立采样的滚动边缘和当前页的底栏驱动。 |
| 共享顶栏与返回交接 | [目录共享顶栏](OPTICS-CATALOG-SHARED-HEADER.zh-CN.md) | 动作留在固定视口，源／目标输入单一归属，复用自适应背板；[紧凑标题随场景变换](OPTICS-CATALOG-SCENE-TITLE.zh-CN.md)，[同键组保留与组级显隐](OPTICS-CATALOG-KEYED-GROUPS.zh-CN.md)；[同组按钮位置弹簧](OPTICS-CATALOG-ACTION-SPRINGS.zh-CN.md)；[组宽与入场保护](OPTICS-CATALOG-ACTION-ENTRY.zh-CN.md)，[退场前景与点击隔离](OPTICS-CATALOG-ACTION-EXIT.zh-CN.md)，[共享玻璃的宽高回弹](OPTICS-CATALOG-CONTOUR-RECOIL.zh-CN.md)；[宽窗同排布局](OPTICS-CATALOG-SHARED-TOP-ROW.zh-CN.md) 已接入，并支持[空间不足时操作归入菜单](OPTICS-CATALOG-TOP-OVERFLOW.zh-CN.md)；极端宽度、原版玻璃对照和跨设备验收仍待做。 |
| 专用音量条 | `:sample:run --args="--volume-fixture"` | 原版 52dp 音量胶囊，拖动立即预览，图标分档、纵向手势让权、RTL、禁用；深浅两色实际操作；不读写操作系统音量 |
| 菜单底图隔离 | [快照与折射回归](OPTICS-MENU-CAPTURE.zh-CN.md) | 已明确提供背板变更信号的场景保留菜单绘制层，默认来源不变。 |
| 自适应玻璃与工具栏组 | [局部亮暗和工具栏合组](OPTICS-ADAPTIVE-APPEARANCE.zh-CN.md) | 单块与组级亮暗联动，菜单接手时继承工具栏材质；Windows 与 Android 的设备同帧仍待对照。 |
| 自适应滑杆／分段 | [真实跨区手势](OPTICS-ADAPTIVE-SEGMENTED.zh-CN.md) | 一套布局和手势平面，Adaptive 实时值及横跨到邻项；普通模式松手才提交。 |
| 文本与图标按钮 | `:sample:run --args="--button-fixture"` | 按压抬升、拖动弯曲、松手弹簧、高光合成；Linux 深浅两色实测按住、拖动、释放、点击、禁用、键盘和长按回调 |
| 开关、普通滑杆、分段和导航标签 | ControlMotionFixtureRunner / 示例 Controls | Linux 深浅两色实测状态变化。保留静止的手势平面、滚动让权、连续位置/宽度弹簧和可抓取的抬起前景；仍需对照 Android 底部层及选中态 portal |
| 工具栏与搜索 | `:sample:run --args="--toolbar-fixture"` | 折叠标题明暗、字号/边缘渐隐、编辑框与取消键阶段展开、动作组距离场；Linux 深浅两色输入、Enter、Esc |
| 固定列表与导航 | `:sample:run --args="--scaffold-fixture"` | Linux 两色滚轮折叠/展开、浮动搜索输入、Enter 提交、Esc；自适应标签/侧栏改用上游帧轨迹，[侧栏沿真实页面边缘延展](OPTICS-SIDEBAR-EDGE-REFLECTION.zh-CN.md)，[内容预览独立图层](OPTICS-SIDEBAR-CONTENT-PREVIEW.zh-CN.md)，[侧栏控件材质与工具行](OPTICS-SIDEBAR-CONTROL-MATERIAL.zh-CN.md)，[目录侧栏筛选与组件分组](OPTICS-CATALOG-SIDEBAR-SEARCH.zh-CN.md)，[顶部标签镜头](OPTICS-ADAPTIVE-TOP-TAB-LENS.zh-CN.md)，[顶部胶囊回弹](OPTICS-ADAPTIVE-TOP-TAB-SHELL.zh-CN.md)；桌面与上游仍需逐帧对照 |
| 菜单锚点与级联手势 | `:sample:run --args="--menu-fixture --cascade"` | Linux 实际鼠标：按住开菜单、划过子项停留 500 ms 展开、移开取消、连续拖入子菜单松手提交；静止松手不误触；Shift+F10 与两级 Escape 验证。真实目录 Menus 新增[面板弹性跟手与回弹](OPTICS-MENU-PANEL.zh-CN.md)，以及[父子菜单原地过渡](OPTICS-CASCADE-REVEAL.zh-CN.md)、[顶部操作区和分组](OPTICS-CASCADE-CONTENT.zh-CN.md)。 Lists 与 Menus 增加[固定顶栏动作绑定](OPTICS-CATALOG-PINNED-ACTIONS.zh-CN.md)。生产 Menus 的[相连工具栏菜单源](OPTICS-TOOLBAR-MENU-SOURCE.zh-CN.md)会一起移走图标及共享材料，独立 Back 不动。转场保留两钮相接的凹口，并由原工具栏折射渐进到菜单材质；原版按压高光交接、Windows 触屏及源端同帧未验证。 |
| 示例目录 | `:sample:run --args="--glasmio-catalog"` | 源路由、容量、搜索条、主题设置、动作页与主要示例内容；默认 900×650 的滚动和实时搜索已在普通及降低透明度模式实测；程序化底图不是 Apple 原始壁纸，字体与部分系统图案不打包；桌面 Draw Metrics 记录实际 Compose 绘制次数与慢帧 CPU 录制用时，不主动请求连续动画帧，不是 GPU 呈现 FPS |
| 消息预览与 Tapback | [消息验收清单](OPTICS-MESSAGE-CONTEXT.zh-CN.md) | 所有权限定在应用内原锚点绘制层；明色 Linux 已验证文图、两类退出与选中后取消；暗色右键、长按、复制也已实测。原生 Tapback 图案未分发。 |
| 文本编辑与放大镜 | [文本编辑验收](OPTICS-TEXT-EDITING.zh-CN.md) | Linux 深浅两色真实鼠标已跑通拖选、带原选区的放大、剪切／复制／粘贴、二级菜单和退出；急反向、闭合期间重新拖选与 245px 窄窗已实测；原版触控与逐帧仍待验。 |
| 面板玻璃到实底 | [档位材质与实测入口](OPTICS-SHEET-DETENT.zh-CN.md) | 源端 0.5 阈值和档位弹簧；中档玻璃、大档实底、降低透明度不采样；列表单元格和次级字形使用面板内背板，Windows／Android 系统导航及 IME 仍需对照。 |
| Liquid Glass 示例里的彩蛋 | `--glasmio-catalog` → Settings → Liquid Glass | 绘制园区、拖到末尾后继续上拉、字母逐步出现、松手回弹、越过 240dp 后揭晓和字母弹跳；独立 Linux 入口已实测。程序画是替代素材，非 Apple 原图。 |
| 可组合背景 | [背景说明](OPTICS-BACKDROPS.zh-CN.md) | 画布、叠层、静态/共享、显式应用窗口快照。实际 Windows 多窗与 Android HWUI 链尚未做等价验收 |

> Spring 参数通过单元测试，只说明数学行为；Linux 输入和 PNG 是桌面软件实测，不能证明 Windows 的显示延迟、HDR、触控姿态或 Android 1:1。

## 仍不能关闭总任务的项目

1. **真机与原始动画**：Windows/Android 的用例矩阵和同帧 HDR/SDR 证据未齐。已实现菜单嵌套停留展开，仍需与上游逐帧对照。跨控件手势、消息原生预览／尾泡光学、对话框与手势交接、精确动态材质仍待完整比对。
2. **原版内容**：样例中涉及 Apple 字库、私有符号、壁纸和图像的素材另受其许可约束。WinGlass 默认不附带这些素材。原始画面逐像素验收需要合法可供 WinGlass 使用的素材，不能把程序图、桌面替代字形当作一致。
3. **平台差异**：Android 切口/系统窗口的修正、IME 交接和 Android 渲染层分离必须用桌面等价策略实现与验证，不能以同名无操作接口计为完成。专用 Windows HDR 后端仍是未上 Windows 设备验收的原生补丁。
4. **宽度与覆盖范围**：[可重跑的静态清单](COMPONENT-PORT-INVENTORY.zh-CN.md) 属于追踪工具，不是完成率。多重载、私有状态机、渲染阶段与内容不能用同名数代替。

全部实机门槛通过前，不把中间检查点当作最终移植完成；只有在明确要求时推送中间检查点。
