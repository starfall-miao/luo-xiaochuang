package com.luoxiaochuang.ui.floating

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.luoxiaochuang.R
import com.luoxiaochuang.ui.main.MainActivity

class FloatingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Settings.canDrawOverlays(this)) {
            // Do not try to add an overlay window without permission: on Android 14 a rejected
            // addView can make the system hide all later overlay windows created by this process.
            Toast.makeText(this, "请先授予「显示在其他应用上层」权限", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_HOME)
            }
            runCatching { startActivity(intent) }
            finish()
            return
        }
        setContentView(R.layout.activity_floating)
        // Toggle: the quick-settings tile, the notification and ASSIST all land here, and repeated
        // taps close the panel instead of stacking another copy. The sidebar handle calls
        // FloatingWindow.toggle() directly without starting this Activity.
        FloatingWindow.toggle(application.applicationContext, intent.getBooleanExtra("isLeft", true))
        finish()
    }
}
