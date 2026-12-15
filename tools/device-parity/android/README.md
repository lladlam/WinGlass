# Glasmio Android 实拍对照（主菜单）

固定上游 **NEORUAA/Glasmio `c0c1950b757e48cba9e44ec153e54452b48d37a3`**。补丁只改 demo，不改 Glasmio 渲染器。通过 `git apply --check`；本云环境没有可运行的 Android 设备或硬件加速，不能把源码或 Linux 实拍当作 Android 结果。

1. 在 Glasmio checkout 应用 `Glasmio-Android-Menu-Fixture.patch`。
2. 使用 JDK 21、Android SDK 37.1、NDK 27.1.12297006、CMake 3.22.1；`./gradlew :sample:assembleDebug`。
3. 在 Android API 33 以上、支持 AGSL/HWUI 的设备或 GPU 模拟器安装 `sample/build/outputs/apk/debug/sample-debug.apk`。用专用横屏模拟器调整到 900×650 物理像素，确认 `adb shell wm size`；保留设备原有设置，脚本不会改分辨率。测试区域隐藏系统栏，密度由 fixture 固定为 1。
4. 在装有 Pillow 的机器执行 `python capture_glasmio.py ./captures`，深色加 `--dark`。脚本启动相同网格，点击同一锚点，等两个连续相同截图，再写原始 PNG 和 JSON；不缩放、不移动内容、不做 HDR 变换。使用真实窗口的全屏矩形 [0,0,900,650]。
5. WinGlass 用 `gradlew.bat :sample:run --args="--menu-fixture --open --capture-png=WinGlass-open.png"`，在系统缩放 100% 的 Windows 桌面上生成同主题实际窗口 PNG。优先检查关闭态下网格是否同位，再用打开态差值图分析材质。

两边的固定输入：900×650、54 px 网格、130×44 的锚点顶缘 y=144、居中与向下打开、菜单宽 300、各项名义高度 38、相同文字和浅深色。默认菜单 padding、圆角、图标字体、Android 字体栅格、阴影和布局内饰仍由各自平台实现；这些差异是对照结果，不能靠后期重采样抹平。动态图需共同时间基准；这里仅比静止帧，且针对 SDR，不是 HDR 验收。
