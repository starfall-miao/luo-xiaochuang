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
