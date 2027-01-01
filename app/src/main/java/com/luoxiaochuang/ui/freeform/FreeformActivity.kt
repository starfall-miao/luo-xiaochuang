package com.luoxiaochuang.ui.freeform

import android.app.PendingIntent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.luoxiaochuang.LuoServiceManager
import com.luoxiaochuang.R
import com.luoxiaochuang.data.LuoPreferences

/**
 * 由通知监听器启动的小窗入口。
 */
class FreeformActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_floating)

        val key = intent?.getStringExtra("key")
        val isClearable = intent?.getBooleanExtra("isClearable", false) ?: false
        val pendingIntent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent?.getParcelableExtra("pendingIntent", PendingIntent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent?.getParcelableExtra("pendingIntent") as? PendingIntent
            }
        Log.i("LuoXiaochuang", "notification window: $key clearable=$isClearable")

        val config = LuoPreferences(this).windowConfig()
        LuoServiceManager.createWindow(
            pendingIntent = pendingIntent,
            width = config.widthPx,
            height = config.heightPx,
            densityDpi = config.densityDpi,
        )
        if (isClearable) LuoServiceManager.cancelNotification(key)
        finish()
    }
}
