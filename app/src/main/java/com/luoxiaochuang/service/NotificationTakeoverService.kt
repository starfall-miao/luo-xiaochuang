package com.luoxiaochuang.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import com.luoxiaochuang.R
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.rootless.RootlessEngine
import java.util.concurrent.ConcurrentHashMap

/**
 * 通知接管：把用户选定应用的可清除通知重新发布一份，并在上面追加「小窗打开」动作。
 *
 * 只读取 [LuoPreferences]（notifyTakeoverEnabled / notifyPackages），不依赖 Room，也不缓存设置，
 * 所以设置页改动立即生效。重发的通知由本应用发出，使用 [NotificationOpenService] 作为动作落点。
 */
class NotificationTakeoverService : NotificationListenerService() {

    private val preferences: LuoPreferences by lazy { LuoPreferences(applicationContext) }

    private val notificationManager: NotificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    private data class RepostRef(val tag: String, val id: Int)

    /** sbn.key -> postTime of the source notification we already took over (guards against loops). */
    private val handledKeys = ConcurrentHashMap<String, Long>()

    /** sbn.key -> elapsedRealtime of our own cancelNotification call. */
    private val ownCancels = ConcurrentHashMap<String, Long>()

    /** sbn.key -> the notification we posted in its place (tag + id in our own namespace). */
    private val reposted = ConcurrentHashMap<String, RepostRef>()

