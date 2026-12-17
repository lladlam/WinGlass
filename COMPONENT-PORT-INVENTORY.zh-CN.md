# Glasmio → WinGlass：组件与动效验收基线

**源端锁定**：Glasmio [`c0c1950`](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)。**桌面端**：WinGlass 当前工作树（非远端分支）。本表做静态源码比对；不代表在 Windows 上运行通过。表中“现状”是并行移植前的验收基线，之后补充入口记在下节，最终以重跑和试验为准。

## 如何重跑

在 WinGlass 根目录，Glasmio 检出通常与它同级；工具读取指定 Git 树（不受 Android 比对夹具未提交改动影响）：

```powershell
python tools/glasmio_inventory.py --glasmio ../Glasmio
python tools/glasmio_inventory.py --glasmio ../Glasmio --format json
```

工具扫描非 private/internal 的顶层 `@Composable fun`（含修饰器与状态/材质辅助手段），保留重载逐条和源行号，并列出带候选动效原语的文件。它是词法检查，不是编译器符号表示；不保证捕获成员、复杂注解/签名、非 composable API、手写帧循环和 shader 内动效。“同名”只表示存在候选，不核验参数、默认值、状态、交互、外观、语义或重载一一对应。

初次扫描：197 项源端声明，131 项有同名候选，66 项无同名候选；动效线索文件源端 65、桌面端 48。**这些不是组件数，也不是移植百分比**。例如同一个桌面 `GlasmioBottomSheet` 候选会被标给四个源端重载。

| 模块 | 源端声明 | 有同名候选 | 无同名候选 |
|---|---:|---:|---:|
| UI | 91 | 78 | 13 |
| Scaffold | 52 | 34 | 18 |
| Preference | 6 | 6 | 0 |
| Glass | 40 | 6 | 34 |
| Core | 3 | 2 | 1 |
| Icons | 5 | 5 | 0 |

## 并行移植后的阶段复查

首次复查已经从 **131 → 150** 个源端声明观察到同名候选（源端总数仍为 197）。Scaffold 的同名候选从 34 → 52（全部候选存在），UI 从 78 → 79；桌面含动效线索文件从 48 → 55。新增的 `GlasmioFloatingSearch.kt`、`GlasmioScaffold.kt`、`IosPinnedListPage.kt`、`SelectionMenus.kt` 可覆盖下表此前标记缺少入口的一部分，**仍须逐重载对照及运行验证**。此时仍见无同名的通用 ContextMenu、Sidebar 子组件、ScrollableTabRow、ToolbarTitle、SheetButton、SearchToolbar 与 grouped list separator 等；这份阶段快照不阻碍后来补齐，应重跑工具判定最新工作树。

最新静态复扫（源版本不变）：197 个源声明中 180 个有同名候选，桌面动效候选文件 73 份。这里仍不能证明重载、行为或像素覆盖；17 个未匹配声明对应 15 个独立名字，主要集中在底栏/菜单/材质的公开低层入口及 Android 平台边界。扩展函数仍可能漏报（例如已有 glasmioMenuAnchor 的状态重载）。后续应按签名和实际用例判定哪些已有等价替代，不靠加空包装追计数。

## 控件族与验收（并行移植前基线）

- **可对照**：桌面有可定位入口，不表示通过。
- **局部/替代**：存在同类实现、不同入口或确知缺少部分源端接口/行为。
- **待补或需证明等价**：找不到独立入口或尚未找到覆盖完整行为的替代。它不等于没有任何相似实现。
- **平台边界**：Android 原样调用不适用；如需体验对齐应设计 Windows 等价策略，不应从验收范围悄悄删除。

