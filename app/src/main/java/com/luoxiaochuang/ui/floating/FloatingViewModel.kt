package com.luoxiaochuang.ui.floating

import android.content.Context
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.WindowConfig
import com.luoxiaochuang.data.WindowSummary
import com.luoxiaochuang.rootless.RootlessWindowManager
import com.luoxiaochuang.room.DatabaseRepository
import com.luoxiaochuang.room.FreeFormAppsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * @author sunshine
 * @date 2022/1/6
 */
class FloatingViewModel(context: Context) {
    private val repository = DatabaseRepository(context)
    private val preferences = LuoPreferences(context)
    val screenWidth = preferences.screenShortPx
    val screenHeight = preferences.screenLongPx
    val screenDensityDpi = preferences.screenDensityDpi

    fun getAllFreeFormApps(): Flow<List<FreeFormAppsEntity>?> {
        return repository.getAllFreeFormAppsByFlow()
    }

    fun deleteNotInstall(notInstallList: List<FreeFormAppsEntity>) {
        repository.deleteMore(notInstallList)
    }

    fun windowConfig(): WindowConfig = preferences.windowConfig()

    /** Live freeform windows (shown or collapsed); collected by the panel. */
    fun runningWindows(): StateFlow<List<WindowSummary>> = RootlessWindowManager.windows
}
