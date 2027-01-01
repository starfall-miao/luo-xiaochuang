package com.luoxiaochuang.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import com.luoxiaochuang.LuoServiceManager
import com.luoxiaochuang.ui.floating.FloatingActivity

/**
 * 快捷设置磁贴：直接呼出小窗面板。
 */
class QuickStartTileService : TileService() {

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, FloatingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }.isSuccess
        if (!launched) {
            runCatching { startActivity(intent) }
        }
        LuoServiceManager.collapseStatusBar()
    }
}
