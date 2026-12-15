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
