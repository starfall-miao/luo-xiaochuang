<div align="center">

<img src="docs/icon.png" width="88" alt="落·小窗" />

# 落·小窗

**轻落一方，自在多窗**

以 [Mi-Freeform](https://github.com/sunshine0523/Mi-Freeform) 的免 root 2.5 引擎为技术骨架的 Android 自由小窗应用：通过 Shizuku 授权，把任意应用放进虚拟显示，再以可拖动的小窗呈现；界面设计参考 [FlClash](https://github.com/concord-net/FlClash)。

[![Android CI](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/starfall-miao/luo-xiaochuang)](https://github.com/starfall-miao/luo-xiaochuang/releases)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL%203.0-blue.svg)](LICENSE)

</div>

## 免root 方案

- **不需要 root，不需要刷 Zygisk 模块，也不依赖厂商 ROM 是否开放 freeform。**
- 通过 [Shizuku](https://shizuku.rikka.app/) 获取 ADB（shell）身份；Android 11 及以上可以直接在设备内用「无线调试」启动 Shizuku。
- 应用在本地创建 `VirtualDisplay`，由 Shizuku 用户服务以 shell 身份在虚拟显示中启动目标应用，并把触摸/返回事件注入该显示；最后用应用自身的悬浮窗展示画面。
- 核心机制来自 Mi-Freeform 的免 root `2.5` 分支；本仓库另参考了持续维护到 `2.5.39` 的 [qpdb1234/Mi-Freeform](https://github.com/qpdb1234/Mi-Freeform) 在 Android 14 悬浮窗权限与输入注入上的修复，再把它接到落·小窗现有的 Compose 界面上。

> 如果你使用 root 环境，也可以用 Sui 代替 Shizuku；但落·小窗自身不再要求 root。旧版 Zygisk 模块源码保留在仓库中，仅作历史兼容，不参与本版本的构建与发布。

## 特性

- **FlClash 风格界面**：Material You 动态取色、浅色/深色/跟随系统、大圆角卡片、渐变状态主卡、胶囊分段控件与悬浮式底部导航。
- **一页看懂状态**：首页显示 Shizuku 服务、悬浮窗权限、免root 引擎的当前状态，并按状态给出「获取 Shizuku / 授权 / 授予悬浮窗 / 打开面板」按钮。
- **独立应用库**：搜索设备与工作资料中的应用，一键加入或移出快捷小窗。
- **免root 小窗**：虚拟显示 + 悬浮窗；支持拖动、关闭、返回、多窗口错位排布。窗口宽度、高度、DPI 会真实应用到下一次打开的小窗。
- **快捷入口**：主页快捷应用、悬浮面板、快捷设置磁贴、默认助手入口都可以打开面板/小窗。
- **免root 日志**：查看 Shizuku 状态变化、`am start` 命令与输出、错误信息，并支持导出/清空。

## 界面预览

| 概览 | 应用库 | 设置 | 日志 |
| --- | --- | --- | --- |
| ![概览](docs/screenshots/01-home.png) | ![应用库](docs/screenshots/02-apps.png) | ![设置](docs/screenshots/03-settings.png) | ![日志](docs/screenshots/04-logs.png) |

<p align="center">
  <img src="docs/screenshots/05-home-dark.png" width="280" alt="深色模式概览" />
</p>

## 安装

### 1. 准备 Shizuku

1. 安装 [Shizuku](https://shizuku.rikka.app/)（可从官网或应用商店获取）。
2. 按 Shizuku 的引导启动服务：
   - **无 root 设备**：开启开发者选项 → 无线调试 → 在 Shizuku 中通过无线调试启动（Android 11 及以上可在设备内完成）；
   - **已 root 设备**：可在 Shizuku 中选择 root 启动，或使用 Sui；
   - 每次重启设备后，无 root 环境通常需要重新启动一次 Shizuku。

### 2. 安装落·小窗

从 [Releases](https://github.com/starfall-miao/luo-xiaochuang/releases) 下载最新 APK 安装：

```bash
adb install -r luo-xiaochuang-v0.2.0-debug.apk
```

也可以从 [GitHub Actions](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml) 最近一次成功运行中下载 artifact `luo-xiaochuang-build`。

### 3. 首次配置

1. 打开「落·小窗」，在首页点「授权 Shizuku」并在 Shizuku 弹窗中允许；
2. 点「授予悬浮窗权限」，允许「显示在其他应用上层」；
3. 进入「应用」页挑选常用应用，回到首页点快捷应用，或点「打开小窗面板」。

> 如果 Shizuku 是后来才启动的，也可以直接回到应用点「刷新」，状态会自动更新，无需重启应用。

## 兼容范围

- 应用端目前通过 Android 14 模拟器的 UI Smoke（启动、四页签、深色模式、无崩溃）；`minSdk 27`，即 Android 8.1 及以上。
- 免root 引擎的上游 2.5 分支及其维护分支在 Android 10 / 12 / 14 有真机或模拟器验证记录；**落·小窗集成后的 Shizuku 控制链路仍需在已启动 Shizuku 的真机上做端到端验证**。
- Android 15 及以上尚未验证；部分厂商 ROM 的悬浮窗/无线调试行为可能不同。

## 已知限制（后续计划）

- 必须在设备上启动 Shizuku 并授权；无 root 环境下重启设备后通常需要手动重新启动 Shizuku。
- 目前不包含上游维护分支的全局侧边栏、通知接管、Xposed 阻止全屏、窗口内拖拽缩放/挂起，以及独立窗口位置记忆；这些会在后续按需补齐。
- 小窗内的输入法、剪贴板等系统级交互尚未逐项验证。
- 修改窗口宽度/高度/DPI 只对之后打开的小窗生效；设备旋转时的窗口重排尚未适配。
- APK 目前使用 debug 签名，正式分发前还需要配置 release 签名。
- 旧版 Zygisk / `freeform-server` 模块保留源码作为兼容参考，但不再被应用 UI 使用，也不在默认 CI/Release 中构建。

## 构建

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

```bash
./gradlew :app:assembleDebug --no-daemon
```

- APK：`app/build/outputs/apk/debug/app-debug.apk`

CI：

- **Android CI**：推送到 `main` 时构建 debug APK 并上传 `luo-xiaochuang-build` artifact。
- **UI Smoke**：手动触发，在 Android 14 模拟器安装 APK、切换概览/应用/设置/日志、验证深色模式与 logcat 无崩溃，并上传截图。
- **Release**：推送 `v*` 标签时构建并发布 APK 与校验值。

## 项目结构

| 路径 | 作用 |
| --- | --- |
| `app/src/main/java/com/luoxiaochuang/rootless/` | 免root 引擎：Shizuku 状态机、控制服务、虚拟显示悬浮窗、输入注入 |
| `app/src/main/java/com/luoxiaochuang/ui/` | Compose 四页签界面与主题 |
| `app/src/main/java/com/luoxiaochuang/data/`、`room/` | 应用目录、设置存储、快捷应用数据库 |
| `app/src/main/aidl/com/luoxiaochuang/rootless/` | 应用与 Shizuku 用户服务之间的 `IControlService` |
| `.github/workflows/` | Android CI、UI Smoke、Release |
| `freeform-server/`、`service/`、`hidden-api/` | 旧版 Zygisk 原型源码（默认不再构建） |

## 许可与致谢

本项目以 **GPL-3.0** 发布。

```
Copyright (C) 2021-2023  sunshine0523
Copyright (C) 2026       qpdb1234 (Mi-Freeform 2.5.39 maintenance fork)
Copyright (C) 2026-2027  starfall-miao (落·小窗 modifications)

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.
```

- 技术骨架：[sunshine0523/Mi-Freeform](https://github.com/sunshine0523/Mi-Freeform)（免 root `main` / 2.5 系列，GPL-3.0）
- 免root 引擎与 Android 14 修复参考：[qpdb1234/Mi-Freeform](https://github.com/qpdb1234/Mi-Freeform)（2.5.39 维护分支，GPL-3.0）
- 权限桥接：[Shizuku](https://github.com/RikkaApps/Shizuku)
- 界面设计参考：[chen08209/FlClash](https://github.com/chen08209/FlClash)（GPL-3.0，仅参考视觉与交互语言，未复制其代码）
- 旧版 root 方案：[vova7878/ZygoteLoader](https://github.com/vova7878/ZygoteLoader)（MIT）、[Kr328/MagicLibrary](https://github.com/Kr328/MagicLibrary)（MIT）
