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

- **FlClash 风格界面**：仪表盘式首页（状态主卡、双列统计、窗口位置分段、快捷应用卡片）、悬浮/贴底两种底部导航、9 种主题色、纯黑模式、动态取色（Android 12+）与圆角卡片；设置页分为「个性化设置」「增强功能」「小窗参数」「备份与恢复」。
- **免root 小窗**：Shizuku + 虚拟显示 + 悬浮窗；支持拖动与拖拽缩放（侧边等比例/自由缩放、底栏左点自由/比例缩放）、每应用位置尺寸记忆、居中/错位/记忆三种新窗位置、窗口旋转、居中、截屏保存到相册、全屏打开、应用内返回/关闭。
- **默认比例与内容缩放**：新窗口默认按 3:4 比例生成（宽度不超过 420dp，默认内容约 360dp 宽），不再靠设备原生密度硬挤；底栏右侧圆点改为内容缩放滑杆，上下拖动实时调整当前小窗的虚拟显示 DPI（160–640），每应用的缩放会随窗口记忆保存；窗口像素尺寸不变。
- **整窗圆角**：自绘圆角容器统一裁剪顶栏、虚拟显示内容和底栏，去掉被 overlay 边界截断的阴影与方角；圆角 0–36dp、不透明度 40%–100% 仍可调，缩放热区不遮挡圆角。
- **可自定义顶栏动作**：顶栏三个按钮与底栏双击动作可分别设置为关闭、全屏、收起、返回、截屏、旋转、居中或无动作。
- **收起与恢复**：小窗可收起到侧边栏（显示在面板的“运行中”列表）或变成可拖动的悬浮球；面板统一列出运行中小窗，支持恢复与关闭。
- **全局侧边栏手柄**：重新设计的贴边胶囊（强调色渐变、细描边与向内箭头），可设置左右侧、长度、宽度、X/Y 位置、透明度与锁定；触控热区向屏幕内侧扩展，点击直接以悬浮层打开/切换小窗面板，不依赖后台 Activity 启动；屏幕旋转/尺寸变化后自动重排。
- **开机自启与后台保活**：系统启动或应用更新后按开关恢复侧边栏与保活服务；`KeepAliveService` 以前台服务常驻（START_STICKY + 15 分钟自检），并提供“忽略电池优化”入口。相关开关在「设置 → 增强功能 → 后台与自启」。
- **平板自适应布局**：按窗口宽度在 600dp / 840dp 断点切换紧凑版式；仪表盘、应用库、日志与设置子页在平板上居中限宽，宽屏下仪表盘与应用库使用双列卡片网格，减少“摊大饼”的空旷感。
- **通知接管**：可选应用的通知会被替换为带“小窗打开”按钮的通知（需要通知使用权；Android 13+ 还需要通知权限）；侧边栏服务同时提供常驻通知入口。
- **快捷小窗**：独立应用库搜索/加入/移出，首页、悬浮面板、通知栏（接管应用）、悬浮球与快捷设置磁贴均可进入小窗。
- **设置备份与恢复**：一键导出/导入 JSON（主题、小窗、增强、侧边栏、通知设置与快捷应用列表）；一键恢复默认设置。
- **免root 日志**：Shizuku 状态、控制服务命令输出、窗口生命周期与错误记录，支持导出/清空。
- **窗口外观**：窗口圆角（0–36dp）与不透明度（40%–100%）可调；顶栏显示应用名，底栏提供关闭/返回与双击动作。

## 界面预览

| 概览 | 应用库 | 设置 | 日志 |
| --- | --- | --- | --- |
| ![概览](docs/screenshots/01-home.png) | ![应用库](docs/screenshots/02-apps.png) | ![设置](docs/screenshots/03-settings.png) | ![日志](docs/screenshots/04-logs.png) |

| 个性化设置 | 增强功能 |
| --- | --- |
| ![个性化设置](docs/screenshots/06-personalization.png) | ![增强功能](docs/screenshots/07-enhancements.png) |

平板（800dp 宽，紧凑单列布局）：

| 概览 | 应用库 | 设置 |
| --- | --- | --- |
| ![平板概览](docs/screenshots/08-home-tablet.png) | ![平板应用库](docs/screenshots/09-apps-tablet.png) | ![平板设置](docs/screenshots/10-settings-tablet.png) |

<p align="center">
  <img src="docs/screenshots/05-home-dark.png" width="280" alt="深色模式概览" />
