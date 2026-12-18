# 桌面按钮：按压、拖拽与回弹

以 [Glasmio c0c1950 的 GlassButtons](https://github.com/NEORUAA/Glasmio/blob/c0c1950b757e48cba9e44ec153e54452b48d37a3/glasmio-ui/src/main/java/io/github/neoruaa/glasmio/ui/GlassButtons.kt)、GlassSurface 和 InteractiveHighlight 为参考。普通文字、强调、危险/禁用、图标和自定义图标内容共用同一个桌面输入与光学表面。

- 参考尺寸 28 / 34 / 50 dp，水平内距 10 / 12 / 20 dp；主题尺寸走 16 dp 内距。按压抬起量由长边与短边共同决定。普通弹簧与导航 Flex 各按参考系数，独立驱动玻璃弹性、暖亮层、光斑消散和光斑位置。拖拽位移为 tanh，拉伸按 X/Y 分量分开计算，不变更布局占位。
- 光斑用上游压光矩阵和高斯径向核，通过 Skia 自定义 blender 在材质像素上逐点计算。大范围洗光和触点小光斑均在文字/图标之前绘制，保留原色与轮廓，不用白色圆覆盖。鼠标悬停和焦点环为桌面补充反馈。
- 点击、长按、Tab、Enter/Space 与无障碍点击仍由 Compose 的 clickable / combinedClickable 决定；视觉拖拽不消耗指针输入。禁用时不调用回调，无跟随变形；关闭液态效果时不变形。菜单的文字入口保留前景纹理。
- 目前不把 Android 共享工具栏胶囊/原生接触合成、详情动作及原生/HWUI portal 压光材质宣称为整个按钮族 1:1。独立按钮的弹簧和光学核可测，Windows 与 Android 的触点、时序和截图仍需同场景核对。

实际样例：`./gradlew :sample:run --args="--button-fixture"`；深色加 `--dark`。先悬停 Regular 后按住、向右下拖动，查看位置、形变与光斑；松手再点一次，核对页面底部回调。Tab 后 Enter，点灰色按钮（不触发），长按“+”约 800 毫秒。自动测试覆盖高 DPI 不变性、测得弹簧端点、独立轴拉伸、过冲和 Skia 光斑栅格。

## 目录里的文字按钮

`--glasmio-catalog` → Controls → Buttons。普通窗口仍按原来的组和顺序显示三个尺寸、普通/强调危险按钮与 Continue / Disabled。目录样例的按钮组允许按可用宽度换行：窄窗口里按钮移到下一行，不压缩标签，也不要求鼠标横向滚动找按钮。换行保持从逻辑起始边排列（RTL 为右边），保留各按钮原来的内容宽度、胶囊高度、焦点和按压实现。Buttons 分组行间距沿用参考的 12 dp。这个桌面窄窗口适配不修改可复用的按钮组件。
