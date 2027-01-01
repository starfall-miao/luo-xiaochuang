package com.luoxiaochuang

import android.app.PendingIntent
import android.os.Build
import android.os.IBinder
import android.os.ServiceManager
import android.util.Log
import com.google.gson.Gson
import com.luoxiaochuang.data.RemoteSettings
import com.luoxiaochuang.ipc.ILuoWindowService
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Thin, failure-tolerant client for the system_server side of 落·小窗.
 *
 * The old Mi-Freeform client cached its binder in Application.onCreate, so a module that
 * came up after the app - or a system_server restart - left the UI permanently offline.
 * Every call here resolves the service again and turns every failure into a usable boolean
 * or default value instead of crashing.
 */
object LuoServiceManager {
    const val APP_PACKAGE = "com.luoxiaochuang"
    const val SERVICE_NAME = "luo_xiaochuang"
    const val WINDOW_LAYOUT = "view_freeform"
    private const val TAG = "LuoServiceManager"
    private const val OFFLINE_LOG =
        "小窗服务尚未连接。\n请确认已刷入并启用 luo-xiaochuang 模块，然后重启设备。\n系统端日志位于 /data/system/luo_xiaochuang/log.log"

    private const val REFRESH_RATE = 120.0f
    private val gson = Gson()
    private val settingsLock = Any()

    private fun service(): ILuoWindowService? {
        return try {
            val binder: IBinder? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val serviceManager = Class.forName("android.os.ServiceManager")
                HiddenApiBypass.invoke(serviceManager, null, "getService", SERVICE_NAME) as? IBinder
            } else {
                ServiceManager.getService(SERVICE_NAME)
            }
            binder?.let { ILuoWindowService.Stub.asInterface(it) }
        } catch (throwable: Throwable) {
            Log.w(TAG, "Unable to resolve $SERVICE_NAME", throwable)
            null
        }
    }

    fun ping(): Boolean {
        return try {
            service()?.ping() == true
        } catch (throwable: Throwable) {
            Log.w(TAG, "ping failed", throwable)
            false
        }
    }

    fun getSettings(): RemoteSettings {
        return try {
            val json = service()?.getSettings()
            if (json.isNullOrBlank()) RemoteSettings() else {
                gson.fromJson(json, RemoteSettings::class.java) ?: RemoteSettings()
            }
        } catch (throwable: Throwable) {
            Log.w(TAG, "getSettings failed", throwable)
            RemoteSettings()
        }
    }

    fun updateSettings(transform: (RemoteSettings) -> RemoteSettings): Boolean = synchronized(settingsLock) {
        try {
            val target = service() ?: return false
            val current = target.getSettings()?.takeIf { it.isNotBlank() }
                ?.let { gson.fromJson(it, RemoteSettings::class.java) }
                ?: RemoteSettings()
            target.setSettings(gson.toJson(transform(current)))
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "updateSettings failed", throwable)
            false
        }
    }

    fun createWindow(
        packageName: String,
        activityName: String,
        userId: Int,
        width: Int,
        height: Int,
        densityDpi: Int,
    ): Boolean {
        return try {
            val target = service() ?: return false
            target.startAppInFreeform(
                packageName,
                activityName,
                userId,
                null,
                width,
                height,
                densityDpi,
                REFRESH_RATE,
                false,
                true,
                false,
                APP_PACKAGE,
                WINDOW_LAYOUT,
            )
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "createWindow failed for $packageName", throwable)
            false
        }
    }

    fun createWindow(
        pendingIntent: PendingIntent?,
        width: Int,
        height: Int,
        densityDpi: Int,
    ): Boolean {
        return try {
            val target = service() ?: return false
            target.startAppInFreeform(
                pendingIntent?.creatorPackage ?: "pendingIntent",
                "notification-${System.currentTimeMillis()}",
                -100,
                pendingIntent,
                width,
                height,
                densityDpi,
                REFRESH_RATE,
                false,
                true,
                false,
                APP_PACKAGE,
                WINDOW_LAYOUT,
            )
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "createWindow(pendingIntent) failed", throwable)
            false
        }
    }

    fun removeFreeform(freeformId: String): Boolean {
        return try {
            val target = service() ?: return false
            target.removeFreeform(freeformId)
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "removeFreeform failed", throwable)
            false
        }
    }

    fun getLog(): String {
        return try {
            service()?.getLog() ?: OFFLINE_LOG
        } catch (throwable: Throwable) {
            Log.w(TAG, "getLog failed", throwable)
            OFFLINE_LOG
        }
    }

    fun clearLog(): Boolean {
        return try {
            val target = service() ?: return false
            target.clearLog()
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "clearLog failed", throwable)
            false
        }
    }

    fun collapseStatusBar(): Boolean {
        return try {
            val target = service() ?: return false
            target.collapseStatusBar()
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "collapseStatusBar failed", throwable)
            false
        }
    }

    fun cancelNotification(key: String?): Boolean {
        return try {
            val target = service() ?: return false
            target.cancelNotification(key)
            true
        } catch (throwable: Throwable) {
            Log.w(TAG, "cancelNotification failed", throwable)
            false
        }
    }
}
