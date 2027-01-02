package com.luoxiaochuang.rootless

import android.content.Context
import android.provider.Settings
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.WindowConfig
import java.util.HashMap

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
 */
object RootlessWindowManager {
    private val windows = HashMap<String, RootlessFreeformWindow>()
    private var nextCascade = 0

    fun open(
        context: Context,
        app: AppKey,
        label: String,
        config: WindowConfig,
    ): RootlessOpenResult {
        if (!RootlessEngine.isReady()) return RootlessOpenResult.NOT_READY
        if (!Settings.canDrawOverlays(context)) return RootlessOpenResult.NO_OVERLAY_PERMISSION

        val key = "${app.packageName}/${app.activityName}/${app.userId}"
        if (windows.containsKey(key)) return RootlessOpenResult.ALREADY_OPEN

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
        val window = RootlessFreeformWindow(context.applicationContext, spec, cascade) {
            windows.remove(key)
        }
        // Register before show(), because a catastrophic failure can dismiss the window synchronously.
        windows[key] = window
        if (!window.show()) {
            windows.remove(key)
            return RootlessOpenResult.FAILED
        }
        nextCascade = (nextCascade + 1) % 5
        return RootlessOpenResult.STARTED
    }

    fun openWindowCount(): Int = windows.size
}
