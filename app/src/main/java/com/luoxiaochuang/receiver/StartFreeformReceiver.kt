package com.luoxiaochuang.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luoxiaochuang.LuoServiceManager
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.utils.Debug
import com.luoxiaochuang.utils.Logger

/**
 * 兼容旧的外部唤起方式：
 * adb shell am broadcast -a com.luoxiaochuang.start_freeform \
 *   --es packageName PACKAGE --es activityName ACTIVITY --ei userId 0
 */
class StartFreeformReceiver : BroadcastReceiver() {
    private val logger = Logger(TAG)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        if (Debug.isDebug) logger.d("onReceive ${intent.extras}")
        val packageName = intent.getStringExtra("packageName") ?: return
        val activityName = intent.getStringExtra("activityName") ?: return
        val userId = intent.getIntExtra("userId", 0)
        val config = LuoPreferences(context).windowConfig()
        LuoServiceManager.createWindow(
            packageName,
            activityName,
            userId,
            config.widthPx,
            config.heightPx,
            config.densityDpi,
        )
    }

    companion object {
        private const val TAG = "StartFreeformReceiver"
        private const val ACTION = "com.luoxiaochuang.start_freeform"
    }
}