</p>

> 截图来自 Android 14 模拟器的 UI Smoke（Shizuku 未安装状态），包含手机与 800dp 平板两种窗口宽度；小窗相关能力需要在已启动 Shizuku 的真机上体验。

## 安装

### 1. 准备 Shizuku

1. 安装 [Shizuku](https://shizuku.rikka.app/)（可从官网或应用商店获取）。
2. 按 Shizuku 的引导启动服务：
   - **无 root 设备**：开启开发者选项 → 无线调试 → 在 Shizuku 中通过无线调试启动（Android 11 及以上可在设备内完成）；
   - **已 root 设备**：可在 Shizuku 中选择 root 启动，或使用 Sui；
   - 每次重启设备后，无 root 环境通常需要重新启动一次 Shizuku。

### 2. 安装落·小窗

从 [Releases](https://github.com/starfall-miao/luo-xiaochuang/releases) 下载最新已签名的 release APK 安装。v0.4.0 起按 ABI 拆分（另附 universal 通用包）：

```bash
# 按设备 ABI 选择其一：arm64-v8a / armeabi-v7a / x86 / x86_64 / universal
adb install -r luo-xiaochuang-v0.4.0-arm64-v8a-release.apk
```

> **签名变化**：v0.4.0 起 Release 使用独立的 release 密钥签名；如果设备上装过 0.3.0 及更早的 debug 签名版本，需要先卸载旧版再安装（签名不同无法覆盖安装）。

也可以从 [GitHub Actions](https://github.com/starfall-miao/luo-xiaochuang/actions/workflows/build.yml) 最近一次成功运行中下载 debug 版 artifact `luo-xiaochuang-build`。

### 3. 首次配置

1. 打开「落·小窗」，在首页点「授权 Shizuku」并在 Shizuku 弹窗中允许；
2. 点「授予悬浮窗权限」，允许「显示在其他应用上层」；
3. 进入「应用」页挑选常用应用，回到首页点快捷应用，或点「打开小窗面板」。

> 如果 Shizuku 是后来才启动的，也可以直接回到应用点「刷新」，状态会自动更新，无需重启应用。

## 兼容范围

- 应用端通过 Android 14 模拟器的 UI Smoke（启动、四页签、深色模式、设置子页、800dp 平板布局、无崩溃）；`minSdk 27`，即 Android 8.1 及以上。
- 免root 引擎的上游 2.5 分支及其维护分支在 Android 10 / 12 / 14 有真机或模拟器验证记录；**落·小窗集成后的 Shizuku 控制链路与 0.4.0 新增窗口/后台功能仍需在已启动 Shizuku 的真机上做端到端验证**。
- Android 15 及以上尚未验证；部分厂商 ROM 的悬浮窗/无线调试行为可能不同。

## 已知限制（后续计划）

- 必须在设备上启动 Shizuku 并授权；无 root 环境下重启设备后通常需要手动重新启动 Shizuku。
- 新增的窗口手势、内容缩放、每应用记忆、侧边栏、通知接管、开机自启与后台保活等能力已通过构建、静态检查与模拟器 UI Smoke，但**免root 控制链路的完整真机 E2E 仍待验证**（尤其是收起后重挂 VirtualDisplay、圆角裁剪、内容缩放、侧边栏点击与通知接管）。
- 收起到侧边栏/悬浮球依赖应用进程存活；保活服务只能提高留存率，进程被系统回收后“运行中”列表与收起窗口仍会丢失，尚未实现持久化恢复。
- “开机自启动”与“后台保持运行”需要 Android 13+ 通知权限来显示常驻通知；部分 ROM（MIUI/ColorOS/OriginOS 等）还需要在系统“自启动管理/电池”中手动放行。首次安装或被强行停止后，需要手动打开一次应用，系统才会在后续开机广播中拉起；闹钟/后台自愈在 Android 12+ 可能被系统拒绝（已做不崩溃处理），无法保证绝对免杀。
- 侧边栏关闭时约 41×70dp 的不可见触控热区会拦截屏幕边缘同区域的点击；打开面板后热区会自动缩回胶囊，避免遮挡面板条目。
- “全屏”动作通过 `am start ... --display 0` 在默认屏幕重新拉起目标应用，可能重新加载界面，并非系统任务无损迁移。
- 通知接管依赖通知使用权与通知权限；重发的通知可能再次提示一次，源应用之后自行取消通知时镜像可能残留，需要手动划掉。
- 屏幕旋转时小窗在下次交互时校正位置与边界，不会实时重排；小窗内的输入法、剪贴板等系统级交互尚未逐项验证。
- 工作资料（多用户）应用的解析受系统跨用户权限限制；个别 ROM 的侧边栏坐标原点与状态栏 inset 可能产生少量偏移。
- Android 15 及以上尚未验证；部分厂商 ROM 的悬浮窗/无线调试行为可能不同。
- 截屏在 Android 8.1–9 上需要存储权限，否则可能失败；窗口的“全屏/旋转/截屏”动作属于便捷入口，不等同于系统级多任务操作。
- 旧版 Zygisk / `freeform-server` 模块保留源码作为兼容参考，但不再被应用 UI 使用，也不在默认 CI/Release 中构建。

## 构建

环境：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0。

Debug 构建（universal debug APK，供开发与 UI Smoke）：

```bash
./gradlew :app:assembleDebug --no-daemon
```

- APK：`app/build/outputs/apk/debug/app-debug.apk`

### Release 签名与分 ABI

Release 工作流会构建**已签名的 release APK**，并按 ABI 拆分：

- `armeabi-v7a`、`arm64-v8a`、`x86`、`x86_64` 四个 ABI APK；
- 另附 `universal` 通用 APK；
- 产出 `SHA256SUMS.txt` 与 `CERT_SHA256.txt`，并使用 `apksigner verify` 校验每个 APK。

在 GitHub 仓库 Secrets 中配置以下 4 项（Release 工作流缺任一项会直接失败）：

| Secret | 内容 |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | release keystore（`.jks`）的 base64 内容 |
| `RELEASE_KEYSTORE_PASSWORD` | keystore 密码 |
| `RELEASE_KEY_ALIAS` | 密钥别名（当前为 `luoxiaochuang`） |
| `RELEASE_KEY_PASSWORD` | 密钥密码 |

本地签名构建：

1. 生成自己的 keystore（示例）：

   ```bash
   keytool -genkeypair -keystore luo-xiaochuang-release.jks -alias luoxiaochuang \
     -keyalg RSA -keysize 4096 -validity 10000
   ```

2. 复制 `keystore.properties.example` 为 `keystore.properties`（已加入 `.gitignore`，不会提交），填入 keystore 路径与密码；
3. 构建：

   ```bash
   ./gradlew :app:assembleRelease -PabiSplit=true --no-daemon
   ```

   APK 输出在 `app/build/outputs/apk/release/`；不传 `-PabiSplit=true` 时只生成不拆分的 release APK。

> 请妥善备份 `keystore` 与密码；更换签名后旧版本无法覆盖安装，keystore/密码禁止提交到仓库。若使用环境变量（CI 即在用），变量名为 `LUO_RELEASE_STORE_FILE`、`LUO_RELEASE_STORE_PASSWORD`、`LUO_RELEASE_KEY_ALIAS`、`LUO_RELEASE_KEY_PASSWORD`，优先级高于 `keystore.properties`。

CI：

- **Android CI**：推送到 `main` / PR 时构建 debug APK 并上传 `luo-xiaochuang-build` artifact。
- **UI Smoke**：手动触发，在 Android 14 模拟器安装 debug APK，验证四页签、设置子页、深色模式、800dp 平板布局与 logcat 无崩溃，并上传 10 张截图。
- **Release**：推送 `v*` 标签时解码 Secrets、构建 `-PabiSplit=true` 的签名 release APK，校验后发布到 GitHub Releases。

## 项目结构

| 路径 | 作用 |
| --- | --- |
| `app/src/main/java/com/luoxiaochuang/rootless/` | 免root 引擎：Shizuku 状态机、控制服务、虚拟显示悬浮窗、圆角窗口框架、内容缩放、悬浮球、输入注入 |
| `app/src/main/java/com/luoxiaochuang/service/` | 侧边栏手柄前台服务、后台保活服务、通知接管与通知打开服务、快捷设置磁贴 |
| `app/src/main/java/com/luoxiaochuang/receiver/` | 开机自启、保活自检与应用内启动接收器 |
| `app/src/main/java/com/luoxiaochuang/ui/` | Compose 四页签界面、FlClash 风格仪表盘、设置子页与主题 |
| `app/src/main/java/com/luoxiaochuang/data/`、`room/` | 应用目录、全部偏好设置、每应用窗口记忆、设置备份恢复、快捷应用数据库 |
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