| 控件族 | 当前静态判断 | 真机和 Windows 须核对的行为 |
|---|---|---|
| 按钮、图标按钮、卡片 | 可对照 `GlassButton.kt` / `GlassControls.kt` | 按下/松开高光响应，鼠标悬停与触控，禁用、键盘触发、释放于区域外不误触 |
| Switch、Slider、AdaptiveSlider、VolumeSlider、SegmentedControl | 可对照；AdaptiveSlider、Segmented 等源端入口的各重载仍须核对 | Thumb 放大/粘连/释放回弹、点击跳转 vs 拖动、反向/离散范围、键盘步长、音量弹层 |
| TextField、EditableText、magnifier、selection | 局部；文本/放大镜同名，选择宿主已见；未见同名公开 `GlasmioTextSelectionMenu`，需验证替代入口 | 光标与选区拖动、loupe 跟随与收拢、右键与快捷键、剪贴板、IME 组合输入 |
| Stepper、ColorPicker | 可对照 | 连按/长按递增、到界时停住；色盘/滑条拖拽与颜色反馈、键盘可达 |
| Option、Group/ListRow、SwipeActions、Reorder | 局部；主入口齐，源端 `glasmioGroupedListSeparator` 无同名，GroupRow 重载须核对 | 列表滑动跨阈值/撤销、横拖不误触滚动、排序占位/回弹、边缘自动滚动、键盘等价 |
| Menu、ContextMenu、PopUp、CascadingMenu、Popover、Tooltip | 局部；桌面有菜单、层叠菜单、Popover 和 Tooltip；`GlasmioContextMenu` 不等同于消息专用菜单。菜单锚点/portal 是替代接口 | 锚点开合形变、贴边翻转、级联进入/返回、悬停/键盘、外侧点击/Esc、右键与长按、拖动直接选中、同窗背景 |
| Banner/Alert、ModalOverlay、ActionSheet、BottomSheet | 局部；已有弹窗和各类 Sheet 主入口，BottomSheet 四个源重载仅一同名候选；SheetButton 待匹配 | Alert scale/fade 及焦点回归；Sheet 拖拽、停靠点/越界、滚动手势仲裁、连续开合反转 |
| MessageBubble、MessageContextMenu、反应条/Tapback | 局部；气泡与上下文菜单同名，源端反应条为内部函数，不能用公开函数名判断覆盖 | 长按/右键选择、气泡抬起与回位、反应条融合折射与展开/隐藏、独立笑脸自定义入口、同一反应再选移除、发送端/接收端尾巴 |
| SearchBar、FloatingSearch、HeaderSearch/SearchToolbar | 局部；基本搜索栏、HeaderSearch 状态、搜索 transition 存在；独立 FloatingSearch、尾部 Item/搜索按钮、SearchToolbar 缺少同名入口 | 搜索按钮与导航栏/搜索框连续 morph、焦点/键盘输入、取消回位、宽窗口适配 |
| TopBar/BottomToolbar、ToolbarActionGroup、Sidebar、TabBar/NavBar | 局部；主要入口存在；SidebarToolbar/SearchField/MorphSurface/ToggleIcon、ScrollableTabRow、ToolbarTitle、ToolbarActionGroup/Host 待逐项匹配 | tabs 指示器移动/融合分离、[侧栏变形与边缘采样](OPTICS-SIDEBAR-EDGE-REFLECTION.zh-CN.md)、[侧栏内容预览](OPTICS-SIDEBAR-CONTENT-PREVIEW.zh-CN.md)、[侧栏控件材质](OPTICS-SIDEBAR-CONTROL-MATERIAL.zh-CN.md)、[目录侧栏筛选](OPTICS-CATALOG-SIDEBAR-SEARCH.zh-CN.md)、[顶部标签镜头](OPTICS-ADAPTIVE-TOP-TAB-LENS.zh-CN.md)、[顶部胶囊回弹](OPTICS-ADAPTIVE-TOP-TAB-SHELL.zh-CN.md)、[宽窗标签与页面动作同排](OPTICS-CATALOG-SHARED-TOP-ROW.zh-CN.md)、[不足宽度时的操作组折叠](OPTICS-CATALOG-TOP-OVERFLOW.zh-CN.md)、滚动标题、窄→宽切换不闪帧 |
| Scaffold、PinnedPage、ListPage、NavDisplay | 局部；主导航/自适应布局/导航栈已见；通用 Scaffold/ListPage、PinnedListPage/PinnedPage 与独立标题折叠接口待补或证明等价 | 推入/退出、滑返跟手/取消/提交、同栈焦点恢复、固定标题滚动折叠、滚动边缘/列表状态 |
| PullToRefresh、Overscroll、VerticalScrollBar | 可对照 | 滚动余量、下拉阈值、加载 indicator、释放弹回、Scrollbar 拖动和滚轮，低速/快速反向时不中断 |
| Preference Entry / Switch / List / EditText / GroupTitle | 可对照；不是“已验收” | 整行点击 vs 仅开关、选中/取消、编辑校验/错误/焦点/键盘，读屏的状态与提示 |
| Theme / Typography / Icons / Backdrop / Glass | 局部、替代与平台边界并存 | 字重、RTL、主题切换；背景采样、亚像素轮廓/折射/模糊/漫射/光晕、Canvas/弹层/跨窗口范围、HDR 与退化路径分开验收 |

## 动效源代码证据与验收门槛

