# Glasmio 菜单融合：WinGlass 桌面路径

参考 [Glasmio c0c1950](https://github.com/NEORUAA/Glasmio/tree/c0c1950b757e48cba9e44ec153e54452b48d37a3)。

- `GlasmioMenu` 和现有级联子菜单在 `GlassBackdropHost` 中同窗呈现。来源胶囊和目标菜单共用超椭圆距离场、独立弹簧通道和折射背景。几何仍以物理像素为单位。
- 桌面使用 CPU 可分离高斯平滑，距离、梯度存于 F16 纹理；材质和前景共用同一缓存。零平滑、大轮廓和采样带外走解析路径，不依赖 Android JNI。
- 菜单文字和图标捕获在独立透明层，先按弹簧模糊，再经相同物理边界进行位移、抗锯齿裁切和合成。普通玻璃按钮的文字也单独记录，按上游的来源缩放、透明度和模糊轨迹绘制。菜单外的阴影只在玻璃外可见。
- 子菜单保留桌面现有的左右放置规则。Esc 先关最上层，父菜单恢复焦点；下一层选择仍触发原回调。无同窗宿主、关闭液态效果、减少透明度时保留原有弹出路径。
- 本路径只读取同窗口应用自己的绘制层，不读取桌面或屏幕。

## 复现

Windows 仓库根目录：

```powershell
.\gradlew.bat :winglass:test :sample:test
.\gradlew.bat :sample:run --args="--menu-fixture"
.\gradlew.bat :sample:run --args="--menu-fixture --dark"
.\gradlew.bat :sample:run --args="--menu-fixture --cascade"
```

Linux 将 `.\gradlew.bat` 换成 `./gradlew`。点击中央按钮，按 Esc 或点外关闭，再选一项验证按钮标题变化。级联样例点「选项」打开子菜单，再按 Esc 回到父菜单。

## 未做像素级声明

桌面高斯纹理与 Android 原生纹理有后端和精度差异。不能用 Linux 实拍替代 Windows/Android 同场景验收。普通 Compose 桌面窗口也没有可用的原生 HDR 输出开关，见 [动态范围](OPTICS-HDR.zh-CN.md)。

## 外部菜单锚点的生命周期

外部按钮仍随实际布局/滚动更新已打开菜单；窗口可用空间不足时，按当前锚点决定菜单在上方还是下方。
切换导航页时优先使用最近挂载的按钮，旧按钮的晚到布局通知不会把位置写回去。按钮离开布局后，
最多给替代按钮两次帧回调；没有替代就使用上一帧有效几何收起，收起中的菜单行不再接收操作。
指定回到原中心只改变收尾的目标，不改写下一次打开时的实际锚点。用
`--menu-anchor-fixture` 可复现保留菜单时的程序滚动、窄窗口翻边及移除/替换。
