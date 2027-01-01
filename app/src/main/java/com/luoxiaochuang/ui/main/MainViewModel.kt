package com.luoxiaochuang.ui.main

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luoxiaochuang.LuoServiceManager
import com.luoxiaochuang.data.AppCatalog
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.data.RemoteSettings
import com.luoxiaochuang.data.ThemeMode
import com.luoxiaochuang.data.WindowConfig
import com.luoxiaochuang.room.DatabaseRepository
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
    var serviceRunning by mutableStateOf(false)
        private set
    var checkingService by mutableStateOf(false)
        private set
    var apps by mutableStateOf<List<MiniApp>>(emptyList())
        private set
    var appsLoading by mutableStateOf(true)
        private set
    var selectedKeys by mutableStateOf<Set<AppKey>>(emptySet())
        private set
    var logs by mutableStateOf("")
        private set
    var logsLoading by mutableStateOf(false)
        private set
    var remoteSettings by mutableStateOf(RemoteSettings())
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
        loadApps()
        refreshService(silent = true)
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

    fun refreshService(silent: Boolean = false) {
        if (checkingService) return
        checkingService = true
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                val alive = runCatching { LuoServiceManager.ping() }.getOrDefault(false)
                val settings = if (alive) LuoServiceManager.getSettings() else RemoteSettings()
                val remoteLog = if (alive) LuoServiceManager.getLog() else null
                Triple(alive, settings, remoteLog)
            }
            serviceRunning = snapshot.first
            if (snapshot.first) {
                remoteSettings = snapshot.second
                snapshot.third?.let { logs = it }
            }
            checkingService = false
            if (!silent) {
                postMessage(
                    if (serviceRunning) "小窗服务运行中"
                    else "仍未检测到小窗服务，请确认模块已启用并重启设备",
                )
            }
        }
    }

    fun refreshLogs(silent: Boolean = false) {
        if (logsLoading) return
        logsLoading = true
        viewModelScope.launch {
            logs = withContext(Dispatchers.IO) { LuoServiceManager.getLog() }
            logsLoading = false
            if (!silent) {
                postMessage(
                    if (serviceRunning) "日志已刷新"
                    else "小窗服务未连接，当前显示离线说明",
                )
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            val cleared = withContext(Dispatchers.IO) { LuoServiceManager.clearLog() }
            if (cleared) {
                logs = ""
                postMessage("日志已清空")
            } else {
                postMessage("清空失败，小窗服务未连接")
            }
        }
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
        val config = windowConfig
        viewModelScope.launch {
            val opened = withContext(Dispatchers.IO) {
                LuoServiceManager.createWindow(
                    packageName = app.key.packageName,
                    activityName = app.key.activityName,
                    userId = app.key.userId,
                    width = config.widthPx,
                    height = config.heightPx,
                    densityDpi = config.densityDpi,
                )
            }
            if (opened) {
                serviceRunning = true
                postMessage("已打开：${app.label}")
            } else {
                serviceRunning = withContext(Dispatchers.IO) { LuoServiceManager.ping() }
                postMessage(
                    if (serviceRunning) "打开失败，请稍后重试"
                    else "小窗服务未连接，请启用模块并重启设备",
                )
            }
        }
    }

    fun setShowImeInFreeform(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            postMessage("小窗输入法需要 Android 12 及以上")
            return
        }
        updateRemoteSettings(
            transform = { it.copy(showImeInFreeform = enabled) },
            successMessage = if (enabled) "已开启小窗输入法" else "已关闭小窗输入法",
        )
    }

    fun setNotificationTakeover(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            postMessage("通知接管需要 Android 12 及以上")
            return
        }
        updateRemoteSettings(
            transform = { it.copy(notification = enabled) },
            successMessage = if (enabled) "已开启通知接管" else "已关闭通知接管",
        )
    }

    private fun updateRemoteSettings(
        transform: (RemoteSettings) -> RemoteSettings,
        successMessage: String,
    ) {
        if (!serviceRunning) {
            postMessage("小窗服务未连接，暂时无法修改")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val updated = LuoServiceManager.updateSettings(transform)
                if (updated) LuoServiceManager.getSettings() to true
                else RemoteSettings() to false
            }
            if (result.second) {
                remoteSettings = result.first
                postMessage(successMessage)
            } else {
                serviceRunning = withContext(Dispatchers.IO) { LuoServiceManager.ping() }
                postMessage("修改失败，请重试")
            }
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
