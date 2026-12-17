# WinGlass：Settings 与 Liquid Glass 的真实目录连动

参照 Glasmio c0c1950b757e48cba9e44ec153e54452b48d37a3 的 DemoSettings 与 LiquidGlassDemo。Settings 使用现有的固定标题 lazy list 和带键的 Appearance、Layout、Diagnostics 三个分组；开关沿用桌面组件并带各自的无障碍名称。Liquid Glass 列表右侧品名和编辑页共用同一个 Default／Clear／Tinted／百分比计算，不再同时出现两套读法。

材质值仍写入应用偏好；读取和存储都收敛到 0..1（非有限值归默认）。降低透明度时，仍能打开示例，但禁用两端和中间滑块；不覆盖原来的材质值。关闭降低透明度后，恢复同一个数值。示例继续使用程序绘制的校园背景，不复制 Apple 素材。Extended Precision 是中间玻璃缓冲的 16-bit 精度开关（旧版的 HDR Effects 偏好值保留），普通 Compose 输出仍是 SDR；Draw Metrics 也明确不是显示器 FPS。此次不改变底层 HDR 呈现路径。

实际 Linux 窗口：900×650 浅色 LTR，520×650 深色 RTL。两边都经过 Default → Clear → Tinted → 中间值 → 降低透明度 → 恢复原中间值 → Default；真实中间值分别为 29% 和 26%。在校园画面停住后，取同一搜索玻璃的 252×34 / 145×34 局部；Clear → Tinted 分别有 8,568／2,218 个像素的任一 RGB 通道变化大于 3，再切回 Clear 两边都是 0 个变化。不是两端设备像素误差或主观光学评分。

布局单独从真实 Settings 切换了分离搜索入口、总是展开导航栏、从右到左；切换 RTL 使 Liquid Glass 行标题横坐标从 82 到 819，再切回，分组开关状态不丢。可滚到 Diagnostics。此项没有宣称全导航动效已验收。

QA：运行 qa/run-settings-liquid.sh 驱动实际 Compose 样例窗口，另有 settings-layout-ui.py 和 settings-persistence-ui.py。深 RTL 用独立 QA_PREFS（qa/settings-rtl-prefs.xml 放在对应临时 Java 用户偏好子目录），原始 PNG 不经修改；OCR 只用于断言，数值不能当延迟数据。专用扩散滑块的底板刻度、压住放大、回弹和限位尚待对齐；这次复用已有桌面滑块。

不再只等 JVM 定时写偏好：状态变化、停手约 240ms 后在 I/O 线程刷新。验收用全新的独立测试配置，选 Tinted 并开启降低透明度，确认偏好落盘后退出进程；另起真实窗口验证两项仍保留，关闭降低透明度后原材质不变。通过 334 项 JVM 测试和 11 项 Python 检查。