1. **弹簧和手势**：源端 `DampedDragAnimation`、`HorizontalControlGesture`、`InteractiveHighlight`、`NativeControlLens`。桌面已经有拖拽与光学实现；不要仅比起/终点。用按下→拖动→放手的位移、缩放、亮度序列，验证阈值、触点泄露、自动回弹与中途反转。
2. **液态菜单/交互层**：源端 `LiquidMenuMorphMotion`、`LiquidMenuMorphSurface`、`MenuPanelMotion`、`MenuDragTargets`、`MenuAnchorGesture`、`MessageContextMotion`。桌面候选 `LiquidMenuMorphMotion`、`DesktopLiquidMenu`、`DesktopMenuPortal`、`MessageActions`；源端共享几何、光学场、遮罩及手势必须分开比，不能凭菜单能打开判通过。
3. **模态和编辑**：源端 `IosAlertMotion`、`IosSheetMotion`、`SheetContentOverscroll`、`IosLoupeMotion`；桌面已见同名运动文件以及 Alert、Sheet、Loupe 测试。原语常量/单元测试不替代轨迹；记录 overlay/dimming 与内容位移的相位、打断及反向。
4. **导航、搜索、滚动**：源端 `IosNavigationMotion`、`NavTransitionEasing`、`GlasmioNavHeaderMotion`、`NavigationTabMotion`、`TabSidebarMotion`、`HeaderMotion`、`GlasmioSearchTransition`、`PullToRefreshRebound`。桌面已有其中多份同名文件；标题固定折叠、Search 浮动按钮形变、侧栏变形不是由存在共享 spring 自动证明。逐项记录推入/退回，正反向搜索，标题收拢，下拉取消和刷新结束。
5. **光学/平台**：Android 系统状态栏、系统返回、刘海、IME、AGSL/HardwareBuffer 和部分跨窗口采样不是可直接移植的调用。Windows 等价物可走 Skia 与窗口能力；是否还原视觉与装置行为，要分别验收。用 [设备验收](OPTICS-DEVICE-ACCEPTANCE.zh-CN.md)、[菜单光学](OPTICS-MENU.zh-CN.md) 和 [HDR](OPTICS-HDR.zh-CN.md) 的证据，不以截图估计 Windows 原生 HDR 处理。
6. **完成标准**：为每个公开组件/独立变体提供可打开的示例，录入最小可复现操作、输入方式和预期状态序列；为运动提供起态、触发、60/120Hz 采样、中态、终态、取消、反转和减少动画的断言。Android 与 Windows 的 fixture 应固定背景、主题、窗口大小和缩放；不可执行某端时明确标记“未验证”。先比状态机和几何，再比像素；不以截图动画、同名覆盖、测试文件存在或主观观感代替结果。

### 增量复查：文字选区

以同一 Android 源树重扫：197 项声明中 182 项有同名桌面候选，桌面动效线索仍为 73 文件；这仍然不是 182 个已验收组件。旧表中「未见 GlasmioTextSelectionMenu」已过期：当前公开入口在 `ui/SelectionMenus.kt`，拖选宿主在 `ui/DesktopEditingChrome.kt`，目录有 Text Editing 示例。Mouse 拖选后的菜单、放大镜、剪贴板与键盘弹出是分别验收的行为。

独立缺口：桌面在已有文字选区按 Shift+F10，旧版不能进入扩展编辑命令。现在菜单可在选区旁从键盘打开，上下选择，Enter 执行或进入子菜单，Esc 按层返回。键盘焦点仍在原编辑器、菜单关闭后不拦截原来的按键；关闭后不会复用上一次的高亮索引。此交互是桌面等价入口，不是 Android IME、原生 selection menu 或屏幕阅读器的验收。

### 增量复查：列表侧滑与排序

`IosReorderableGroup.kt` 对 pinned 源比较仅有包名/导入及署名差异；上游样例只为三行排序组，未提供长列表拖动靠边自动滚动行为，不把它当成丢失的移植接口。另定位了真实桌面缺口：列表侧滑先根据 LTR/RTL 计算了物理符号，后又用了会随布局镜像的偏移。旧 RTL 行在向右拖时反向向左，操作区仍按逻辑侧布局，导致操作露出位置不正确。

改用一次物理偏移，按钮组仍按逻辑首尾布局。对齐源端半程揭示、间距和符号/同行文字/外置文字三种操作按钮。闭合时操作不放置，不参与命中；松手只改变展开状态，不执行操作。测试真实 Linux 的首尾和 RTL 变体、取消与鼠标滚轮，不把该结果当作 Android 触点或 Windows 像素对照。桌面没有在行中复制 Android 专用的控制透镜背景注册。
