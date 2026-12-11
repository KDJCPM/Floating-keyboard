# 浮动键盘 · Floating-keyboard

一个受 [SuperTurtleDev/anland](https://github.com/SuperTurtleDev/anland) `legacy` 分支的**浮动控件布局（HUD）**启发的 Android 悬浮控件应用。

- 应用名：**浮动键盘**
- 包名：`com.kdjcp.floatingkeyboard`
- 作者主页：[KDJCPM](https://github.com/KDJCPM)
- 仓库：[KDJCPM/Floating-keyboard](https://github.com/KDJCPM/Floating-keyboard)
- 构建：仅通过 **GitHub Actions** 编译，不在本机编译
- 许可证：GPL-3.0

> 最新 APK 在 [Releases](https://github.com/KDJCPM/Floating-keyboard/releases) 中。

---

## 功能

### 全屏浮动 HUD

打开应用并授予「显示在其他应用上层」权限后，自动启动前台悬浮窗服务：

- 全屏坐标画布，控件按屏幕百分比定位，旋转屏幕后自动重排。
- 画布空白区域**不拦截触摸**，底下的应用照常使用。
- 每个控件是独立的小悬浮窗，因此不需要辅助功能服务，也不会整屏挡住手机。
- 右上角有可拖动的**设置悬浮球**（默认位置，可任意拖动并记忆，大小支持 20%–150%）。
- 悬浮球位置按百分比保存，横竖屏都能保持大致位置。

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

「编辑浮动控件布局」打开全屏黑色/网格画布：

- 拖动控件移动，实时保存到内存，点击保存后写入 SharedPreferences。
- 只有**点击后松手**才打开属性面板；拖动或拖动后松手不会打开属性面板。
- 在悬浮球弹窗点击「编辑浮动控件布局」会开启**原地半透明编辑层**：不跳转 Activity，背景应用不可触摸。
- 点击控件松手打开底部属性面板：
  - 修改标签
  - 选择 evdev 按键动作（返回、主页、最近、音量、方向键、字母数字、F1-F12 等）
  - 自定义 **root Shell 命令**
  - 调整宽度 / 高度
  - 悬浮球大小 20%–150%（主页与悬浮球菜单均可调）
  - 复制、删除
- 顶部工具栏：**保存 / 添加 / 布局 / 退出**。
- 布局菜单：恢复默认快捷键布局、清空画布。
- 有未保存更改时退出会询问：保存并退出 / 放弃 / 取消。
- 布局保存后悬浮窗立即刷新，无需重启。

### 导入 / 导出

- 导出：通过系统文件选择器保存 `floating-keyboard-hud.json`。
- 导入：支持本应用 JSON，也兼容 **Anland legacy** 导出的 HUD 布局 JSON。
  - Anland 的 `format: anland-hud-layout` / `layout.portrait.floating_buttons` 会被解析。
  - 优先导入当前屏幕方向对应的方向布局。
  - 兼容 `key`、`combo`、`system` 动作；`system` 中的设置、输入法等会转换为 root 命令或可用的按键动作。

本应用导出的格式：

```json
{
  "format": "floating-keyboard-hud",
  "version": 1,
  "app": "浮动键盘",
  "saved_at": 1760000000000,
  "buttons": [
    {
      "id": "uuid",
      "widget_type": "button",
      "label": "返回",
      "pos_x_pct": 0.075,
      "pos_y_pct": 0.885,
      "width_dp": 58,
      "height_dp": 46,
      "corner_radius_dp": 14,
      "bg_color": -434366428,
      "text_color": -1,
      "active_color": -3670017,
      "haptic_enabled": true,
      "action": { "type": "key", "code": 158 }
    }
  ]
}
```

### 自定义 su

菜单里的「自定义su」可填写：

- `su`
- `/system/xbin/su`
- 其他能启动 root shell 的 su 命令（Magisk / KernelSU / SuperSU 均可）

保存后会重启 root 注入进程。命令不能包含换行。

### Root 直接写入输入设备

App 通过配置的 su 启动一个极小的 root 原生进程 `libfkinject.so`：

```c
// 打开 /dev/input/event0 ... event8
// 写入 struct input_event（EV_KEY + SYN_REPORT）
```

- 这个 helper 由 CMake 构建为 **PIE 可执行文件**，命名为 `libfkinject.so`，由 Android 打包器解压到 `nativeLibraryDir`，从而可以被 `su -c` 直接执行（与 Anland 的 `libfdhelper.so` 做法一致）。
- 每个按键动作会向 `/dev/input/event0` 至 `/dev/input/event8` **全部写入**；内核会忽略设备不支持的键值，因此不需要在应用里猜测触摸屏/键盘节点。
- 如果原生 helper 无法执行，会自动回退到 `su -c` + Android `sendevent` 循环，仍然直接写这 9 个 event 节点。
- 组合键支持按下顺序和反序释放。
- 自定义 Shell 动作同样在 root helper 内执行。

> **注意**：直接写 evdev 的按键是否能被系统消费，取决于具体设备内核的输入能力与 key layout。例如没有键盘能力的触摸屏会忽略字母键；这是 Linux 输入子系统的限制。应用的返回、主页、音量、方向等默认动作在大多数手机上可用。请只在你自己拥有或获授权调试的设备上使用 Root 功能。

---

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
  MainActivity.java          启动页、权限、状态
  OverlayService.java        全屏 HUD 窗口与悬浮球
  HudSettingsDialog.java     悬浮球菜单、自定义 su
  HudEditorActivity.java     全屏布局编辑器
  TransferActivity.java      SAF 导入/导出
  HudLayout.java             布局模型与 Anland 兼容导入
  HudButton.java             控件模型
  HudAction.java             按键/组合键/命令
  KeyCatalog.java            evdev 按键表
  RootInput.java             su 会话、原生 helper、sendevent 回退
  HudControlView.java        控件绘制
  FloatingBallView.java      悬浮球绘制
  Ui.java                    无依赖 UI 工具
app/src/main/cpp/fkinject.c  root 注入 helper
```

---

## 权限

| 权限 | 用途 |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | 显示悬浮控件与菜单 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | 保持 HUD 在后台运行 |
| `POST_NOTIFICATIONS` | 显示前台服务通知（可选） |
| Root (`su`) | 写入 `/dev/input/event0-8`，不通过普通 Android 权限申请 |

App 不申请网络权限，不上传布局或输入数据。

---

## 致谢与许可证

- 浮动控件布局的交互与视觉参考：[SuperTurtleDev/anland](https://github.com/SuperTurtleDev/anland) `legacy` 分支（GPL-3.0），本仓库在其思路上重新实现了一个独立的轻量 HUD，而不是打包 Anland 桌面。
- 导入的布局文件可能包含 **root Shell 命令**。只导入你信任的 JSON；从不可信来源导入等同于让该文件执行 root 命令。
- 本仓库代码以 **GNU General Public License v3.0** 发布，详见 [LICENSE](LICENSE)。

---

## 免责声明

本项目涉及 Root、su 和直接写 Linux 输入设备节点。请自行承担设备变砖、输入异常、数据丢失或保修失效的风险。不要将本项目用于未经授权的设备控制。
