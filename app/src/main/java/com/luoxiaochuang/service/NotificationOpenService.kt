package com.luoxiaochuang.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.IBinder
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.widget.Toast
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.rootless.RootlessEngine
import com.luoxiaochuang.rootless.RootlessOpenResult
import com.luoxiaochuang.rootless.RootlessWindowManager
import com.luoxiaochuang.systemapi.UserHandle as UserHandleCompat

/**
 * 通知上「小窗打开」动作的落点：解析应用入口后调用 [RootlessWindowManager.openPackage]。
 *
 * 这里不碰任何窗口（不 addView），窗口的创建与悬浮窗权限检查全部由 RootlessWindowManager 负责。
 */
class NotificationOpenService : Service() {

    private data class LaunchEntry(val label: String, val activityName: String)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val startIntent = intent
        val packageName = startIntent?.getStringExtra(EXTRA_PACKAGE_NAME)
        if (startIntent == null || packageName.isNullOrBlank()) {
            toast("无法找到应用入口")
            stopSelf()
            return Service.START_NOT_STICKY
        }
        val userId = startIntent.getIntExtra(EXTRA_USER_ID, 0)
        val entry = resolveLaunchEntry(packageName, userId)
        if (entry == null) {
            toast("无法找到应用入口")
            stopSelf()
            return Service.START_NOT_STICKY
        }

        var outcome: RootlessOpenResult? = null
        runCatching {
            outcome = RootlessWindowManager.openPackage(
                applicationContext,
                packageName,
                userId,
                LuoPreferences(this).windowConfig(),
            )
        }.onFailure {
            RootlessEngine.appendLog("通知接管打开小窗失败：${it.message ?: it.javaClass.simpleName}")
        }
        RootlessEngine.appendLog("通知接管：打开 ${entry.label}（$packageName/${entry.activityName}）")

        when (outcome) {
            RootlessOpenResult.STARTED -> Unit
            RootlessOpenResult.ALREADY_OPEN -> toast("已在小窗中")
            RootlessOpenResult.NOT_READY -> toast("请先完成 Shizuku 授权")
            RootlessOpenResult.NO_OVERLAY_PERMISSION -> toast("请先授予悬浮窗权限")
            RootlessOpenResult.FAILED, null -> toast("无法打开小窗，请查看运行日志")
        }

        // Best effort: get the notification shade out of the way so the new window is visible.
        runCatching { RootlessEngine.execShell("cmd statusbar collapse") }
        stopSelf()
        return Service.START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun toast(message: String) {
        runCatching { Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show() }
    }

    /**
     * Resolves the launcher entry of [packageName] for [userId]. Returns null when the package has
     * no launcher activity (so the notification action can tell the user instead of opening a
     * window that would immediately fail).
     */
    private fun resolveLaunchEntry(packageName: String, userId: Int): LaunchEntry? {
        val user = userHandleFor(userId)
        val launcherApps = getSystemService(LauncherApps::class.java)
        if (user != null && launcherApps != null) {
            val activity = runCatching { launcherApps.getActivityList(packageName, user) }
                .getOrNull()
                ?.firstOrNull()
            if (activity != null) {
                val label = activity.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: applicationLabel(packageName, user)
                return LaunchEntry(label, activity.componentName.className)
            }
        }
        // Fallback for launchers that do not expose the activity list for this user.
        val launchIntent = runCatching { packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
        val component = launchIntent?.component ?: return null
        return LaunchEntry(applicationLabel(packageName, user), component.className)
    }

    private fun userHandleFor(userId: Int): UserHandle? {
        val candidates = ArrayList<UserHandle>()
        val launcherApps = getSystemService(LauncherApps::class.java)
        runCatching { launcherApps?.profiles }.getOrNull()?.let { candidates.addAll(it) }
        val userManager = getSystemService(UserManager::class.java)
        runCatching { userManager?.userProfiles }.getOrNull()?.let { candidates.addAll(it) }
        // UserHandle.getUserId(UserHandle) is a hidden API; the project's reflection helper reads
        // the hidden mHandle field (HiddenApiBypass is installed in LuoApp).
        candidates.firstOrNull { profile -> runCatching { UserHandleCompat.getUserId(profile) }.getOrNull() == userId }
            ?.let { return it }
        val current = Process.myUserHandle()
        return if (runCatching { UserHandleCompat.getUserId(current) }.getOrNull() == userId) current else null
    }

    private fun applicationLabel(packageName: String, user: UserHandle?): String {
        val launcherApps = getSystemService(LauncherApps::class.java)
        if (user != null && launcherApps != null) {
            val info = runCatching { launcherApps.getApplicationInfo(packageName, 0, user) }.getOrNull()
            if (info != null) {
                return runCatching { packageManager.getApplicationLabel(info).toString() }
                    .getOrDefault(packageName)
            }
        }
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_USER_ID = "extra_user_id"

        /**
         * PendingIntent for the notification "小窗打开" action. The data URI carries the package
         * and user so PendingIntents from different notifications never overwrite each other's
         * extras even when their notification ids (the request codes) collide.
         */
        fun pendingIntent(
            context: Context,
            packageName: String,
            userId: Int,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, NotificationOpenService::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_USER_ID, userId)
                data = Uri.parse(
                    "luoxiaochuang://notification-open/${Uri.encode(packageName)}/$userId",
                )
            }
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