    @Volatile
    private var warnedNotificationsDisabled = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        ensureChannel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val source = sbn ?: return
        val notification = source.notification ?: return
        runCatching {
            if (source.packageName == packageName) return
            if (!preferences.notifyTakeoverEnabled()) return
            if (source.packageName !in preferences.notifyPackages()) return
            if (!source.isClearable) return
            // Group summaries carry no content of their own; children are handled individually.
            if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            // Never remove a notification we cannot replace: on Android 13+ this also covers the
            // missing POST_NOTIFICATIONS runtime permission (or the user switching us off).
            if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
                if (!warnedNotificationsDisabled) {
                    warnedNotificationsDisabled = true
                    RootlessEngine.appendLog("通知接管未生效：请先授予通知权限")
                }
                return
            }
            val key: String = source.key ?: return
            if (handledKeys[key] == source.postTime) return
            pruneOwnCancels()
            if (!repost(source, notification, key)) {
                Log.w(TAG, "repost failed for ${source.packageName} #${source.id}")
                return
            }
            handledKeys[key] = source.postTime
            pruneHandledKeys()
            reposted[key] = RepostRef(key, source.id)
            // Record before cancelling: the removal callback can arrive before cancelNotification
            // returns on some ROMs.
            ownCancels[key] = SystemClock.elapsedRealtime()
            runCatching { cancelNotification(key) }.onFailure { ownCancels.remove(key) }
        }.onFailure { throwable ->
            Log.w(TAG, "onNotificationPosted failed: ${throwable.message ?: throwable.javaClass.simpleName}")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val removed = sbn ?: return
        runCatching {
            val key: String = removed.key ?: return
            if (removed.packageName == packageName) {
                // One of our reposted notifications was dismissed / cleared: drop its mapping.
                forgetRepost(removed.tag, removed.id)
                return
            }
            val ownCancelAt = ownCancels[key]
            if (ownCancelAt != null && SystemClock.elapsedRealtime() - ownCancelAt <= OWN_CANCEL_GRACE_MS) {
                // The source notification disappeared because we cancelled it after reposting.
                // Keep the marker for the grace window so a duplicate removal callback cannot
                // delete the notification we just posted; pruneOwnCancels() cleans it up later.
                return
            }
            ownCancels.remove(key)
            // The source app removed its notification: remove our mirror as well.
            val ref = reposted.remove(key) ?: return
            runCatching { notificationManager.cancel(ref.tag, ref.id) }
        }.onFailure { throwable ->
            Log.w(TAG, "onNotificationRemoved failed: ${throwable.message ?: throwable.javaClass.simpleName}")
        }
    }

    // ---------------------------------------------------------------------
    // Repost
    // ---------------------------------------------------------------------

    private fun repost(source: StatusBarNotification, notification: Notification, key: String): Boolean {
        val extras = notification.extras ?: Bundle()
        val title: CharSequence = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
            ?: notification.tickerText
            ?: appLabel(source.packageName)
        val text: CharSequence = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)
            ?: notification.tickerText
            ?: "点击查看通知"

        // StatusBarNotification.getUserId() is the public replacement for the hidden
        // UserHandle.getUserId(UserHandle) helper.
        val userId = runCatching { source.userId }.getOrDefault(0)
        val openIntent = NotificationOpenService.pendingIntent(
            context = this,
            packageName = source.packageName,
            userId = userId,
            requestCode = source.id,
        )
        val contentIntent = sourceContentIntent(notification, extras) ?: openIntent

        // Loading the source icons here both preserves the original look and proves the icon is
        // resolvable in our process; an unresolvable app icon would make the system drop the repost.
        val originalSmallIcon = runCatching { notification.getSmallIcon() }.getOrNull()
            ?.takeIf { icon -> runCatching { icon.loadDrawable(this) != null }.getOrDefault(false) }
        val originalLargeIcon = runCatching {
            notification.getLargeIcon()?.loadDrawable(this)?.let { drawable ->
                if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                    Icon.createWithBitmap(drawable.toBitmap())
                } else {
                    null
                }
            }
        }.getOrNull()
        val ownSmallIcon = Icon.createWithResource(this, R.drawable.ic_tile)

        val attempts = ArrayList<Pair<Icon, Icon?>>(2)
        if (originalSmallIcon != null) attempts.add(originalSmallIcon to originalLargeIcon)
        attempts.add(ownSmallIcon to null) // safety net if the source's icon is unusable

        for ((smallIcon, largeIcon) in attempts) {
            val built = runCatching {
                buildNotification(source, title, text, contentIntent, openIntent, smallIcon, largeIcon)
            }.getOrNull() ?: continue
            // Tag with the full source key so notifications with equal ids from different
            // packages / source tags never overwrite each other in our notification namespace.
            val posted = runCatching {
                notificationManager.notify(key, source.id, built)
            }.isSuccess
            if (posted) return true
        }
        return false
    }

    private fun buildNotification(
        source: StatusBarNotification,
        title: CharSequence,
        text: CharSequence,
        contentIntent: PendingIntent,
        openIntent: PendingIntent,
        smallIcon: Icon,
        largeIcon: Icon?,
    ): Notification {
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(source.postTime)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSmallIcon(smallIcon)
            .setContentIntent(contentIntent)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .addAction(
                Notification.Action.Builder(smallIcon, ACTION_OPEN_WINDOW, openIntent).build(),
            )
        if (largeIcon != null) builder.setLargeIcon(largeIcon)
        return builder.build()
    }

    @Suppress("DEPRECATION")
    private fun sourceContentIntent(notification: Notification, extras: Bundle): PendingIntent? {
        val fromExtras = runCatching {
            // Notification.EXTRA_CONTENT_INTENT is not public API; the raw key is stable.
            extras.getParcelable<PendingIntent>(EXTRA_CONTENT_INTENT)
        }.getOrNull()
        if (fromExtras != null) return fromExtras
        return runCatching { notification.contentIntent }.getOrNull()
    }

    private fun appLabel(packageName: String): CharSequence {
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info)
        }.getOrNull() ?: packageName
    }

    // ---------------------------------------------------------------------
    // Bookkeeping helpers
    // ---------------------------------------------------------------------

    private fun forgetRepost(tag: String?, id: Int) {
        val iterator = reposted.entries.iterator()
        while (iterator.hasNext()) {
            val ref = iterator.next().value
            if (ref.id == id && ref.tag == tag) iterator.remove()
        }
    }

    private fun pruneHandledKeys() {
        if (handledKeys.size < PRUNE_THRESHOLD) return
        val cutoff = System.currentTimeMillis() - HANDLED_TTL_MS
        val iterator = handledKeys.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value < cutoff) iterator.remove()
        }
    }

    private fun pruneOwnCancels() {
        if (ownCancels.size < PRUNE_THRESHOLD) return
        val now = SystemClock.elapsedRealtime()
        val iterator = ownCancels.entries.iterator()
        while (iterator.hasNext()) {
            if (now - iterator.next().value > OWN_CANCEL_GRACE_MS) iterator.remove()
        }
    }

    private fun ensureChannel() {
        val existing = runCatching { notificationManager.getNotificationChannel(CHANNEL_ID) }.getOrNull()
        if (existing != null) return
        // DEFAULT keeps the repost visible with actions without grabbing heads-up attention;
        // (a per-notification silent flag is not public API on Android 8+).
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "已接管通知上的小窗入口"
            setShowBadge(false)
        }
        runCatching { notificationManager.createNotificationChannel(channel) }
    }

    companion object {
        const val CHANNEL_ID = "luo_takeover"

        private const val TAG = "NotificationTakeover"
        private const val CHANNEL_NAME = "通知接管"
        private const val ACTION_OPEN_WINDOW = "小窗打开"
        private const val EXTRA_CONTENT_INTENT = "android.contentIntent"
        private const val PRUNE_THRESHOLD = 64
        private const val HANDLED_TTL_MS = 120_000L
        private const val OWN_CANCEL_GRACE_MS = 10_000L
    }
}
