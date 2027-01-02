package com.luoxiaochuang.data

import android.graphics.drawable.Drawable
import androidx.annotation.Keep

@Keep
data class RemoteSettings(
    var enableSideBar: Boolean = false,
    var showImeInFreeform: Boolean = false,
    var notification: Boolean = false,
)

data class AppKey(
    val packageName: String,
    val activityName: String,
    val userId: Int,
)

data class MiniApp(
    val key: AppKey,
    val label: String,
    val icon: Drawable,
)

data class WindowConfig(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Where a newly opened freeform window is placed. */
enum class WindowPlacement(val id: Int) {
    /** Restore each app's last position/size, falling back to a cascade. */
    MEMORY(0),

    /** Cascade new windows diagonally, like the original 0.2.0 behaviour. */
    CASCADE(1),

    /** Open every new window centred on screen. */
    CENTER(2);

    companion object {
        fun fromId(id: Int): WindowPlacement = values().firstOrNull { it.id == id } ?: CASCADE
    }
}

/** Actions that can be assigned to the three top-bar slots and the bottom-bar double tap. */
enum class WindowAction(val id: Int) {
    CLOSE(0),
    FULL_SCREEN(1),
    MINIMIZE(2),
    BACK(3),
    SCREENSHOT(4),
    ROTATE(5),
    CENTER(6),
    NONE(7);

    companion object {
        val DEFAULTS = listOf(CLOSE, FULL_SCREEN, MINIMIZE)

        fun fromId(id: Int): WindowAction = values().firstOrNull { it.id == id } ?: NONE

        fun defaultForSlot(slot: Int): WindowAction = DEFAULTS.getOrElse(slot) { NONE }
    }
}

/** What happens to a freeform window after the "minimize" action. */
enum class MinimizeMode(val id: Int) {
    /** Hide the window but keep it running; it is listed in the sidebar panel. */
    SIDEBAR(0),

    /** Turn the window into a draggable floating app-icon ball. */
    MINI_BALL(1);

    companion object {
        fun fromId(id: Int): MinimizeMode = values().firstOrNull { it.id == id } ?: MINI_BALL
    }
}

/** Drag-to-scale behaviour of a resize handle. */
enum class ScaleMode(val id: Int) {
    /** Lock the width/height ratio while scaling. */
    PROPORTIONAL(0),

    /** Width and height follow the finger independently. */
    FREE(1);

    companion object {
        fun fromId(id: Int): ScaleMode = values().firstOrNull { it.id == id } ?: PROPORTIONAL
    }
}

/** Last remembered geometry for one app's window. */
data class WindowMemory(
    val x: Int,
    val y: Int,
    val widthPx: Int,
    val heightPx: Int,
    /** Per-window content scale (VirtualDisplay density). 0 = use the global window config. */
    val densityDpi: Int = 0,
)

/** A live (shown or collapsed) root-free window, used by panels and the dashboard. */
data class WindowSummary(
    val key: String,
    val packageName: String,
    val activityName: String,
    val userId: Int,
    val label: String,
    val collapsed: Boolean,
)
