package com.luoxiaochuang.ui.main

import android.app.Application
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luoxiaochuang.data.AppCatalog
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.data.MinimizeMode
import com.luoxiaochuang.data.ScaleMode
import com.luoxiaochuang.data.SettingsBackup
import com.luoxiaochuang.data.ThemeMode
import com.luoxiaochuang.data.WindowAction
import com.luoxiaochuang.data.WindowConfig
import com.luoxiaochuang.data.WindowPlacement
import com.luoxiaochuang.data.WindowSummary
import com.luoxiaochuang.room.DatabaseRepository
import com.luoxiaochuang.rootless.RootlessEngine
import com.luoxiaochuang.rootless.RootlessOpenResult
import com.luoxiaochuang.rootless.RootlessState
import com.luoxiaochuang.rootless.RootlessWindowManager
import com.luoxiaochuang.service.KeepAliveService
import com.luoxiaochuang.service.SidebarService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DatabaseRepository(application)
    private var preferences = LuoPreferences(application)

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

    // Appearance / personalization
    var themeColor by mutableIntStateOf(preferences.themeColor())
        private set
    var pureBlack by mutableStateOf(preferences.pureBlack())
        private set
    var floatingNavBar by mutableStateOf(preferences.floatingNavBar())
        private set
    var windowCornerRadiusDp by mutableIntStateOf(preferences.windowCornerRadiusDp())
        private set
    var windowOpacity by mutableStateOf(preferences.windowOpacity())
        private set

    // Window behaviour
    var windowPlacement by mutableStateOf(preferences.windowPlacement())
        private set
    var topBarActions by mutableStateOf(
        List(3) { preferences.topBarAction(it) },
    )
        private set
    var bottomDoubleTap by mutableStateOf(preferences.bottomDoubleTapAction())
        private set
    var dotScaleMode by mutableStateOf(preferences.dotScaleMode())
        private set
    var cornerScaleMode by mutableStateOf(preferences.cornerScaleMode())
        private set
    var minimizeMode by mutableStateOf(preferences.minimizeMode())
        private set
    var miniBallSizeDp by mutableIntStateOf(preferences.miniBallSizeDp())
        private set
    var miniBallTransparency by mutableIntStateOf(preferences.miniBallTransparency())
        private set

    // Global sidebar
    var sidebarEnabled by mutableStateOf(preferences.sidebarEnabled())
        private set
    var sidebarSide by mutableIntStateOf(preferences.sidebarSide())
        private set
    var sidebarLengthDp by mutableIntStateOf(preferences.sidebarLengthDp())
        private set
    var sidebarWidthDp by mutableIntStateOf(preferences.sidebarWidthDp())
        private set
    var sidebarPosXDp by mutableIntStateOf(preferences.sidebarPosXDp())
        private set
    var sidebarPosYDp by mutableIntStateOf(preferences.sidebarPosYDp())
        private set
    var sidebarLockX by mutableStateOf(preferences.sidebarLockX())
        private set
    var sidebarLockY by mutableStateOf(preferences.sidebarLockY())
        private set
    var sidebarTransparency by mutableIntStateOf(preferences.sidebarTransparency())
        private set

    // Notification takeover
    var notifyTakeover by mutableStateOf(preferences.notifyTakeoverEnabled())
        private set
    var notifyPackages by mutableStateOf(preferences.notifyPackages())
        private set
    var notificationAccessGranted by mutableStateOf(false)
        private set

    // Live freeform windows (shown or collapsed)
    var runningWindows by mutableStateOf<List<WindowSummary>>(emptyList())
        private set

    // Background survival
    var bootAutoStart by mutableStateOf(preferences.bootAutoStart())
        private set
    var keepAlive by mutableStateOf(preferences.keepAlive())
        private set
    var batteryOptimizationIgnored by mutableStateOf(false)
        private set

    private val _permissionRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val permissionRequests: SharedFlow<String> = _permissionRequests.asSharedFlow()
    private var notificationPermissionAsked = false

    val enabledApps: List<MiniApp>
        get() = apps.filter { it.key in selectedKeys }

    val runningWindowCount: Int
        get() = runningWindows.size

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
        viewModelScope.launch {
            RootlessWindowManager.windows.collect { runningWindows = it }
        }
        loadApps()
        refreshEngine(silent = true)
        refreshNotificationAccess()
        syncSidebarService()
        refreshBatteryOptimizationStatus()
        syncKeepAliveService()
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

    /** Called whenever the hosting activity resumes. */
    fun onResume() {
        refreshEngine(silent = true)
        refreshNotificationAccess()
        syncSidebarService()
        refreshBatteryOptimizationStatus()
        syncKeepAliveService()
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

    // ---------------------------------------------------------------------
    // Personalization
    // ---------------------------------------------------------------------

    fun changeThemeColor(color: Int) {
        themeColor = color
        dynamicColor = false
        preferences.saveThemeColor(color)
        preferences.saveDynamicColor(false)
    }

    fun changePureBlack(enabled: Boolean) {
        pureBlack = enabled
        preferences.savePureBlack(enabled)
    }

    fun changeFloatingNavBar(enabled: Boolean) {
        floatingNavBar = enabled
        preferences.saveFloatingNavBar(enabled)
    }

    fun updateWindowCornerRadiusDp(value: Int) {
        val coerced = value.coerceIn(0, 36)
        windowCornerRadiusDp = coerced
        preferences.saveWindowCornerRadiusDp(coerced)
    }

    fun updateWindowOpacity(value: Float) {
        val coerced = value.coerceIn(0.4f, 1f)
        windowOpacity = coerced
        preferences.saveWindowOpacity(coerced)
    }

    // ---------------------------------------------------------------------
    // Window behaviour
    // ---------------------------------------------------------------------

    fun updateWindowPlacement(placement: WindowPlacement) {
        windowPlacement = placement
        preferences.saveWindowPlacement(placement)
    }

    fun setTopBarAction(slot: Int, action: WindowAction) {
        if (slot !in 0..2) return
        preferences.saveTopBarAction(slot, action)
        topBarActions = List(3) { preferences.topBarAction(it) }
    }

    fun setBottomDoubleTapAction(action: WindowAction) {
        bottomDoubleTap = action
        preferences.saveBottomDoubleTapAction(action)
    }

    fun updateDotScaleMode(mode: ScaleMode) {
        dotScaleMode = mode
        preferences.saveDotScaleMode(mode)
    }

    fun updateCornerScaleMode(mode: ScaleMode) {
        cornerScaleMode = mode
        preferences.saveCornerScaleMode(mode)
    }

    fun updateMinimizeMode(mode: MinimizeMode) {
        minimizeMode = mode
        preferences.saveMinimizeMode(mode)
    }

    fun updateMiniBallSizeDp(value: Int) {
        val coerced = value.coerceIn(32, 96)
        miniBallSizeDp = coerced
        preferences.saveMiniBallSizeDp(coerced)
    }

    fun updateMiniBallTransparency(value: Int) {
        val coerced = value.coerceIn(0, 10)
        miniBallTransparency = coerced
        preferences.saveMiniBallTransparency(coerced)
    }

    // ---------------------------------------------------------------------
    // Global sidebar
    // ---------------------------------------------------------------------

    fun updateSidebarEnabled(enabled: Boolean) {
        sidebarEnabled = enabled
        preferences.saveSidebarEnabled(enabled)
        if (enabled && !overlayGranted) {
            postMessage("已开启全局侧边栏，还需授予「显示在其他应用上层」权限")
        }
        if (enabled) requestNotificationPermissionIfNeeded()
        syncSidebarService()
    }

    fun updateSidebarSide(side: Int) {
        val normalized = if (side < 0) -1 else 1
        sidebarSide = normalized
        preferences.saveSidebarSide(normalized)
    }

    fun updateSidebarLengthDp(value: Int) {
        val coerced = value.coerceIn(24, 480)
        sidebarLengthDp = coerced
        preferences.saveSidebarLengthDp(coerced)
    }

    fun updateSidebarWidthDp(value: Int) {
        val coerced = value.coerceIn(2, 48)
        sidebarWidthDp = coerced
        preferences.saveSidebarWidthDp(coerced)
    }

    fun updateSidebarPosXDp(value: Int) {
        val coerced = value.coerceIn(0, 240)
        sidebarPosXDp = coerced
        preferences.saveSidebarPosXDp(coerced)
    }

    fun updateSidebarPosYDp(value: Int) {
        val coerced = value.coerceIn(-480, 480)
        sidebarPosYDp = coerced
        preferences.saveSidebarPosYDp(coerced)
    }

    fun updateSidebarLockX(locked: Boolean) {
        sidebarLockX = locked
        preferences.saveSidebarLockX(locked)
    }

    fun updateSidebarLockY(locked: Boolean) {
        sidebarLockY = locked
        preferences.saveSidebarLockY(locked)
    }

    fun updateSidebarTransparency(value: Int) {
        val coerced = value.coerceIn(0, 10)
        sidebarTransparency = coerced
        preferences.saveSidebarTransparency(coerced)
    }

    /** Starts or stops the foreground sidebar handle service according to the current settings. */
    fun syncSidebarService() {
        runCatching { SidebarService.sync(getApplication<Application>()) }
    }

    // ---------------------------------------------------------------------
    // Boot auto-start / background keep-alive
    // ---------------------------------------------------------------------

    fun updateBootAutoStart(enabled: Boolean) {
        bootAutoStart = enabled
        preferences.saveBootAutoStart(enabled)
    }

    fun updateKeepAlive(enabled: Boolean) {
        keepAlive = enabled
        preferences.saveKeepAlive(enabled)
        if (enabled) requestNotificationPermissionIfNeeded()
        syncKeepAliveService()
    }

    fun syncKeepAliveService() {
        runCatching { KeepAliveService.sync(getApplication<Application>()) }
    }

    fun refreshBatteryOptimizationStatus() {
        batteryOptimizationIgnored = runCatching {
            val app = getApplication<Application>()
            val powerManager = app.getSystemService(PowerManager::class.java)
            powerManager.isIgnoringBatteryOptimizations(app.packageName)
        }.getOrDefault(false)
    }

    fun requestIgnoreBatteryOptimization() {
        val app = getApplication<Application>()
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { postMessage("无法打开电池优化设置，请到系统设置中手动允许后台运行") }
    }

    // ---------------------------------------------------------------------
    // Notification takeover
    // ---------------------------------------------------------------------

    fun refreshNotificationAccess() {
        notificationAccessGranted = runCatching {
            val app = getApplication<Application>()
            NotificationManagerCompat.getEnabledListenerPackages(app).contains(app.packageName)
        }.getOrDefault(false)
        if (notificationAccessGranted && notifyTakeover) requestNotificationPermissionIfNeeded()
    }

    fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { getApplication<Application>().startActivity(intent) }
            .onFailure { postMessage("无法打开通知使用权页面，请到系统设置中手动开启") }
    }

    fun setNotifyTakeoverEnabled(enabled: Boolean) {
        notifyTakeover = enabled
        preferences.saveNotifyTakeoverEnabled(enabled)
        refreshNotificationAccess()
        if (enabled && !notificationAccessGranted) {
            postMessage("已开启通知接管，还需允许「通知使用权」")
            openNotificationAccessSettings()
        } else if (enabled) {
            requestNotificationPermissionIfNeeded()
        }
    }

    /** Asks the hosting activity for POST_NOTIFICATIONS once, only after an explicit opt-in. */
    private fun requestNotificationPermissionIfNeeded() {
        if (notificationPermissionAsked || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val app = getApplication<Application>()
        val granted = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        notificationPermissionAsked = true
        _permissionRequests.tryEmit(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun setNotifyPackage(packageName: String, enabled: Boolean) {
        preferences.setNotifyPackage(packageName, enabled)
        notifyPackages = preferences.notifyPackages()
    }

    fun toggleNotifyPackage(packageName: String) {
        setNotifyPackage(packageName, packageName !in notifyPackages)
    }

    // ---------------------------------------------------------------------
    // Backup / restore / reset
    // ---------------------------------------------------------------------

    fun exportSettings(uri: Uri) {
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            val exported = withContext(Dispatchers.IO) {
                SettingsBackup.export(appContext, uri)
            }
            postMessage(if (exported) "设置已导出" else "导出失败，请重试")
        }
    }

    fun importSettings(uri: Uri) {
        val appContext = getApplication<Application>()
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                SettingsBackup.import(appContext, uri)
            }
            if (imported) {
                loadPreferencesFromStore()
                refreshEngine(silent = true)
                refreshNotificationAccess()
                syncSidebarService()
                postMessage("设置已恢复")
            } else {
                postMessage("恢复失败，备份文件无效")
            }
        }
    }

    fun resetAllSettings() {
        preferences.resetToDefaults()
        loadPreferencesFromStore()
        refreshNotificationAccess()
        syncSidebarService()
        refreshBatteryOptimizationStatus()
        syncKeepAliveService()
        postMessage("已恢复默认设置（快捷应用列表保留）")
    }

    private fun loadPreferencesFromStore() {
        preferences = LuoPreferences(getApplication())
        windowConfig = preferences.windowConfig()
        themeMode = preferences.themeMode()
        dynamicColor = preferences.dynamicColor()
        themeColor = preferences.themeColor()
        pureBlack = preferences.pureBlack()
        floatingNavBar = preferences.floatingNavBar()
        windowCornerRadiusDp = preferences.windowCornerRadiusDp()
        windowOpacity = preferences.windowOpacity()
        windowPlacement = preferences.windowPlacement()
        topBarActions = List(3) { preferences.topBarAction(it) }
        bottomDoubleTap = preferences.bottomDoubleTapAction()
        dotScaleMode = preferences.dotScaleMode()
        cornerScaleMode = preferences.cornerScaleMode()
        minimizeMode = preferences.minimizeMode()
        miniBallSizeDp = preferences.miniBallSizeDp()
        miniBallTransparency = preferences.miniBallTransparency()
        sidebarEnabled = preferences.sidebarEnabled()
        sidebarSide = preferences.sidebarSide()
        sidebarLengthDp = preferences.sidebarLengthDp()
        sidebarWidthDp = preferences.sidebarWidthDp()
        sidebarPosXDp = preferences.sidebarPosXDp()
        sidebarPosYDp = preferences.sidebarPosYDp()
        sidebarLockX = preferences.sidebarLockX()
        sidebarLockY = preferences.sidebarLockY()
        sidebarTransparency = preferences.sidebarTransparency()
        notifyTakeover = preferences.notifyTakeoverEnabled()
        notifyPackages = preferences.notifyPackages()
        bootAutoStart = preferences.bootAutoStart()
        keepAlive = preferences.keepAlive()
    }
}
