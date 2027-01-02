package com.luoxiaochuang.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.service.KeepAliveService
import com.luoxiaochuang.service.SidebarService

/**
 * 开机 / 应用更新后按用户开关恢复后台能力。bootAutoStart() 是总开关：
 *  - 关闭时开机不拉起任何服务；
 *  - 开启时恢复侧边栏手柄（[SidebarService.sync] 还会检查悬浮窗权限与侧边栏开关），
 *    若 keepAlive() 也开启，再恢复后台保活服务并挂上下一次周期自检的闹钟。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val appContext = context.applicationContext
        runCatching {
            val preferences = LuoPreferences(appContext)
            // "Boot auto-start" is the master switch: when it is off, nothing is revived by the
            // boot / package-replaced broadcast (the user can still start the app by hand).
            if (!preferences.bootAutoStart()) return@runCatching
            SidebarService.sync(appContext)
            if (preferences.keepAlive()) {
                // Arm the watchdog alarm first so a rejected foreground start (Android 12+ still
                // allows boot broadcasts, but be defensive) is retried by the next tick.
                KeepAliveService.scheduleWakeup(appContext)
                KeepAliveService.sync(appContext)
            }
        }
    }
}
