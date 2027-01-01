<div align="center">

<img src="docs/icon.png" width="88" alt="落·小窗" />

# 落·小窗

**轻落一方，自在多窗**

以 [Mi-Freeform](https://github.com/sunshine0523/Mi-Freeform) 为技术骨架的 Android 全局自由小窗应用；界面设计参考 [FlClash](https://github.com/concord-net/FlClash)。

[![Android CI](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/starfall-miao/luo-xiaochuang)](https://github.com/starfall-miao/luo-xiaochuang/releases)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

</div>

## 特性

- **Material You 界面**：动态取色、浅色/深色/跟随系统、大圆角卡片、渐变状态主卡、胶囊分段控件与悬浮式底部导航。
- **一页看懂状态**：主页直接显示系统服务是否就绪、快捷应用数量、默认窗口比例与渲染密度。
- **独立应用库**：搜索设备与工作资料中的应用，一键加入/移出快捷小窗；不再依赖已失效的旧版选择界面。
- **快捷启动**：主页快捷应用、悬浮面板、快捷设置磁贴、默认助手入口与通知接管都可以打开小窗。
- **参数可调**：窗口宽高、渲染 DPI、小窗输入法、通知接管均可在应用内设置，改动对下一次打开的小窗生效。
- **看得见的窗口控制**：小窗底栏提供关闭、返回、左右拖拽缩放与中间拖动把手，并保留长按全屏/挂起等原有手势。
- **本地日志**：在应用内查看、复制、导出、清空系统端日志，方便排查模块问题。

## 界面预览

以下为 GitHub Actions 在 Android 14 模拟器上实际启动应用后截取的画面（应用端，未启用系统模块）：

| 概览 | 应用库 | 设置 | 日志 |
| --- | --- | --- | --- |
| ![概览](docs/screenshots/01-home.png) | ![应用库](docs/screenshots/02-apps.png) | ![设置](docs/screenshots/03-settings.png) | ![日志](docs/screenshots/04-logs.png) |

<p align="center">
  <img src="docs/screenshots/05-home-dark.png" width="280" alt="深色模式概览" />
</p>

## 界面

应用包含四个页签：

| 页签 | 内容 |
| --- | --- |
| 概览 | 服务状态主卡、连接引导、默认参数、快捷应用、常用入口 |
| 应用 | 搜索、全部/已加入筛选、加入或移出快捷小窗、点击直接打开小窗 |
| 日志 | 系统端输出、刷新、导出、清空 |
| 设置 | 服务检测、主题与动态取色、窗口尺寸/DPI 预览、输入法与通知接管、关于 |

## 安装

> 本模块通过 Zygisk 注入 `system_server`，需要已启用 Zygisk 的 root 环境（Magisk、KernelSU、APatch 配合 Zygisk Next / ReZygisk 等）。不需要在 LSPosed 中勾选作用域。

1. 从 [Releases](https://github.com/starfall-miao/luo-xiaochuang/releases) 下载最新版本：
   - `luo-xiaochuang-vX.Y.Z-debug.apk`：安装到手机的应用；
   - `luo-xiaochuang-vX.Y.Z-module.zip`：刷入 Zygisk 环境的系统端模块。
   也可以从 [GitHub Actions](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml) 最近一次成功运行中下载 artifact **`luo-xiaochuang-build`**（含 `luo-xiaochuang-debug.apk` 与 `luo-xiaochuang.zip`）。
2. 安装 APK（可用 `adb install -r luo-xiaochuang-debug.apk`，或直接点开文件安装）。
3. 在 Magisk / KernelSU / APatch 的模块页面刷入模块 zip，确认模块已启用。
4. 重启设备。
5. 打开「落·小窗」：主页显示「服务运行中」即可挑选应用、打开悬浮面板。首次使用悬浮面板时按提示授予「显示在其他应用上层」。

可选：

- 在系统快捷设置编辑页添加「小窗面板」磁贴，随时呼出悬浮面板；
- 在系统「默认数字助手」中选择「落·小窗」，通过助手手势打开面板；
- 在设置中开启「接管通知」，从支持的通知上直接打开小窗。
- 通过广播从自动化工具唤起指定应用：

  ```bash
  adb shell am broadcast -a com.luoxiaochuang.start_freeform \
    --es packageName PACKAGE --es activityName ACTIVITY --ei userId 0
  ```

## 兼容范围

- Android 8.1 – 14（沿用上游 Mi-Freeform 系统端适配范围；当前版本在 Android 12–14 上完成主要代码路径适配，**Android 15 及以上尚未验证**）。
- 设备需为启用 Zygisk 的 root 环境；在部分厂商 ROM 上，通知接管的跳转行为可能受推送通道限制。
- 本仓库的 CI 会实际编译 APK 与 Zygisk 模块包；运行时仍需在真机上验证，详见「已知问题」。

## 与 Mi-Freeform 的差异

### 产品与界面

- 应用包名、模块 ID、系统服务名、数据目录、AIDL 接口全部改名，可与原版 Mi-Freeform 同时安装而不会覆盖数据或模块：

  | 项目 | 值 |
  | --- | --- |
  | 应用包名 | `com.luoxiaochuang` |
  | 模块 ID | `luo_xiaochuang` |
  | 系统服务名 | `luo_xiaochuang` |
  | 模块数据目录 | `/data/system/luo_xiaochuang` |
  | 日志文件 | `/data/system/luo_xiaochuang/log.log` |

- 主页、应用库、日志、设置全部重写为 FlClash 风格的 Compose 界面，支持动态取色与三种主题模式。
- 新增独立的应用选择与搜索页面；原版把 `FreeformAppActivity` 禁用、把应用选择交给外部侧边栏应用，独立安装时无法配置快捷应用。
- 设置页不再以「服务正在运行」为打开前提，服务未连接时也能查看与调整本地窗口参数。
- 应用图标、启动图标、小窗窗口卡片、底栏按钮、悬浮面板样式全部换成新品牌。

### 行为与稳定性

- **服务状态可恢复**：不再只在 `Application.onCreate` 里解析一次 binder。每次操作都会重新解析 `luo_xiaochuang` 服务；Activity 回到前台自动重检，服务重启或后启用模块后无需重启应用。
- **应用列表不再依赖服务**：应用库直接通过 `LauncherApps` 读取本机与工作资料应用，模块未连接时也能浏览、搜索、编辑快捷应用。
- **快捷应用去重**：Room 表增加 `(packageName, activityName, userId)` 唯一索引，插入使用 `INSERT OR IGNORE`，避免重复点击造成脏数据。
- **悬浮面板入口修复**：面板里的「应用库」「设置」会打开新的主应用页签，不再尝试启动已删除的旧 Activity。
- **窗口底栏可用性**：关闭、返回按钮由不可见的点击区改为可见图标；拖动条与底栏高度适当加大，并保留原有点击/长按/拖拽缩放逻辑。
- **清理死代码**：删除空实现的 `BootReceiver`、未启用的 `SidebarService`、旧 `ServiceViewModel`、`XLog` 与依赖 `XposedBridge` 的编译依赖。

### 构建

- 上游依赖的 `maven.kr328.app` 已无法解析，ZygoteLoader `com.github.kr328.gradle.zygote:3.0` 与 MagicLibrary 均无法获取。
- 系统端改用维护中的 [vova7878/ZygoteLoader](https://github.com/vova7878/ZygoteLoader)（JitPack 提交 `939adb5685`），并移除 `maven.kr328.app`；
- MagicLibrary 的 `ServiceManagerProxy` 以 MIT 许可内联到项目中，见 `freeform-server/.../util/ServiceManagerProxy.java` 顶部说明；
- 工具链升级为 Gradle 8.9 / AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM 2024.12.01 / Room 2.7.0；构建与产物上传全部由 GitHub Actions 完成。

## 已知问题（后续计划）

- 上游 README 记录的「触控采样率」与「还原到默认屏幕后部分应用重载」属于系统端虚拟显示/输入注入的深层问题，本版尚未修复。
- 上游系统端的边缘侧边栏 `SideBarService` 原本被注释禁用；本版没有开放「侧边栏」开关，请使用快捷设置磁贴、助手入口或通知接管呼出面板。后续会把边缘手势重新做成可选项并补上独立开关。
- Android 15 及以上的系统服务/DisplayManager 接口需要继续适配。
- 目前 Actions 产出的是 debug 签名 APK；正式分发前的 release 签名与版本号策略待定。
- 应用端已在 Android 14 模拟器完成启动与四页签冒烟验证；系统端（Zygisk 注入、虚拟显示、真实小窗）仍需在已 root 的真机上验证，E2E 结果会持续补充到本文档。

## 构建

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

```bash
./gradlew :app:assembleDebug :freeform-server:assembleRelease --no-daemon
```

- 应用 APK：`app/build/outputs/apk/debug/app-debug.apk`
- Zygisk 模块包：`freeform-server/build/outputs/magisk/` 下的 `.zip`

默认 CI 在每次推送到 `main` 时执行同样命令，并把 APK 与模块 zip 上传为 `luo-xiaochuang-build` artifact。`UI Smoke` 工作流可手动触发，会在 Android 14 模拟器安装 APK、切换四个页签、验证无崩溃并上传截图。推送 `v*` 标签会触发 `Release` 工作流，重新构建并发布带校验值的 GitHub Release。

## 项目结构

| 模块 | 作用 |
| --- | --- |
| `app` | 用户界面、应用库、设置、悬浮面板、通知入口、Room 数据库 |
| `freeform-server` | 注入 `system_server` 的 Zygisk 模块：虚拟显示、自由小窗窗口、输入注入、通知监听 |
| `service` | 应用与系统端共享的 AIDL |
| `hidden-api` | 编译期隐藏 API 桩（Refine） |
| `gradle/libs.versions.toml` | 依赖与版本目录 |

## 许可与致谢

本项目继承上游以 **GPL-3.0** 发布。

```
Copyright (C) 2021-2023 sunshine0523
Copyright (C) 2026-2027 starfall-miao (modifications)

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.
```

- 技术骨架：[sunshine0523/Mi-Freeform](https://github.com/sunshine0523/Mi-Freeform)（GPL-3.0）
- 界面语言参考：[chen08209/FlClash](https://github.com/chen08209/FlClash)（GPL-3.0，仅参考视觉与交互语言，未复制其代码）
- 系统端 Java 注入框架：[vova7878/ZygoteLoader](https://github.com/vova7878/ZygoteLoader)（MIT）
- `ServiceManagerProxy` 改编自：[Kr328/MagicLibrary](https://github.com/Kr328/MagicLibrary)（MIT）
