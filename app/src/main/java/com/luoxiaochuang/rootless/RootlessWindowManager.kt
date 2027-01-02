package com.luoxiaochuang.rootless

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.WindowConfig
import com.luoxiaochuang.data.WindowSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.LinkedHashMap

enum class RootlessOpenResult {
    STARTED,
    ALREADY_OPEN,
    NOT_READY,
    NO_OVERLAY_PERMISSION,
    FAILED,
}

class RootlessWindowSpec(
    val key: String,
    val packageName: String,
    val activityName: String,
    val userId: Int,
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
)

/**
 * Owns the app-side overlay windows. All methods are called on the main thread.
 *
 * [windows] is the public snapshot consumed by the sidebar / dashboard / MainViewModel. It lists
 * every live window, including collapsed ones (collapsed = true for both SIDEBAR and MINI_BALL),
 * and is republished whenever a window is shown, collapsed, restored or closed.
 */
object RootlessWindowManager {
    private val entries = LinkedHashMap<String, RootlessFreeformWindow>()
    private var nextCascade = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _windows = MutableStateFlow<List<WindowSummary>>(emptyList())
    val windows: StateFlow<List<WindowSummary>> = _windows.asStateFlow()

    fun open(
        context: Context,
        app: AppKey,
        label: String,
        config: WindowConfig,
    ): RootlessOpenResult {
        if (!RootlessEngine.isReady()) return RootlessOpenResult.NOT_READY
        if (!Settings.canDrawOverlays(context)) return RootlessOpenResult.NO_OVERLAY_PERMISSION

        val key = "${app.packageName}/${app.activityName}/${app.userId}"
        val existing = entries[key]
        if (existing != null && !existing.isClosed) {
            // A collapsed window (sidebar or ball) is brought back automatically.
            if (existing.isCollapsed) existing.restore()
            return RootlessOpenResult.ALREADY_OPEN
        }
        if (existing != null) entries.remove(key)

        val spec = RootlessWindowSpec(
            key = key,
            packageName = app.packageName,
            activityName = app.activityName,
            userId = app.userId,
            label = label,
            widthPx = config.widthPx,
            heightPx = config.heightPx,
            densityDpi = config.densityDpi,
        )
        val cascade = nextCascade
        val window = RootlessFreeformWindow(
            context = context.applicationContext,
            spec = spec,
            cascade = cascade,
            onDismissed = { onWindowDismissed(key) },
            onStateChanged = { publishWindows() },
        )
        // Register before show(), because a catastrophic failure can dismiss the window synchronously.
        entries[key] = window
        if (!window.show()) {
            if (entries[key] === window) entries.remove(key)
            publishWindows()
            return RootlessOpenResult.FAILED
        }
        nextCascade = (nextCascade + 1) % 5
        publishWindows()
        return RootlessOpenResult.STARTED
    }

    /**
     * Opens a package without the caller having to know its launcher activity. The main launcher
     * activity is resolved for [userId] through LauncherApps (falling back to PackageManager's
     * launch intent); the app label comes from the resolved activity/application info.
     */
    fun openPackage(
        context: Context,
        packageName: String,
        userId: Int = 0,
        config: WindowConfig? = null,
    ): RootlessOpenResult {
        if (!RootlessEngine.isReady()) return RootlessOpenResult.NOT_READY
        if (!Settings.canDrawOverlays(context)) return RootlessOpenResult.NO_OVERLAY_PERMISSION

        val existing = entries.values.firstOrNull {
            it.spec.packageName == packageName && it.spec.userId == userId && !it.isClosed
        }
        if (existing != null) {
            if (existing.isCollapsed) existing.restore()
            return RootlessOpenResult.ALREADY_OPEN
        }

        val resolved = resolveLaunchable(context, packageName, userId)
        if (resolved == null) {
            RootlessEngine.appendLog("打开失败：无法解析启动入口 $packageName（user $userId）")
            return RootlessOpenResult.FAILED
        }
        val app = AppKey(resolved.packageName, resolved.activityName, userId)
        val windowConfig = config ?: LuoPreferences(context).windowConfig()
        return open(context, app, resolved.label, windowConfig)
    }

