package com.luoxiaochuang.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.service.KeepAliveService
import com.luoxiaochuang.service.SidebarService

/**
 * AlarmManager 周期自检的落点：进程还活着就只是刷新一次保活/侧边栏服务，进程被回收后则由这次
 * 唤醒重新拉起。Android 12+ 若系统拒绝后台启动前台服务，[KeepAliveService.sync] 内部会吞掉异常，
 * 不影响下一次自检。
 */
class KeepAliveReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TICK) return
        val appContext = context.applicationContext
        runCatching {
            val preferences = LuoPreferences(appContext)
            if (preferences.keepAlive()) {
                KeepAliveService.sync(appContext)
                if (preferences.sidebarEnabled()) {
                    SidebarService.sync(appContext)
                }
                // Re-arm for the next interval; the alarm above is one-shot by design.
                KeepAliveService.scheduleWakeup(appContext)
            } else {
                KeepAliveService.cancelWakeup(appContext)
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.luoxiaochuang.action.KEEP_ALIVE_TICK"
    }
}
