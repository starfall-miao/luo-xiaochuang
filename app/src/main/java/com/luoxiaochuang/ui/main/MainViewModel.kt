package com.luoxiaochuang.ui.main

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luoxiaochuang.data.AppCatalog
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.data.ThemeMode
import com.luoxiaochuang.data.WindowConfig
import com.luoxiaochuang.room.DatabaseRepository
import com.luoxiaochuang.rootless.RootlessEngine
import com.luoxiaochuang.rootless.RootlessOpenResult
import com.luoxiaochuang.rootless.RootlessState
import com.luoxiaochuang.rootless.RootlessWindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DatabaseRepository(application)
    private val preferences = LuoPreferences(application)

    val screenShortPx: Int = preferences.screenShortPx
    val screenLongPx: Int = preferences.screenLongPx
    val screenDensityDpi: Int = preferences.screenDensityDpi

    var selectedTab by mutableIntStateOf(0)
        private set
    var rootlessState by mutableStateOf(RootlessState.UNKNOWN)
        private set
    var overlayGranted by mutableStateOf(false)
        private set
    var apps by mutableStateOf<List<MiniApp>>(emptyList())
        private set
    var appsLoading by mutableStateOf(true)
        private set
    var selectedKeys by mutableStateOf<Set<AppKey>>(emptySet())
        private set
    var logs by mutableStateOf("")
        private set
    var windowConfig by mutableStateOf(preferences.windowConfig())
        private set
    var themeMode by mutableStateOf(preferences.themeMode())
        private set
    var dynamicColor by mutableStateOf(preferences.dynamicColor())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val enabledApps: List<MiniApp>
        get() = apps.filter { it.key in selectedKeys }

    val widthPercent: Float
        get() = windowConfig.widthPx.toFloat() / screenShortPx * 100f

    val heightPercent: Float
        get() = windowConfig.heightPx.toFloat() / screenLongPx * 100f

    init {
        viewModelScope.launch {
            repository.getAllFreeFormAppsByFlow()
                .flowOn(Dispatchers.IO)
                .collect { entities ->
                    selectedKeys = entities.orEmpty().map {
                        AppKey(it.packageName, it.activityName, it.userId)
                    }.toSet()
                }
        }
        viewModelScope.launch {
            RootlessEngine.state.collect { rootlessState = it }
        }
        viewModelScope.launch {
            RootlessEngine.logs.collect { logs = it }
        }
        viewModelScope.launch {
            RootlessEngine.events.collect { postMessage(it) }
        }
        loadApps()
        refreshEngine(silent = true)
    }

    fun selectTab(index: Int) {
        selectedTab = index.coerceIn(0, 3)
    }

    fun consumeMessage() {
        message = null
    }

    private fun postMessage(text: String) {
        message = text
    }

    fun loadApps() {
        viewModelScope.launch {
            appsLoading = true
            apps = runCatching { AppCatalog.load(getApplication()) }.getOrDefault(emptyList())
            appsLoading = false
        }
    }

    private fun refreshOverlayPermission() {
        overlayGranted = runCatching {
            Settings.canDrawOverlays(getApplication())
        }.getOrDefault(false)
    }

    fun refreshEngine(silent: Boolean = false) {
        refreshOverlayPermission()
        RootlessEngine.refresh()
        rootlessState = RootlessEngine.state.value
        if (!silent) {
            postMessage("当前状态：${engineCopy(rootlessState, overlayGranted).status}")
        }
    }

    fun requestOverlayPermission() {
        val app = getApplication<Application>()
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { postMessage("无法打开悬浮窗权限页，请到系统设置中手动授予") }
    }

    fun requestShizukuPermission() {
        RootlessEngine.requestShizukuPermission()
        if (rootlessState == RootlessState.READY) {
            postMessage("Shizuku 已经授权")
        } else if (RootlessEngine.state.value == RootlessState.PERMISSION_REQUIRED ||
            RootlessEngine.state.value == RootlessState.BINDING
        ) {
            postMessage("已向 Shizuku 发起授权请求")
        } else {
            postMessage("请先安装并启动 Shizuku")
        }
    }

    fun openShizuku() {
        if (!RootlessEngine.openShizuku()) {
            postMessage("无法打开 Shizuku 或下载页面")
        }
    }

    fun refreshLogs(silent: Boolean = false) {
        logs = RootlessEngine.logs.value
        if (!silent) postMessage("日志已同步")
    }

    fun clearLogs() {
        RootlessEngine.clearLogs()
        logs = ""
        postMessage("日志已清空")
    }

    fun exportLogs(context: Context, uri: Uri) {
        val content = logs
        val appContext = context.applicationContext
        viewModelScope.launch {
            val exported = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream")
                }.isSuccess
            }
            postMessage(if (exported) "日志已导出" else "日志导出失败，请重试")
        }
    }

    fun toggleApp(app: MiniApp) {
        val wasSelected = app.key in selectedKeys
        selectedKeys = if (wasSelected) selectedKeys - app.key else selectedKeys + app.key
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    if (wasSelected) {
                        repository.deleteFreeForm(
                            app.key.packageName,
                            app.key.activityName,
                            app.key.userId,
                        )
                    } else {
                        repository.insertFreeForm(
                            app.key.packageName,
                            app.key.activityName,
                            app.key.userId,
                        )
                    }
                }.isSuccess
            }
            if (saved) {
                postMessage(
                    if (wasSelected) "已移出快捷小窗：${app.label}"
                    else "已加入快捷小窗：${app.label}",
                )
            } else {
                selectedKeys = if (wasSelected) selectedKeys + app.key else selectedKeys - app.key
                postMessage("保存失败，请重试")
            }
        }
    }

    fun openApp(app: MiniApp) {
        val outcome = RootlessWindowManager.open(
            context = getApplication(),
            app = app.key,
            label = app.label,
            config = windowConfig,
        )
        when (outcome) {
            RootlessOpenResult.STARTED -> Unit
            RootlessOpenResult.ALREADY_OPEN -> postMessage("已在小窗中：${app.label}")
            RootlessOpenResult.NO_OVERLAY_PERMISSION -> {
                overlayGranted = false
                postMessage("请先授予「显示在其他应用上层」权限")
            }
            RootlessOpenResult.NOT_READY -> postMessage(
                engineCopy(rootlessState, overlayGranted).description,
            )
            RootlessOpenResult.FAILED -> postMessage("无法创建小窗，请查看运行日志")
        }
    }

    fun setWidthPercent(percent: Float) {
        val current = windowConfig
        val maxHeight = max(LuoPreferences.MIN_SIDE + LuoPreferences.MIN_GAP, screenLongPx - 32)
        val maxWidth = max(
            LuoPreferences.MIN_SIDE,
            min(screenShortPx - 32, maxHeight - LuoPreferences.MIN_GAP),
        )
        val newWidth = (percent / 100f * screenShortPx).roundToInt()
            .coerceIn(LuoPreferences.MIN_SIDE, maxWidth)
        val newHeight = max(current.heightPx, newWidth + LuoPreferences.MIN_GAP).coerceAtMost(maxHeight)
        applyWindowConfig(current.copy(widthPx = newWidth, heightPx = newHeight))
    }

    fun setHeightPercent(percent: Float) {
        val current = windowConfig
        val maxHeight = max(LuoPreferences.MIN_SIDE + LuoPreferences.MIN_GAP, screenLongPx - 32)
        val minHeight = min(maxHeight, current.widthPx + LuoPreferences.MIN_GAP)
        val newHeight = (percent / 100f * screenLongPx).roundToInt().coerceIn(minHeight, maxHeight)
        applyWindowConfig(current.copy(heightPx = newHeight))
    }

    fun setDensityDpi(dpi: Float) {
        val snapped = ((dpi / 20f).roundToInt() * 20)
            .coerceIn(LuoPreferences.MIN_DPI, LuoPreferences.MAX_DPI)
        applyWindowConfig(windowConfig.copy(densityDpi = snapped))
    }

    fun resetWindowPreferences() {
        applyWindowConfig(preferences.resetWindowConfig())
        postMessage("已恢复默认窗口参数")
    }

    private fun applyWindowConfig(config: WindowConfig) {
        windowConfig = config
        preferences.saveWindowConfig(config)
    }

    fun changeThemeMode(mode: ThemeMode) {
        themeMode = mode
        preferences.saveThemeMode(mode)
    }

    fun changeDynamicColor(enabled: Boolean) {
        dynamicColor = enabled
        preferences.saveDynamicColor(enabled)
    }
}
