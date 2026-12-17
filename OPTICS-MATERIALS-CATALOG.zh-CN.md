# Materials 样例与自适应玻璃

本轮以固定 Glasmio 版本的 `MaterialsDemo`、`AdaptiveGlassBackdropHost`、
`AdaptiveGlassDemo` 为参照。Materials 可从首页材质卡和根标签进入。标题和滚动状态由稳定键的懒列表绑定，
四个样片保留 Regular Small／Medium／Large／Clear 各自配方。用原创彩色底板，不引入 Apple 原版壁纸。

## 材质与交互

旧 Materials 在标准目录窗口样片读不到自己的底板，浅色直接落到接近纯白的兜底色。
新 `bodyOverBackdrop` 只让固定画布进入场景材质源，样片、按钮与菜单作为前景绘制，不采样自身；
这是 Materials 显式选择的路径，其余固定列表仍取相同默认滚动边缘。Materials 滚动边缘现在渐隐到固定底图，
不把滚过的样片再折回它自己。`GlasmioMaterialButton` 以现有按压引擎驱动四个配方，
保留输入平面、键盘焦点，降低透明度时仍可点但不抬升、不读取光学底板。

Adaptive Glass 是自己的目录目的地，不在 Materials 里用真假两个返回按钮。宽窗紧凑标题放在标签下，
窄窗用共享场景标题与 Back。180×132dp 玻璃取同一固定背板，亮度上下边界 0.2/0.5；
鼠标拖动后可用物理方向键，RTL 只改变导航，不颠倒画面上物理向左／右的含义。缩窗后重新以可用空间约束，
桌面深浅交界仍是独立静态底图，不是窗口外屏幕录制。源版本的 Popover 保持锚定，不错误转为 Sheet。

## 可复查

`qa/run-materials-catalog.sh` 在真实 Linux Compose/Xvfb 窗口走目录，不走专用 fixture。
覆盖正常 LTR、深色 RTL 与降低透明度，先从各自入口进入，检查按住、横拉和复位的实际像素，之后拖自适应块越
过亮暗交界、按方向键、变换窗宽、Back 拿回原页，以及滚到页尾、两个开关、菜单中的 Like/Unlike 与
Popover 退出。抓图使用实窗未编辑 PNG；探针只报告局部采样亮度和次数，不是屏幕呈现帧率或延迟。
对照清单包含仍未复核的可见差异与 Windows/Android/HDR 硬件闸门，本轮不能代替这些验收。

复位断言限定为样片外沿回原位，不宣称整片 RGB 回原值。浅色宽窗拉过后外沿已经回原位，但内侧留有
偏亮像素；严格光学复位仍在待修，不能把这一屏作为动效完全匹配的验收。Popover 的证据是锚定打开并点击
外部关闭，未把 Escape 在所有焦点路径下当作已通过。
