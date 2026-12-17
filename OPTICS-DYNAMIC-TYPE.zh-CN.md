# 字体样式与动态字号目录

对照 Glasmio c0c1950 的 `TypographyDemo.kt`，原样例的字号选择和文字角色已有入口；本次补齐有稳定项键的懒加载滚动列表、20dp 组间距、可保存的字号选择，以及 “Dynamic Type size” 语义标签。列表的真实滚动状态驱动目录标题、边缘和滚动指示；RTL 的大标题按右端收拢。仍使用宿主字体，没有打包 Apple 字体。

Linux 普通目录 Home → Text Styles and Dynamic Type，真实鼠标打开选择器并点 AX5。900×650 实拍里“Large Title”文字包围盒从 33px 高变为 57px；滚动离开再滚回、调整为 520×650 窄窗仍保留 AX5。这个数值是 Linux 默认字体实拍证据，不是 Android 或 Windows 的像素对齐结果。

深色 RTL 且开启降低透明度时，也实测了选择 AX5、滚动返回及窄窗保留字号。333 项 JVM 与 11 项 Python 测试通过。
