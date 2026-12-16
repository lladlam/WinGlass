# WinGlass / Glasmio 真机验收

像素对照分两项：**同场景 SDR 逐像素**和 **Windows 实际 HDR 输出**。两项不能互相替代。普通 SDR PNG 不证明显示输出有 HDR，Linux 也不能代替 Windows 或 Android。

## Windows 应用内真实截图

在 Windows 真实桌面，设置 100% 显示缩放、关闭系统 HDR 做 SDR 对照，并让测试窗口保持可见、未被遮挡：

```powershell
.\gradlew.bat :sample:run --args="--menu-fixture --open --capture-png=captures/windows-menu-open.png"
.\gradlew.bat :sample:run --args="--menu-fixture --capture-png=captures/windows-menu-closed.png"
```

深色加 `--dark`。默认将画面截图为原始 900×650 物理像素，无系统标题栏；自动记录场景、状态、主题、分辨率和捕获方式。若窗口不在前台、跨屏、尺寸不符或缩放不为 100%，命令拒绝输出。路径必须指向新的 PNG，与自动生成的同名 JSON 一起保留。光学控件场景可用 `--optics-fixture`，900×600。采集方式是可见应用窗口；不要在录制期间覆盖该窗口。

## Android 与严格对照

使用上游 [Glasmio c0c1950](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3) 的同一测试场景。上游 demo 补丁与 ADB 采集方法见 [Android 夹具](tools/device-parity/android/README.md)。用真实 Android 的截图及 JSON；可以按原始像素裁取 900×650 固定视口，不可缩放。给编码、主题、状态对应的两张图：

```bash
python tools/verify_parity.py windows-menu-open.png android-menu-open.png --heatmap menu-delta.png
```

默认逐通道容差 1、超差像素预算 0。报告全图精确相等的像素数、最大差值和热图；若差异只在字形，可另外用 `--roi` 报告背景和边界，不能以选区通过冒充全画面通过。这个把关脚本不认证文件来源，须由实测人员保留原始 PNG 和设备信息。Linux 自检显式使用 `--allow-local`，结果标为本地自检，不能当成真机对照。

## Windows 原生 HDR

在支持 HDR 的 Windows 桌面，记录协商后的交换链格式、色彩空间以及显示设备高级色彩是否有效，并实测 HDR→SDR 回退。用经过线性输出转换的场景验证 1.0 和 1.6 测试色块在合成后仍可区分。仅在中间纹理读回 1.6 不算通过。普通 Skiko 后端与光学中间层的区别见 [动态范围](OPTICS-HDR.zh-CN.md)。

## 动效中间帧

静态菜单夹具会等动画落定，不能充当动效录像。动效对照使用
`tools/verify_motion_parity.py PLAN WINDOWS ANDROID`。为按下、拖动、放开、
取消、反转分别锁定场景和输入标记。两端均保留输入事件与原始帧的单调时钟微秒值，
不能用截图文件的修改时间、平均帧率或手填时间倒推出帧时间。先固定采样计划，再采集，
不做最近帧替换、补帧或缩放。

计划格式（按下后两个中间帧均应发生变化的例子）：

```json
{"schema":1,"event":"menu-anchor-press","checkpoints":[
  {"offsetUs":-16667,"state":"before"},
  {"offsetUs":16667,"state":"press-1","mustChange":true},
  {"offsetUs":33333,"state":"press-2","mustChange":true}
]}
```

每端分别记录 `{"schema":1,"event":"menu-anchor-press","eventUs":…,"frames":[{"png":"frame-000.png","capturedUs":…},…]}`。
该 JSON 与原始 PNG、每帧同名 sidecar 放在同一目录。帧 sidecar 使用上文规定的 schema，
其中 `state` 对应计划的检查点标签；帧须保持同一场景、主题、视口和平台。
若时间戳取自调用区间的中点，必须保留每张帧的 `captureBeforeUs` 和 `captureAfterUs`，
以及输入事件的 `eventInputRoundTripUs`。工具会按区间最差情况判定误差，不能拿不精确的
命令往返中点冒充已精确同步的呈现时刻。
默认每帧相对输入事件、以及两端彼此最多相差 2.5 ms；每帧逐通道容差为 1，
不允许超差像素。要求变化的两个检查点如果只复制到同张定格图，也会失败。
工具只核对已记录的检查点与像素，不能认证元数据，也不能替代未采样时段、
完整操作/语义验收、真实 HDR 或高刷设备测试。合成单元测试和 `--allow-local`
自检都不计入 Windows/Android 验收。

本地验证：Linux 软件渲染的按钮夹具采到了两套深浅模式的按下、拖动、放开和回弹画面。
默认同步容差下，捕获区间太宽，工具正确拒绝将其作为精确时序证据；
放宽到 100 ms 后仅通过本地同轨自检。该宽容差不是设备验收标准，不代表
帧率、视觉一致性或输入延迟达到预期。
