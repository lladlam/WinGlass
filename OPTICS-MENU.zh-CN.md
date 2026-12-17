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

## 外部按钮的连续长按选取

同一个外部锚点状态可以绑定菜单和触发按钮的长按：用
`Modifier.glasmioMenuAnchor(state, onOpenMenu)` 接收触控和触控笔的长按；桌面主鼠标键可用
`Modifier.glasmioMenuAnchor(state, mouseLongPress = true, onOpenMenu = …)` 明确启用。
原触发器不合成点击，而是继续保留这一按的指针，菜单用行的实时屏幕位置判断经过、离开和释放。
长按未移动直接松开不自动选项，提前移动、右键不被当作主键长按，正常短按与 Menu/Shift+F10 路径独立。
外部菜单关闭时释放指针所有权，上一手势不能延迟选中新菜单。导航页头的 Back 动作也使用这条路径，
并且非交互页头不会注册触发锚点。Linux 夹具的鼠标验证不是 Windows 或 Android 触控实测。

Back 历史菜单使用外层 `GlasmioMenu` 自己的有界滚动区。移除内部重复的纵向滚动容器，
避免历史项被无限高度测量时崩溃；保留了外层滚动、导航栈回退与根页收尾。

## 返回历史菜单使用锚点所在窗口的玻璃

`GlasmioNavigationBackMenu` 可以像之前一样包住 Scaffold。即使菜单声明在外层，
它也会在锚点的实际同窗覆盖层内打开，读取该层已有的应用后台。只有覆盖层和采样源仍属于锚点的
同一 Compose 根时才使用该路径；不同根、缺少可用来源或降低透明度时仍使用普通弹层。
不采系统屏幕、其他窗口或菜单本身，不为菜单另开一套录制。锚点在结束动画中移除时只保留
有效的场景归属和退出位置，下一次打开照常读取新锚点。

`--header-gesture-fixture --header-optics-probe` 实测：同一菜单保持打开时切换背后的条纹，
普通弹层内部对照区未变色，连接真实玻璃后对照区明显随后台变化；低透明仍走普通弹层。
Linux Xvfb 的深浅色、RTL、窄窗直接返回根页和调色后的同一次长按拖选均已验证。
