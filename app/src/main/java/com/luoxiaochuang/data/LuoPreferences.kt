package com.luoxiaochuang.data

import android.content.Context
import com.luoxiaochuang.LuoApp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class LuoPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences(LuoApp.CONFIG, Context.MODE_PRIVATE)
    private val metrics = appContext.resources.displayMetrics

    val screenShortPx: Int = min(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(MIN_SIDE)
    val screenLongPx: Int = max(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(MIN_SIDE + MIN_GAP)
    val screenDensityDpi: Int = metrics.densityDpi.coerceAtLeast(120)

    private val maxWidthPx: Int = max(MIN_SIDE, min(screenShortPx - 32, screenLongPx - 32 - MIN_GAP))
    private val maxHeightPx: Int = max(MIN_SIDE + MIN_GAP, screenLongPx - 32)

    private val defaultWindow: WindowConfig = run {
        val width = (screenShortPx * 0.8f).roundToInt().coerceIn(MIN_SIDE, maxWidthPx)
        val height = max((screenLongPx * 0.5f).roundToInt(), width + MIN_GAP)
            .coerceAtMost(maxHeightPx)
        WindowConfig(width, height, screenDensityDpi.coerceIn(MIN_DPI, MAX_DPI))
    }

    fun windowConfig(): WindowConfig {
        val width = sp.getInt(KEY_WIDTH, defaultWindow.widthPx).coerceIn(MIN_SIDE, maxWidthPx)
        val height = sp.getInt(KEY_HEIGHT, defaultWindow.heightPx)
            .coerceIn(min(maxHeightPx, width + MIN_GAP), maxHeightPx)
        val dpi = sp.getInt(KEY_DPI, defaultWindow.densityDpi).coerceIn(MIN_DPI, MAX_DPI)
        return WindowConfig(width, height, dpi)
    }

    fun saveWindowConfig(config: WindowConfig) {
        val width = config.widthPx.coerceIn(MIN_SIDE, maxWidthPx)
        val height = config.heightPx.coerceIn(min(maxHeightPx, width + MIN_GAP), maxHeightPx)
        sp.edit()
            .putInt(KEY_WIDTH, width)
            .putInt(KEY_HEIGHT, height)
            .putInt(KEY_DPI, config.densityDpi.coerceIn(MIN_DPI, MAX_DPI))
            .apply()
    }

    fun resetWindowConfig(): WindowConfig = defaultWindow

    fun themeMode(): ThemeMode {
        val stored = sp.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(stored ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    fun saveThemeMode(mode: ThemeMode) {
        sp.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun dynamicColor(): Boolean = sp.getBoolean(KEY_DYNAMIC_COLOR, true)

    fun saveDynamicColor(enabled: Boolean) {
        sp.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    companion object {
        const val MIN_SIDE = 240
        const val MIN_GAP = 120
        const val MIN_DPI = 160
        const val MAX_DPI = 640

        const val KEY_WIDTH = "freeform_width"
        const val KEY_HEIGHT = "freeform_height"
        const val KEY_DPI = "freeform_dpi"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }
}
