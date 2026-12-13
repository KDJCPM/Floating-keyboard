# 浮动键盘 · Floating-keyboard

一个把 [SuperTurtleDev/anland](https://github.com/SuperTurtleDev/anland) `legacy` 分支的**浮动控件布局（HUD）与编辑器**直接移植进 Android 应用的独立 Root 悬浮控件项目。

- 应用名：**浮动键盘**
- 包名：`com.kdjcp.floatingkeyboard`
- 作者主页：[KDJCPM](https://github.com/KDJCPM)
- 仓库：[KDJCPM/Floating-keyboard](https://github.com/KDJCPM/Floating-keyboard)
- 构建：仅通过 **GitHub Actions** 编译，不在本机编译
- 许可证：GPL-3.0

> 最新 APK 在 [Releases](https://github.com/KDJCPM/Floating-keyboard/releases) 中。

---

## 功能

本版本把 **SuperTurtleDev/anland legacy 的浮动 HUD 子系统**移植进了独立应用，而不是重画一套相似 UI：

- HUD 控件绘制、触摸手势、吸附、属性检查器、按键选择器、组合键构建器、编辑器工具栏均直接使用 Anland 的源码逻辑。
- 编辑器与 Anland 外观一致：`SAVE / ADD / SNAP / LAYOUT / EXIT`、黑色网格画布、磁吸辅助线、四角缩放锚点、快捷操作胶囊、属性面板。
- 支持全部 HUD 控件类型：
  - 标准按键（点击、上滑弹出、长按、按住连发、松手发送）
  - Super 手势区域（四方向滑动）
  - TrackPoint 指点杆（鼠标 / 滚动模式、死区、灵敏度）
  - Steam Deck 风格触摸板（单指、双指、右键、拖拽）
  - 滚动条（横向 / 纵向）
  - 方向键滑十字
  - 聚合容器（把多个按键装进一个可整体拖动/复制的 Group）
- 控件属性支持：标签、矢量图标、宽度、高度、圆角、8 种 Zalith 圆角形状、透明度、背景色、文字色、边框、文字对齐、触觉反馈、主动作、上滑动作、长按动作、方向动作、组合键、Shell 命令。
- 三套布局槽、横屏/竖屏独立布局，以及 Anland 内置预设：
  - 默认竖屏快捷键布局
  - Steam Deck 横屏布局
  - 桌面 / 办公预设（TrackPoint、快捷键、剪贴板、窗口操作）
  - 内置 Layout 2 桌面快捷布局
  - 空白布局 3
- 编辑器 `LAYOUT` 菜单中的切换布局、复制另一方向布局、加载预设、清空画布功能全部可用。
- 实时 HUD 采用“每个顶层控件一个独立小悬浮窗”的方式运行 Anland 原始控件 View：
  - 空白区域不阻挡底层应用触摸
  - 控件视觉、尺寸、透明度和交互与 Anland 相同
  - 每个控件窗口独立承载触摸，从而支持触摸板、滚动条、方向键、手势区等多点操作
- 设置悬浮球与菜单继续保留：
  - 可拖动、20%–150% 缩放、位置和大小记忆
  - 菜单：编辑浮动控件布局 / 导出HUD布局 / 导入HUD布局 / 自定义su / 取消
- 点击「编辑浮动控件布局」不跳转 Activity：直接在当前画面打开 Anland 编辑器全屏 Overlay，背景半透明且不可触控。
- 完整 profile 导入 / 导出，兼容 Anland 的 `hud_layout_profile_v2` 格式；也兼容旧版单布局 JSON 和本应用早期导出的 `buttons` 格式。

### 与原版 Anland 的差异

- Anland 的 Linux 桌面投影、外部显示器层、定制虚拟键盘/键盘翼设置不属于“浮动控件”本身，本应用未打包这些桌面/键盘子系统。
- 作为独立 Root 应用，HUD 的按键、组合键、鼠标移动、点击和滚轮通过 **uinput 虚拟 HID 键盘/鼠标** 注入，Android 会把它们识别为外接键鼠；不连接 Anland daemon。
- 若设备的 `/dev/uinput` 被内核或 SELinux 禁用，helper 会自动回退到直接写 `/dev/input/event0-8`，此时触摸板/指针可能不可用。

### 设置悬浮球菜单

点击悬浮球弹出与需求一致的菜单：

```
编辑浮动控件布局
导出HUD布局
导入HUD布局
自定义su
取消
```

### 布局编辑

「编辑浮动控件布局」直接在当前画面打开 Anland 原生编辑器 Overlay（背景半透明且不可操作）：

- 顶部工具栏完全使用 Anland 编辑器：`SAVE / ADD / SNAP / LAYOUT / EXIT`。
- 拖动控件移动，实时显示磁吸辅助线；四角锚点可调整尺寸。
- 点击控件只选中；控件下方会出现 Anland 的快捷操作胶囊：
  - `CUSTOM`：打开 Anland 属性检查器
  - `COPY`：复制控件
  - `DEL`：删除控件
- 属性检查器包含 Anland 的完整属性：标签、矢量图标、文字对齐、宽高、圆角、8 种圆角形状、透明度、背景色、边框、文字色、触觉反馈、动作绑定、上滑动作、长按动作、方向动作、TrackPoint/触摸板参数。
- 动作选择器包含 `KEYS / MODS & SYS / COMBO` 三个分类、搜索、多键组合构建器和全部系统动作。
- `ADD` 弹出与 Anland 相同的控件类型选择卡：
  - Key button
  - D-Pad
  - Touchpad
  - Slider / Scrollbar
  - Gesture
  - Group
- `LAYOUT` 菜单包含三套布局槽切换、横竖屏布局复制、桌面/办公预设、竖屏快捷键预设、清空画布。
- 退出时按 Anland 原逻辑提示保存并退出 / 放弃 / 取消。
- 编辑器保存后，实时 HUD 在退出编辑器时自动重建。

### 导入 / 导出

- 导出：通过系统文件选择器保存完整的 Anland HUD profile（`anland-hud-profile.json`），包含三套布局槽及横竖屏、键盘层和投影层数据。
- 导入：支持完整 profile、Anland 单布局 JSON、本应用旧版 `buttons` JSON。
- 导入后悬浮 HUD 自动刷新，编辑器读取同一份 profile。

### 自定义 su

菜单里的「自定义su」可填写：

- `su`
- `/system/xbin/su`
- 其他能启动 root shell 的 su 命令（Magisk / KernelSU / SuperSU 均可）

保存后会重启 root 注入进程。命令不能包含换行。

### Root 模拟 HID 键鼠

App 通过配置的 su 启动一个 root 原生进程 `libfkinject.so`：

- 打开 `/dev/uinput`，创建两个真实的 Linux 输入设备：
  - **Floating Keyboard Virtual HID Keyboard**：暴露完整按键范围，用于普通按键、组合键、返回/主页/音量等系统键。
  - **Floating Keyboard Virtual Mouse**：暴露 `REL_X/REL_Y/REL_WHEEL/REL_HWHEEL` 与左右中键，用于 TrackPoint、触摸板、滚动条、鼠标点击。
- Android 的 `InputReader` 会把它们当作外接 USB 键鼠。因此：
  - 触摸板拖动会移动系统鼠标指针
  - 左键点击会点击指针所在位置
  - 滚轮/横向滚轮会滚动
  - 字母等物理键盘不支持按键也能正常发送
- helper 由 CMake 构建为 PIE 可执行文件，命名为 `libfkinject.so`，被 Android 解压到 `nativeLibraryDir` 后由 `su -c` 执行。
- 如果 uinput 创建失败，自动回退为直接写 `/dev/input/event0-8`（原有方式）。这种情况下触摸板/指针可能无效，但硬件键盘支持的按键仍可用。
- 鼠标移动做了小数累积，避免触摸板微小位移因取整丢失。
- 文本动作通过 root `input text` 发送；自定义 Shell 动作在 root helper 内执行。

> **注意**：直接写 evdev 的按键是否能被系统消费，取决于具体设备内核的输入能力与 key layout。例如没有键盘能力的触摸屏会忽略字母键；这是 Linux 输入子系统的限制。应用的返回、主页、音量、方向等默认动作在大多数手机上可用。请只在你自己拥有或获授权调试的设备上使用 Root 功能。

---

## 0.1 正式版

首个正式版本，基于 Anland legacy 的浮动 HUD 与编辑器实现：

- 完整移植 Anland HUD 控件（标准按键、Super 手势、TrackPoint、触摸板、滚动条、方向十字、聚合容器）及属性检查器、按键选择器、组合键构建器、三套布局槽与预设布局。
- 设置悬浮球菜单：编辑浮动控件布局 / 打开或关闭视图 / 导出HUD布局 / 导入HUD布局 / 自定义su / 退出 / 取消。
  - 「打开/关闭视图」：关闭时隐藏所有浮动键盘控件，只保留悬浮球，点悬浮球可以再次打开。
  - 「退出」：停止浮动键盘服务并关闭悬浮球，主页不会自动重新启动；需要时在主页点「启动全屏浮动键盘」。
- 应用主页同步提供「打开/关闭视图」与「退出」。
- 正文编辑器为原地全屏 Overlay，与原版 Anland 编辑器界面一致。
- **内容可以延伸到屏幕边缘**：实时 HUD 控件可贴到屏幕物理边缘（状态栏 / 导航栏区域也可以放置），悬浮球可贴边拖动，编辑器顶部工具栏按状态栏高度自动下移。
- **Ctrl / Alt / Shift / Super 区分左右**：按键选择器、修饰键和组合键构建器（COMBO）都按侧保存与发送。
  - `SHIFT (L)` 42 / `SHIFT (R)` 54
  - `CTRL (L)` 29 / `CTRL (R)` 97
  - `ALT (L)` 56 / `ALT (R)` 100
  - `SUPER (L)` 125 / `SUPER (R)` 126
  - 修饰键按侧分别锁存，可以同时按住左 Ctrl 与右 Alt；组合键发送所绑定的一侧（如 `CTRL (R) + C` 发 `KEY_RIGHTCTRL`）。
- 按键与鼠标通过 root 创建的 uinput 虚拟 HID 键鼠注入。

---

## dev：按实测输入设备表调整注入方式

现场采集的 `01_input_devices.txt`、`02_getevent_p.txt`、`03_dumpsys_input.txt`、`04_keylayout_listing.txt`、`05_all_keymap_files.txt` 显示：

- `event0..event7` 是 gpio-keys / pmic 电源键 / 指纹 / 触摸屏 / 耳机插孔等系统节点，可用的键极少（`getevent -p` 里只有电源、音量、CAMERA、指纹等），触摸屏**没有** `ABS_MT_POSITION_X/Y`。
- `event8` 的 `uinput_nav` 是键盘类设备（`EV=3`，`Classes: KEYBOARD | EXTERNAL`），由 Android 用 `Generic.kl` + `Generic.kcm`（完整 US PC 键盘映射）解析。
- `Generic.kl`：字母 A..Z 是 evdev 30/48/46.. 等 QWERTY 码；`42/54` 为 SHIFT，`29/97` 为 CTRL 左右，`56/100` 为 ALT 左右；`Generic.kcm` 为 FULL 类型，Shift 产生大写与 `!@#$%^&*()_+{}|:"<>?~`。

因此注入改为：

1. 优先走 `/dev/uinput` 创建 `Floating Keyboard HID Keyboard`（全键位，bus 0x0003）与 `Floating Keyboard HID Mouse`（REL_X/Y/WHEEL/HWHEEL），由 `Generic.kl` / `Generic.kcm` 解析，键码就是表中的 Linux evdev 码。
2. uinput 不可用时回退：扫描 `/dev/input/event*`（不再只写 0..8）广播事件，键码同样按 `Generic.kl`。
3. 文本输入 `T <text>` 按 US 布局逐键发送，大写与 Shift 符号自动加 `KEY_LEFTSHIFT`。
4. 助手启动行 `READY <keyboard> <mouse> <fallback-fds>`，状态栏显示「虚拟 HID 键盘已就绪（Generic.kl）」。

键位（Layout 选择器）不变，仍是 Linux evdev 码，与 `getevent` / `Generic.kl` 一一对应。

## 截图/界面风格

视觉取自 Anland legacy 的 HUD 风格：

- 炭黑面板 + 淡紫 `#C7BFFF` 强调色
- 圆角、细白描边、按下高亮
- 网格编辑画布、选中描边与四角手柄
- 底部属性检查器、顶部浮动工具栏
- 悬浮球为齿轮样式

---

## 构建

构建只在 GitHub Actions 上进行：

1. GitHub Actions 自动安装 JDK 17、Android SDK 35、Build-Tools 35 和 NDK `27.0.12077973`。
2. 执行：

```bash
./gradlew --no-daemon testDebugUnitTest assembleDebug assembleRelease
```

3. 上传 `Floating-keyboard-debug.apk`、`Floating-keyboard-release.apk` 和 `SHA256SUMS.txt` 到 workflow artifact。
4. `main` 分支构建成功后自动创建一个 `build-<run_number>` GitHub Release。

本地构建不是推荐流程；仓库中的 workflow 是唯一验证过的构建方式。

### 目录结构

```
app/src/main/java/com/kdjcp/floatingkeyboard/
  MainActivity.java             启动页、权限、状态、悬浮球大小
  OverlayService.java           前台服务、全屏舞台、悬浮球、实时 HUD 生命周期
  HudSettingsDialog.java        悬浮球菜单、自定义 su、悬浮球大小
  AnlandHudLive.java            用 Anland 原始控件 View 构建逐控件悬浮窗
  AnlandHudEditorOverlay.java   以 Overlay 承载 Anland 原生编辑器
  AnlandHudHost.java            Anland HudHost 到 root evdev 的桥
  RootInput.java                su 会话、原生 helper、sendevent 回退
  TransferActivity.java         Anland profile 导入/导出
  hud/                          Anland legacy HUD 子系统源码移植
  theme/M3.java                 Anland M3 Purist 设计系统
app/src/main/cpp/fkinject.c     root EV_KEY / EV_REL 注入 helper
```

---

## 权限

| 权限 | 用途 |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | 显示悬浮控件与菜单 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | 保持 HUD 在后台运行 |
| `POST_NOTIFICATIONS` | 显示前台服务通知（可选） |
| Root (`su`) | 创建 uinput 虚拟 HID 键鼠；失败时回退写 `/dev/input/event0-8` |

App 不申请网络权限，不上传布局或输入数据。

---

## 致谢与许可证

- 浮动控件布局的交互与视觉参考：[SuperTurtleDev/anland](https://github.com/SuperTurtleDev/anland) `legacy` 分支（GPL-3.0），本仓库在其思路上重新实现了一个独立的轻量 HUD，而不是打包 Anland 桌面。
- 导入的布局文件可能包含 **root Shell 命令**。只导入你信任的 JSON；从不可信来源导入等同于让该文件执行 root 命令。
- 本仓库代码以 **GNU General Public License v3.0** 发布，详见 [LICENSE](LICENSE)。

---

## 免责声明

本项目涉及 Root、su 和直接写 Linux 输入设备节点。请自行承担设备变砖、输入异常、数据丢失或保修失效的风险。不要将本项目用于未经授权的设备控制。
