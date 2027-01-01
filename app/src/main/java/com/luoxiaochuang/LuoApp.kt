package com.luoxiaochuang

import android.app.Application
import android.os.Build
import org.lsposed.hiddenapibypass.HiddenApiBypass

class LuoApp : Application() {

    override fun onCreate() {
        super.onCreate()
    }

    companion object {
        private const val TAG = "LuoXiaochuang"
        const val CONFIG = "luo_config"

        init {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
            }
        }
    }
}