    /**
     * Brings a collapsed window back. Returns true when the window is visible afterwards.
     * A running (not collapsed) window is reported as restored.
     */
    fun restore(key: String): Boolean {
        val window = entries[key] ?: return false
        if (window.isClosed) {
            entries.remove(key)
            publishWindows()
            return false
        }
        if (!window.isCollapsed) return true
        val restored = window.restore()
        if (restored) publishWindows()
        return restored
    }

    /** Closes one window: overlay, virtual display, surfaces, mini ball and its map entry. */
    fun close(key: String) {
        val window = entries.remove(key) ?: return
        publishWindows()
        runCatching { window.close() }
            .onFailure {
                RootlessEngine.appendLog(
                    "关闭小窗失败：${it.message ?: it.javaClass.simpleName}",
                )
            }
    }

    fun closeAll() {
        val snapshot = entries.values.toList()
        entries.clear()
        publishWindows()
        snapshot.forEach { window ->
            runCatching { window.close() }
                .onFailure {
                    RootlessEngine.appendLog(
                        "关闭小窗失败：${it.message ?: it.javaClass.simpleName}",
                    )
                }
        }
    }

    fun windowCount(): Int = entries.size

    /** Kept for callers of the original 0.2.0 API. */
    fun openWindowCount(): Int = windowCount()

    private fun onWindowDismissed(key: String) {
        val current = entries[key]
        // Only the window that is actually closed may remove the entry; a late callback from a
        // previous instance must not drop a newly opened window with the same key.
        if (current != null && current.isClosed) entries.remove(key)
        publishWindows()
    }

    private fun publishWindows() {
        val snapshot = entries.values.map { it.summary }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            _windows.value = snapshot
        } else {
            mainHandler.post { _windows.value = snapshot }
        }
    }

    private fun resolveLaunchable(context: Context, packageName: String, userId: Int): ResolvedLaunch? {
        val packageManager = context.packageManager
        val launcherApps = runCatching { context.getSystemService(LauncherApps::class.java) }.getOrNull()
        val user = RootlessUserHandle.resolve(context, userId)

        if (launcherApps != null && user != null) {
            val appInfo = runCatching {
                launcherApps.getApplicationInfo(packageName, 0, user)
            }.getOrNull()
            if (appInfo == null) {
                RootlessEngine.appendLog("应用未在用户 $userId 下安装：$packageName")
                return null
            }
            val appLabel = runCatching { appInfo.loadLabel(packageManager).toString() }.getOrNull()
            val activities = runCatching {
                launcherApps.getActivityList(packageName, user)
            }.getOrNull().orEmpty()
            val preferred = if (userId == 0) {
                runCatching {
                    packageManager.getLaunchIntentForPackage(packageName)?.component
                }.getOrNull()
            } else {
                null
            }
            val chosen = activities.firstOrNull {
                preferred != null && it.componentName == preferred
            } ?: activities.firstOrNull()
            if (chosen != null) {
                val component = chosen.componentName
                val label = runCatching { chosen.label?.toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: appLabel?.takeIf { it.isNotBlank() }
                    ?: packageName
                return ResolvedLaunch(component.packageName, component.className, label)
            }
            // Installed for the user but LauncherApps lists no launcher activity: try the launch intent.
            val component = runCatching {
                packageManager.getLaunchIntentForPackage(packageName)?.component
            }.getOrNull() ?: return null
            val label = appLabel?.takeIf { it.isNotBlank() } ?: packageName
            return ResolvedLaunch(component.packageName, component.className, label)
        }

        // No LauncherApps service: resolve through PackageManager for the calling user.
        val component = runCatching {
            packageManager.getLaunchIntentForPackage(packageName)?.component
        }.getOrNull() ?: return null
        val label = runCatching {
            packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
        return ResolvedLaunch(component.packageName, component.className, label)
    }

    private data class ResolvedLaunch(
        val packageName: String,
        val activityName: String,
        val label: String,
    )
}
