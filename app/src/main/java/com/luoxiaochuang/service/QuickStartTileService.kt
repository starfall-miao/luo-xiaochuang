package com.luoxiaochuang.service

import android.content.Intent
import android.service.quicksettings.TileService
import com.luoxiaochuang.LuoServiceManager
import com.luoxiaochuang.ui.floating.FloatingActivity

/**
 * 快捷设置磁贴：直接呼出小窗面板。
 */
class QuickStartTileService : TileService() {

    override fun onClick() {
        super.onClick()
        runCatching {
            startActivity(
                Intent(this, FloatingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        LuoServiceManager.collapseStatusBar()
    }
}
