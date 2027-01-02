package com.luoxiaochuang.ui.main

import com.luoxiaochuang.rootless.RootlessState

enum class EngineAction {
    OPEN_PANEL,
    REQUEST_OVERLAY,
    REQUEST_SHIZUKU,
    OPEN_SHIZUKU,
    GET_SHIZUKU,
    REFRESH,
    NONE,
}

data class EngineCopy(
    val status: String,
    val headline: String,
    val description: String,
    val primaryLabel: String,
    val primaryAction: EngineAction,
    val active: Boolean,
)

fun engineCopy(state: RootlessState, overlayGranted: Boolean): EngineCopy {
    return when (state) {
        RootlessState.READY -> {
            if (overlayGranted) {
                EngineCopy(
                    status = "免root 引擎就绪",
                    headline = "小窗服务已就绪",
                    description = "通过 Shizuku 创建虚拟显示，应用会出现在可拖动的小窗里。",
                    primaryLabel = "打开小窗面板",
                    primaryAction = EngineAction.OPEN_PANEL,
                    active = true,
                )
            } else {
                EngineCopy(
                    status = "等待悬浮窗权限",
                    headline = "还差一步权限",
                    description = "授予「显示在其他应用上层」后即可打开小窗。",
                    primaryLabel = "授予悬浮窗权限",
                    primaryAction = EngineAction.REQUEST_OVERLAY,
                    active = false,
                )
            }
        }
        RootlessState.PERMISSION_REQUIRED -> EngineCopy(
            status = "等待 Shizuku 授权",
            headline = "需要授权 Shizuku",
            description = "Shizuku 已运行，允许落·小窗访问后即可开始。",
            primaryLabel = "授权 Shizuku",
            primaryAction = EngineAction.REQUEST_SHIZUKU,
            active = false,
        )
        RootlessState.SHIZUKU_NOT_RUNNING -> EngineCopy(
            status = "Shizuku 未运行",
            headline = "先启动 Shizuku",
            description = "打开 Shizuku，用无线调试启动服务，然后回到这里。",
            primaryLabel = "打开 Shizuku",
            primaryAction = EngineAction.OPEN_SHIZUKU,
            active = false,
        )
        RootlessState.SHIZUKU_NOT_INSTALLED -> EngineCopy(
            status = "未安装 Shizuku",
            headline = "安装 Shizuku 即可开始",
            description = "无需 root。Android 11 及以上可在 Shizuku 内用无线调试启动。",
            primaryLabel = "获取 Shizuku",
            primaryAction = EngineAction.GET_SHIZUKU,
            active = false,
        )
        RootlessState.BINDING -> EngineCopy(
            status = "正在连接",
            headline = "正在准备免root引擎",
            description = "正在连接 Shizuku 控制服务，请稍候。",
            primaryLabel = "连接中…",
            primaryAction = EngineAction.NONE,
            active = false,
        )
        RootlessState.BIND_FAILED -> EngineCopy(
            status = "连接失败",
            headline = "Shizuku 控制服务未就绪",
            description = "点「重新检测」重试；如果仍然失败，请在 Shizuku 中停止后重新启动。",
            primaryLabel = "重新检测",
            primaryAction = EngineAction.REFRESH,
            active = false,
        )
        RootlessState.UNKNOWN -> EngineCopy(
            status = "检测中",
            headline = "正在检测免root引擎",
            description = "正在检查 Shizuku 服务状态。",
            primaryLabel = "检测中…",
            primaryAction = EngineAction.NONE,
            active = false,
        )
    }
}

fun shizukuStatusLabel(state: RootlessState): String = when (state) {
    RootlessState.UNKNOWN -> "检测中"
    RootlessState.SHIZUKU_NOT_INSTALLED -> "未安装"
    RootlessState.SHIZUKU_NOT_RUNNING -> "未运行"
    RootlessState.PERMISSION_REQUIRED -> "等待授权"
    RootlessState.BINDING -> "正在连接"
    RootlessState.READY -> "已连接"
    RootlessState.BIND_FAILED -> "连接失败"
}

fun MainViewModel.performEngineAction(action: EngineAction, onOpenPanel: () -> Unit) {
    when (action) {
        EngineAction.OPEN_PANEL -> onOpenPanel()
        EngineAction.REQUEST_OVERLAY -> requestOverlayPermission()
        EngineAction.REQUEST_SHIZUKU -> requestShizukuPermission()
        EngineAction.OPEN_SHIZUKU, EngineAction.GET_SHIZUKU -> openShizuku()
        EngineAction.REFRESH -> refreshEngine()
        EngineAction.NONE -> Unit
    }
}
