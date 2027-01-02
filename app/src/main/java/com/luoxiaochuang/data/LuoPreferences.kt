package com.luoxiaochuang.data

import android.content.Context
import com.luoxiaochuang.LuoApp
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * All user-facing settings of 落·小窗.
 *
 * The main preference file is [LuoApp.CONFIG]. Per-app window geometry lives in a separate
 * preference file ([MEMORY_PREFS]) so "export settings" can leave runtime geometry out, like
 * Mi-Freeform's backup feature does.
 */
class LuoPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences(LuoApp.CONFIG, Context.MODE_PRIVATE)
    private val memorySp = appContext.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE)
    private val metrics = appContext.resources.displayMetrics

    val screenShortPx: Int = min(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(MIN_SIDE)
    val screenLongPx: Int = max(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(MIN_SIDE + MIN_GAP)
    val screenDensityDpi: Int = metrics.densityDpi.coerceAtLeast(120)

    private val maxWidthPx: Int = max(MIN_SIDE, min(screenShortPx - 32, screenLongPx - 32 - MIN_GAP))
    private val maxHeightPx: Int = max(MIN_SIDE + MIN_GAP, screenLongPx - 32)

    private val defaultWindow: WindowConfig = run {
        // A compact 3:4 window that renders a ~360dp-wide layout: width is 75% of the short
        // screen side (capped at 420dp for tablets), height follows 4:3, and the default density
        // is chosen so the target app gets a phone-like 360dp content width instead of being
        // squeezed by the device's native density.
        val density = metrics.density.coerceAtLeast(1f)
        val preferredWidthPx = min(screenShortPx * 0.75f, 420f * density).roundToInt()
        val width = preferredWidthPx.coerceIn(MIN_SIDE, maxWidthPx)
        val height = max((width * 4f / 3f).roundToInt(), width + MIN_GAP)
            .coerceAtMost(maxHeightPx)
        val dpi = (width * 160f / 360f).roundToInt().coerceIn(MIN_DPI, MAX_DPI)
        WindowConfig(width, height, dpi)
    }

    // ---------------------------------------------------------------------
    // Window size / DPI
    // ---------------------------------------------------------------------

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

    // ---------------------------------------------------------------------
    // Appearance
    // ---------------------------------------------------------------------

    fun themeMode(): ThemeMode {
        val stored = sp.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(stored ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    fun saveThemeMode(mode: ThemeMode) {
        sp.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    /** Dynamic Material You color; off by default so the FlClash-style palette is deterministic. */
    fun dynamicColor(): Boolean = sp.getBoolean(KEY_DYNAMIC_COLOR, false)

    fun saveDynamicColor(enabled: Boolean) {
        sp.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    /** Accent seed colour (ARGB int). Default is FlClash's own red. */
    fun themeColor(): Int = sp.getInt(KEY_THEME_COLOR, DEFAULT_THEME_COLOR)

    fun saveThemeColor(color: Int) {
        sp.edit().putInt(KEY_THEME_COLOR, color).apply()
    }

    fun pureBlack(): Boolean = sp.getBoolean(KEY_PURE_BLACK, false)

    fun savePureBlack(enabled: Boolean) {
        sp.edit().putBoolean(KEY_PURE_BLACK, enabled).apply()
    }

    /** Floating pill bottom bar (FlClash style) vs docked bar. */
    fun floatingNavBar(): Boolean = sp.getBoolean(KEY_FLOATING_NAV, true)

    fun saveFloatingNavBar(enabled: Boolean) {
        sp.edit().putBoolean(KEY_FLOATING_NAV, enabled).apply()
    }

    // ---------------------------------------------------------------------
    // Window appearance and placement
    // ---------------------------------------------------------------------

    fun windowCornerRadiusDp(): Int = sp.getInt(KEY_WINDOW_CORNER, 20).coerceIn(0, 36)

    fun saveWindowCornerRadiusDp(value: Int) {
        sp.edit().putInt(KEY_WINDOW_CORNER, value.coerceIn(0, 36)).apply()
    }

    /** 1f = opaque, 0.4f = quite transparent. */
    fun windowOpacity(): Float = sp.getFloat(KEY_WINDOW_OPACITY, 1f).coerceIn(0.4f, 1f)

    fun saveWindowOpacity(value: Float) {
        sp.edit().putFloat(KEY_WINDOW_OPACITY, value.coerceIn(0.4f, 1f)).apply()
    }

    fun windowPlacement(): WindowPlacement =
        WindowPlacement.fromId(sp.getInt(KEY_WINDOW_PLACEMENT, WindowPlacement.CASCADE.id))

    fun saveWindowPlacement(placement: WindowPlacement) {
        sp.edit().putInt(KEY_WINDOW_PLACEMENT, placement.id).apply()
    }

    // ---------------------------------------------------------------------
    // Top bar actions / gestures / collapse
    // ---------------------------------------------------------------------

    fun topBarAction(slot: Int): WindowAction {
        if (slot !in 0..2) return WindowAction.NONE
        return WindowAction.fromId(
            sp.getInt("$KEY_TOP_BAR_SLOT$slot", WindowAction.defaultForSlot(slot).id),
        )
    }

    fun saveTopBarAction(slot: Int, action: WindowAction) {
        if (slot !in 0..2) return
        sp.edit().putInt("$KEY_TOP_BAR_SLOT$slot", action.id).apply()
    }

    fun bottomDoubleTapAction(): WindowAction =
        WindowAction.fromId(sp.getInt(KEY_BOTTOM_DOUBLE_TAP, WindowAction.ROTATE.id))

    fun saveBottomDoubleTapAction(action: WindowAction) {
        sp.edit().putInt(KEY_BOTTOM_DOUBLE_TAP, action.id).apply()
    }

    /** Bottom-bar dot handles; defaults to free scaling, matching the maintained 2.5 fork. */
    fun dotScaleMode(): ScaleMode =
        ScaleMode.fromId(sp.getInt(KEY_DOT_SCALE_MODE, ScaleMode.FREE.id))

    fun saveDotScaleMode(mode: ScaleMode) {
        sp.edit().putInt(KEY_DOT_SCALE_MODE, mode.id).apply()
    }

    /** Left/right side handles; defaults to proportional scaling. */
    fun cornerScaleMode(): ScaleMode =
        ScaleMode.fromId(sp.getInt(KEY_CORNER_SCALE_MODE, ScaleMode.PROPORTIONAL.id))

    fun saveCornerScaleMode(mode: ScaleMode) {
        sp.edit().putInt(KEY_CORNER_SCALE_MODE, mode.id).apply()
    }

    fun minimizeMode(): MinimizeMode =
        MinimizeMode.fromId(sp.getInt(KEY_MINIMIZE_MODE, MinimizeMode.MINI_BALL.id))

    fun saveMinimizeMode(mode: MinimizeMode) {
        sp.edit().putInt(KEY_MINIMIZE_MODE, mode.id).apply()
    }

    fun miniBallSizeDp(): Int = sp.getInt(KEY_MINIBALL_SIZE, 48).coerceIn(32, 96)

    fun saveMiniBallSizeDp(value: Int) {
        sp.edit().putInt(KEY_MINIBALL_SIZE, value.coerceIn(32, 96)).apply()
    }

    /** Transparency 0..10 (larger = more transparent), matching the original slider. */
    fun miniBallTransparency(): Int = sp.getInt(KEY_MINIBALL_ALPHA, 5).coerceIn(0, 10)

    fun saveMiniBallTransparency(value: Int) {
        sp.edit().putInt(KEY_MINIBALL_ALPHA, value.coerceIn(0, 10)).apply()
    }

    // ---------------------------------------------------------------------
    // Background keep-alive / boot auto-start
    // ---------------------------------------------------------------------

    fun bootAutoStart(): Boolean = sp.getBoolean(KEY_BOOT_AUTO_START, true)

    fun saveBootAutoStart(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BOOT_AUTO_START, enabled).apply()
    }

    fun keepAlive(): Boolean = sp.getBoolean(KEY_KEEP_ALIVE, true)

    fun saveKeepAlive(enabled: Boolean) {
        sp.edit().putBoolean(KEY_KEEP_ALIVE, enabled).apply()
    }

    // ---------------------------------------------------------------------
    // Per-app window geometry memory
    // ---------------------------------------------------------------------

    fun windowMemory(key: String): WindowMemory? {
        val raw = memorySp.getString(MEMORY_PREFIX + key, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            WindowMemory(
                x = json.getInt("x"),
                y = json.getInt("y"),
                widthPx = json.getInt("w"),
                heightPx = json.getInt("h"),
                densityDpi = json.optInt("d", 0),
            )
        }.getOrNull()
    }

    fun saveWindowMemory(key: String, memory: WindowMemory) {
        val json = JSONObject()
            .put("x", memory.x)
            .put("y", memory.y)
            .put("w", memory.widthPx)
            .put("h", memory.heightPx)
            .put("d", memory.densityDpi)
        memorySp.edit().putString(MEMORY_PREFIX + key, json.toString()).apply()
    }

    fun clearWindowMemories() {
        memorySp.edit().clear().apply()
    }

    // ---------------------------------------------------------------------
    // Global sidebar handle
    // ---------------------------------------------------------------------

    fun sidebarEnabled(): Boolean = sp.getBoolean(KEY_SIDEBAR_ENABLED, true)

    fun saveSidebarEnabled(enabled: Boolean) {
        sp.edit().putBoolean(KEY_SIDEBAR_ENABLED, enabled).apply()
    }

    /** -1 = left edge, 1 = right edge. */
    fun sidebarSide(): Int = if (sp.getInt(KEY_SIDEBAR_SIDE, 1) < 0) -1 else 1

    fun saveSidebarSide(side: Int) {
        sp.edit().putInt(KEY_SIDEBAR_SIDE, if (side < 0) -1 else 1).apply()
    }

    fun sidebarLengthDp(): Int = sp.getInt(KEY_SIDEBAR_LENGTH, 64).coerceIn(24, 480)

    fun saveSidebarLengthDp(value: Int) {
        sp.edit().putInt(KEY_SIDEBAR_LENGTH, value.coerceIn(24, 480)).apply()
    }

    fun sidebarWidthDp(): Int = sp.getInt(KEY_SIDEBAR_WIDTH, 10).coerceIn(2, 48)

    fun saveSidebarWidthDp(value: Int) {
        sp.edit().putInt(KEY_SIDEBAR_WIDTH, value.coerceIn(2, 48)).apply()
    }

    fun sidebarPosXDp(): Int = sp.getInt(KEY_SIDEBAR_POS_X, 0).coerceIn(0, 240)

    fun saveSidebarPosXDp(value: Int) {
        sp.edit().putInt(KEY_SIDEBAR_POS_X, value.coerceIn(0, 240)).apply()
    }

    fun sidebarPosYDp(): Int = sp.getInt(KEY_SIDEBAR_POS_Y, 0).coerceIn(-480, 480)

    fun saveSidebarPosYDp(value: Int) {
        sp.edit().putInt(KEY_SIDEBAR_POS_Y, value.coerceIn(-480, 480)).apply()
    }

    fun sidebarLockX(): Boolean = sp.getBoolean(KEY_SIDEBAR_LOCK_X, true)

    fun saveSidebarLockX(locked: Boolean) {
        sp.edit().putBoolean(KEY_SIDEBAR_LOCK_X, locked).apply()
    }

    fun sidebarLockY(): Boolean = sp.getBoolean(KEY_SIDEBAR_LOCK_Y, false)

    fun saveSidebarLockY(locked: Boolean) {
        sp.edit().putBoolean(KEY_SIDEBAR_LOCK_Y, locked).apply()
    }

    /** Transparency 0..10 (larger = more transparent). */
    fun sidebarTransparency(): Int = sp.getInt(KEY_SIDEBAR_ALPHA, 3).coerceIn(0, 10)

    fun saveSidebarTransparency(value: Int) {
        sp.edit().putInt(KEY_SIDEBAR_ALPHA, value.coerceIn(0, 10)).apply()
    }

    // ---------------------------------------------------------------------
    // Notification takeover
    // ---------------------------------------------------------------------

    fun notifyTakeoverEnabled(): Boolean = sp.getBoolean(KEY_NOTIFY_TAKEOVER, false)

    fun saveNotifyTakeoverEnabled(enabled: Boolean) {
        sp.edit().putBoolean(KEY_NOTIFY_TAKEOVER, enabled).apply()
    }

    fun notifyPackages(): Set<String> =
        sp.getStringSet(KEY_NOTIFY_APPS, emptySet()).orEmpty().toSet()

    fun saveNotifyPackages(packages: Set<String>) {
        sp.edit().putStringSet(KEY_NOTIFY_APPS, packages.toSet()).apply()
    }

    fun setNotifyPackage(packageName: String, enabled: Boolean) {
        val current = notifyPackages().toMutableSet()
        if (enabled) current.add(packageName) else current.remove(packageName)
        saveNotifyPackages(current)
    }

    // ---------------------------------------------------------------------
    // Reset / migration helpers
    // ---------------------------------------------------------------------

    /** Restores every setting to its default and forgets remembered window geometry. */
    fun resetToDefaults() {
        sp.edit().clear().apply()
        memorySp.edit().clear().apply()
    }

    companion object {
        const val MIN_SIDE = 240
        const val MIN_GAP = 120
        const val MIN_DPI = 160
        const val MAX_DPI = 640

        const val DEFAULT_THEME_COLOR = 0xFFF44847.toInt()

        const val KEY_WIDTH = "freeform_width"
        const val KEY_HEIGHT = "freeform_height"
        const val KEY_DPI = "freeform_dpi"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_THEME_COLOR = "theme_color"
        const val KEY_PURE_BLACK = "pure_black"
        const val KEY_FLOATING_NAV = "floating_nav_bar"
        const val KEY_WINDOW_CORNER = "window_corner_radius"
        const val KEY_WINDOW_OPACITY = "window_opacity"
        const val KEY_WINDOW_PLACEMENT = "window_placement"
        const val KEY_TOP_BAR_SLOT = "top_bar_slot"
        const val KEY_BOTTOM_DOUBLE_TAP = "bottom_double_tap_action"
        const val KEY_DOT_SCALE_MODE = "dot_scale_mode"
        const val KEY_CORNER_SCALE_MODE = "corner_scale_mode"
        const val KEY_MINIMIZE_MODE = "minimize_mode"
        const val KEY_MINIBALL_SIZE = "miniball_size_dp"
        const val KEY_MINIBALL_ALPHA = "miniball_alpha"
        const val KEY_SIDEBAR_ENABLED = "show_floating"
        const val KEY_SIDEBAR_SIDE = "floating_position_x"
        const val KEY_SIDEBAR_LENGTH = "sidebar_length_dp"
        const val KEY_SIDEBAR_WIDTH = "sidebar_width_dp"
        const val KEY_SIDEBAR_POS_X = "sidebar_pos_x_dp"
        const val KEY_SIDEBAR_POS_Y = "sidebar_pos_y_dp"
        const val KEY_SIDEBAR_LOCK_X = "sidebar_lock_x"
        const val KEY_SIDEBAR_LOCK_Y = "sidebar_lock_y"
        const val KEY_SIDEBAR_ALPHA = "floating_alpha"
        const val KEY_NOTIFY_TAKEOVER = "notify_freeform"
        const val KEY_NOTIFY_APPS = "notify_freeform_apps"
        const val KEY_BOOT_AUTO_START = "boot_auto_start"
        const val KEY_KEEP_ALIVE = "keep_alive"

        const val MEMORY_PREFS = "luo_window_memory"
        private const val MEMORY_PREFIX = "win:"
    }
}
