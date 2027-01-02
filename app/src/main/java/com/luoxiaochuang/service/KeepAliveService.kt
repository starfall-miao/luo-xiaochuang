package com.luoxiaochuang.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.luoxiaochuang.LuoApp
import com.luoxiaochuang.R
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.receiver.KeepAliveReceiver
import com.luoxiaochuang.ui.main.MainActivity

/**
 * 后台保活服务。
 *
 * 只有一条职责：让进程一直活着，从而让侧边栏手柄、通知接管和面板服务不被系统回收。
 *  - 前台服务（specialUse）+ 常驻低优先级通知；
 *  - START_STICKY，被杀后由系统尽量重建；
 *  - 进程内 watchdog 每分钟检查开关并补拉 [SidebarService]；
 *  - AlarmManager 每 15 分钟唤醒一次 [KeepAliveReceiver] 做进程级自愈，onTaskRemoved 时额外安排一次
 *    快速自检。
 *
 * 所有 startForegroundService 调用都在 runCatching 里：Android 12+ 后台启动 FGS 可能被系统拒绝，
 * 只记录失败、不崩溃；开机广播和用户主动操作是允许启动的场景。
 */
class KeepAliveService : Service() {

    private lateinit var preferences: LuoPreferences
    private lateinit var notificationManager: NotificationManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var configPrefs: SharedPreferences? = null
    private var destroyed = false

    private val watchdog = object : Runnable {
        override fun run() {
            if (destroyed) return
            if (!runCatching { preferences.keepAlive() }.getOrDefault(false)) {
                stopSelf()
                return
            }
            // Self-heal the sidebar if the system killed it while this service survived.
            runCatching {
                if (preferences.sidebarEnabled()) SidebarService.sync(applicationContext)
            }
            mainHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            handlePreferenceChange(key)
        }

    override fun onCreate() {
        super.onCreate()
        preferences = LuoPreferences(applicationContext)
        notificationManager = getSystemService(NotificationManager::class.java)
        ensureNotificationChannel()
        // Started through startForegroundService: enter the foreground before anything else, even
        // if the keep-alive switch was turned off since the start request.
        if (runCatching { startForegroundWithNotification() }.isFailure) {
            stopSelf()
            return
        }
        val sp = getSharedPreferences(LuoApp.CONFIG, Context.MODE_PRIVATE)
        configPrefs = sp
        sp.registerOnSharedPreferenceChangeListener(preferenceListener)
        startWatchdog()
        scheduleWakeup(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!runCatching { preferences.keepAlive() }.getOrDefault(false)) {
            cancelWakeup(applicationContext)
            stopSelf()
            return Service.START_NOT_STICKY
        }
        runCatching { startForegroundWithNotification() }
        startWatchdog()
        scheduleWakeup(applicationContext)
        runCatching {
            if (preferences.sidebarEnabled()) SidebarService.sync(applicationContext)
        }
        return Service.START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!runCatching { preferences.keepAlive() }.getOrDefault(false)) return
        // The task was swiped away from recents: make sure the sidebar is still there and arrange a
        // quick alarm-driven self-check in case the process gets reclaimed right after.
        runCatching { if (preferences.sidebarEnabled()) SidebarService.sync(applicationContext) }
        runCatching { scheduleWakeup(applicationContext, TASK_REMOVED_RESTART_DELAY_MS) }
    }

    override fun onDestroy() {
        destroyed = true
        mainHandler.removeCallbacks(watchdog)
        runCatching { configPrefs?.unregisterOnSharedPreferenceChangeListener(preferenceListener) }
        configPrefs = null
        if (!runCatching { preferences.keepAlive() }.getOrDefault(false)) {
            // Only drop the self-heal alarm on an explicit stop; if the system destroyed us while
            // keep-alive is still on, the alarm must stay armed to bring the service back.
            runCatching { cancelWakeup(applicationContext) }
        }
        runCatching { stopForeground(Service.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------------------------------------------------------------------
    // Watchdog / notification
    // ---------------------------------------------------------------------

    private fun startWatchdog() {
        mainHandler.removeCallbacks(watchdog)
        mainHandler.postDelayed(watchdog, WATCHDOG_INTERVAL_MS)
    }

    /** [key] is nullable on purpose: clearing the preferences delivers a null key. */
    private fun handlePreferenceChange(key: String?) {
        if (destroyed) return
        if (key != null && key != LuoPreferences.KEY_KEEP_ALIVE) return
        if (!runCatching { preferences.keepAlive() }.getOrDefault(false)) {
            cancelWakeup(applicationContext)
            stopSelf()
        }
    }

    private fun ensureNotificationChannel() {
        val existing = runCatching { notificationManager.getNotificationChannel(CHANNEL_ID) }.getOrNull()
        if (existing != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply {
            description = "保持落·小窗在后台运行，避免侧边栏被系统回收"
            setShowBadge(false)
        }
        runCatching { notificationManager.createNotificationChannel(channel) }
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val typed = runCatching {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            }
            if (typed.isSuccess) return
        }
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("落·小窗")
            .setContentText("后台保活运行中 · 点击打开应用")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 0x534B
        const val CHANNEL_ID = "luo_keepalive"

        private const val CHANNEL_NAME = "后台保活"
        private const val REQUEST_CODE_OPEN_APP = 0x534C
        private const val WATCHDOG_INTERVAL_MS = 60_000L
        private const val TASK_REMOVED_RESTART_DELAY_MS = 2_000L
        private const val WAKEUP_INTERVAL_MS = 15 * 60 * 1000L
        private const val WAKEUP_REQUEST_CODE = 0x534D

        /**
         * Starts or stops the keep-alive service according to [LuoPreferences.keepAlive]. Safe to
         * call from any UI callback / broadcast receiver; background FGS restrictions are swallowed.
         */
        fun sync(context: Context) {
            val appContext = context.applicationContext
            val enabled = runCatching { LuoPreferences(appContext).keepAlive() }.getOrDefault(false)
            val intent = Intent(appContext, KeepAliveService::class.java)
            runCatching {
                if (enabled) {
                    ContextCompat.startForegroundService(appContext, intent)
                } else {
                    appContext.stopService(intent)
                    cancelWakeup(appContext)
                }
            }
        }

        /** Arms (or re-arms) the periodic AlarmManager self-check. */
        fun scheduleWakeup(context: Context, delayMs: Long = WAKEUP_INTERVAL_MS) {
            runCatching {
                val appContext = context.applicationContext
                val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
                val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceAtLeast(1_000L)
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    wakeupPendingIntent(appContext),
                )
            }
        }

        /** Cancels the periodic self-check (used when keep-alive is switched off). */
        fun cancelWakeup(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
                alarmManager.cancel(wakeupPendingIntent(appContext))
            }
        }

        private fun wakeupPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, KeepAliveReceiver::class.java).apply {
                action = KeepAliveReceiver.ACTION_TICK
            }
            return PendingIntent.getBroadcast(
                context,
                WAKEUP_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
