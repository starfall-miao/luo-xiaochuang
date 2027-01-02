package com.luoxiaochuang.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.luoxiaochuang.LuoApp
import com.luoxiaochuang.R
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.ui.floating.FloatingActivity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 全局侧边栏悬浮手柄。
 *
 * 前台服务只负责三件事：保活一条低优先级通知、在屏幕边缘显示一个可拖动/可点击的胶囊手柄、
 * 跟随 [LuoPreferences] 里的侧边栏设置实时更新。点击手柄打开 [FloatingActivity] 面板。
 *
 * 安全约定（Android 14）：没有「显示在其他应用上层」权限时绝不调用 WindowManager.addView，
 * 否则被系统拒绝的 addView 会让进程后续所有 overlay 都被隐藏。权限检查在每次 attach 前都会做。
 */
class SidebarService : Service() {

    private lateinit var preferences: LuoPreferences
    private lateinit var windowManager: WindowManager
    private lateinit var displayManager: DisplayManager
    private lateinit var notificationManager: NotificationManager

    private val mainHandler = Handler(Looper.getMainLooper())

    private var configPrefs: SharedPreferences? = null
    private var handleView: View? = null
    private var handleParams: WindowManager.LayoutParams? = null

    private var lastScreenWidth = 0
    private var lastScreenHeight = 0
    private var lastNotificationSide = 0
    private var destroyed = false
    private var suppressPreferenceApply = false

    // Touch / drag state.
    private var touchDownRawX = 0f
    private var touchDownRawY = 0f
    private var touchStartX = 0
    private var touchStartY = 0
    private var touchSlop = 0f
    private var dragging = false
    private var dragSide = 0
    private var dragScreenWidth = 0
    private var dragScreenHeight = 0

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            handlePreferenceChange(key)
        }

    private val displayRefresh = Runnable {
        if (destroyed) return@Runnable
        val screen = currentScreenSize()
        if (screen.x != lastScreenWidth || screen.y != lastScreenHeight) {
            applyHandle()
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit

        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            // Metrics may not be updated yet when the callback arrives; re-check shortly after.
            mainHandler.removeCallbacks(displayRefresh)
            mainHandler.postDelayed(displayRefresh, DISPLAY_REFRESH_DELAY_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = LuoPreferences(applicationContext)
        windowManager = getSystemService(WindowManager::class.java)
        displayManager = getSystemService(DisplayManager::class.java)
        notificationManager = getSystemService(NotificationManager::class.java)

        ensureNotificationChannel()
        // A service started through startForegroundService must enter the foreground quickly,
        // even when the sidebar has been switched off since the start request.
        if (runCatching { startForegroundWithNotification() }.isFailure) {
            stopSelf()
            return
        }
        lastNotificationSide = preferences.sidebarSide()
        touchSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        registerListeners()
        applyHandle()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!canShowHandle()) {
            stopSelf()
            return Service.START_NOT_STICKY
        }
        applyHandle()
        return Service.START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation / fold changes: recompute the capsule position for the new screen size.
        mainHandler.post {
            if (!destroyed) applyHandle()
        }
    }

    override fun onDestroy() {
        destroyed = true
        mainHandler.removeCallbacks(displayRefresh)
        runCatching { configPrefs?.unregisterOnSharedPreferenceChangeListener(preferenceListener) }
        configPrefs = null
        runCatching { displayManager.unregisterDisplayListener(displayListener) }
        removeHandleView()
        runCatching { stopForeground(Service.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    // ---------------------------------------------------------------------
    // Notification
    // ---------------------------------------------------------------------

    private fun ensureNotificationChannel() {
        val existing = runCatching { notificationManager.getNotificationChannel(CHANNEL_ID) }.getOrNull()
        if (existing != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply {
            description = "全局侧边栏开启时保持悬浮手柄运行"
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
        val intent = Intent(this, FloatingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_IS_LEFT, preferences.sidebarSide() < 0)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_PANEL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("落·小窗")
            .setContentText("全局侧边栏已开启 · 点击打开小窗面板")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    /** Keeps the notification's tap target in sync after the user moves the handle to the other side. */
    private fun updateNotificationIfNeeded() {
        val side = preferences.sidebarSide()
        if (side == lastNotificationSide) return
        lastNotificationSide = side
        runCatching { notificationManager.notify(NOTIFICATION_ID, buildNotification()) }
    }

    // ---------------------------------------------------------------------
    // Preference + display listeners
    // ---------------------------------------------------------------------

    private fun registerListeners() {
        val sp = getSharedPreferences(LuoApp.CONFIG, Context.MODE_PRIVATE)
        configPrefs = sp
        sp.registerOnSharedPreferenceChangeListener(preferenceListener)
        runCatching { displayManager.registerDisplayListener(displayListener, mainHandler) }
    }

    /** [key] is nullable on purpose: [SharedPreferences.Editor.clear] delivers a null key. */
    private fun handlePreferenceChange(key: String?) {
        if (destroyed || suppressPreferenceApply) return
        // null means the whole preference file was cleared / replaced: refresh everything.
        if (key != null && key !in WATCHED_KEYS) return
        if (!canShowHandle()) {
            stopSelf()
            return
        }
        applyHandle()
        if (key == null || key == LuoPreferences.KEY_SIDEBAR_SIDE) {
            updateNotificationIfNeeded()
        }
    }

    private fun canShowHandle(): Boolean {
        val enabled = runCatching { preferences.sidebarEnabled() }.getOrDefault(false)
        val permitted = runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)
        return enabled && permitted
    }

    // ---------------------------------------------------------------------
    // Overlay handle
    // ---------------------------------------------------------------------

    private fun applyHandle() {
        if (destroyed) return
        if (!canShowHandle()) {
            stopSelf()
            return
        }
        val density = resources.displayMetrics.density
        if (density <= 0f) return
        val screen = currentScreenSize()
        if (screen.x <= 0 || screen.y <= 0) return
        lastScreenWidth = screen.x
        lastScreenHeight = screen.y

        val handleWidth = max(1, (preferences.sidebarWidthDp() * density).roundToInt())
        val handleLength = max(1, (preferences.sidebarLengthDp() * density).roundToInt())
        val side = preferences.sidebarSide()
        val insetPx = (preferences.sidebarPosXDp() * density).roundToInt()
        val offsetPx = (preferences.sidebarPosYDp() * density).roundToInt()
        // 0 = opaque, 10 = almost invisible. Keep a sliver so the handle can still be grabbed.
        val alpha = (1f - preferences.sidebarTransparency() / 10f).coerceIn(MIN_HANDLE_ALPHA, 1f)
        val x = xForInset(screen.x, handleWidth, insetPx, side)
        val y = topForOffset(screen.y, handleLength, offsetPx)

        val view = handleView
        val params = handleParams
        if (view == null || params == null) {
            if (!canDrawOverlays()) {
                stopSelf()
                return
            }
            val newParams = WindowManager.LayoutParams().apply {
                this.width = handleWidth
                this.height = handleLength
                this.x = x
                this.y = y
                this.alpha = alpha
                type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                format = PixelFormat.TRANSLUCENT
                gravity = handleGravity()
            }
            val newView = createHandleView(handleWidth, handleLength)
            attachTouchHandler(newView)
            val added = runCatching { windowManager.addView(newView, newParams) }.isSuccess
            if (!added) {
                // Never keep a half-attached window reference around (Android 14 poisons the
                // process after a rejected overlay addView).
                stopSelf()
                return
            }
            handleView = newView
            handleParams = newParams
        } else {
            params.width = handleWidth
            params.height = handleLength
            params.x = x
            params.y = y
            params.alpha = alpha
            view.background = buildCapsuleDrawable(handleWidth, handleLength)
            // Only update the existing window here: remove + add during a drag or a seekbar
            // change would make the handle flicker or lose the active touch gesture.
            val updated = runCatching { windowManager.updateViewLayout(view, params) }
            if (updated.isFailure) {
                removeHandleView()
                // The system may have dropped the window (display removed, permission change).
                // Re-attach once from scratch; applyHandle() stops the service if addView fails.
                applyHandle()
            }
        }
    }

    private fun canDrawOverlays(): Boolean =
        runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)

    private fun removeHandleView() {
        val view = handleView
        handleView = null
        handleParams = null
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
        }
    }

    @Suppress("DEPRECATION")
    private fun handleGravity(): Int = Gravity.TOP or Gravity.LEFT

    private fun createHandleView(width: Int, length: Int): View {
        val container = FrameLayout(this)
        container.contentDescription = "侧边栏手柄"
        container.background = buildCapsuleDrawable(width, length)
        val density = resources.displayMetrics.density
        val grip = GripView(this, GRIP_COLOR, density)
        container.addView(
            grip,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        return container
    }

    private fun buildCapsuleDrawable(width: Int, length: Int): GradientDrawable {
        val start = ContextCompat.getColor(this, R.color.color_primary)
        val end = ContextCompat.getColor(this, R.color.color_brand_iris)
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(start, end),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = min(width, length) / 2f
        }
    }

    private fun currentScreenSize(): Point {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            Point(bounds.width(), bounds.height())
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            Point(metrics.widthPixels, metrics.heightPixels)
        }
    }

    private fun xForInset(screenWidth: Int, width: Int, insetPx: Int, side: Int): Int {
        if (screenWidth <= width) return 0
        val inset = insetPx.coerceIn(0, screenWidth - width)
        return if (side < 0) inset else screenWidth - width - inset
    }

    private fun topForOffset(screenHeight: Int, length: Int, offsetPx: Int): Int {
        if (screenHeight <= length) return 0
        val desiredTop = screenHeight / 2 - length / 2 + offsetPx
        return desiredTop.coerceIn(0, screenHeight - length)
    }

    // ---------------------------------------------------------------------
    // Touch: tap opens the panel, drag moves the handle along unlocked axes
    // ---------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouchHandler(view: View) {
        view.setOnTouchListener { _, event -> onHandleTouch(event) }
    }

    private fun onHandleTouch(event: MotionEvent): Boolean {
        val params = handleParams ?: return false
        val view = handleView ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownRawX = event.rawX
                touchDownRawY = event.rawY
                touchStartX = params.x
                touchStartY = params.y
                dragging = false
                dragSide = preferences.sidebarSide()
                dragScreenWidth = lastScreenWidth
                dragScreenHeight = lastScreenHeight
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragScreenWidth <= 0 || dragScreenHeight <= 0) return true
                val dx = event.rawX - touchDownRawX
                val dy = event.rawY - touchDownRawY
                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dragging = true
                }
                if (!dragging) return true
                moveHandleDuringDrag(params, dx, dy)
                runCatching { windowManager.updateViewLayout(view, params) }
            }

            MotionEvent.ACTION_UP -> {
                val wasDragging = dragging
                dragging = false
                if (wasDragging) {
                    persistDragPosition(params)
                } else {
                    openPanel()
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                dragging = false
            }
        }
        return true
    }

    private fun moveHandleDuringDrag(
        params: WindowManager.LayoutParams,
        dx: Float,
        dy: Float,
    ) {
        val density = resources.displayMetrics.density
        val screenWidth = dragScreenWidth
        val screenHeight = dragScreenHeight
        val width = params.width
        val length = params.height

        if (!preferences.sidebarLockX()) {
            val wantedX = (touchStartX + dx).roundToInt()
            val wantedInset = if (dragSide < 0) wantedX else screenWidth - width - wantedX
            val maxInsetPx = (MAX_SIDEBAR_INSET_DP * density).roundToInt()
                .coerceAtMost(max(0, screenWidth - width))
            val inset = wantedInset.coerceIn(0, maxInsetPx)
            params.x = if (dragSide < 0) inset else screenWidth - width - inset
        }

        if (!preferences.sidebarLockY()) {
            val wantedTop = touchStartY + dy
            val maxOffsetPx = MAX_SIDEBAR_OFFSET_DP * density
            val offsetPx = (wantedTop + length / 2f - screenHeight / 2f)
                .coerceIn(-maxOffsetPx, maxOffsetPx)
            val desiredTop = screenHeight / 2f + offsetPx - length / 2f
            params.y = desiredTop.roundToInt().coerceIn(0, max(0, screenHeight - length))
        }
    }

    private fun persistDragPosition(params: WindowManager.LayoutParams) {
        val density = resources.displayMetrics.density
        if (density <= 0f) return
        val screen = currentScreenSize()
        val screenWidth = if (screen.x > 0) screen.x else lastScreenWidth
        val screenHeight = if (screen.y > 0) screen.y else lastScreenHeight
        if (screenWidth <= 0 || screenHeight <= 0) return
        val side = preferences.sidebarSide()

        var changed = false
        suppressPreferenceApply = true
        try {
            if (!preferences.sidebarLockX()) {
                val insetPx = if (side < 0) params.x else screenWidth - params.width - params.x
                val dp = (insetPx / density).roundToInt().coerceIn(0, MAX_SIDEBAR_INSET_DP)
                if (dp != preferences.sidebarPosXDp()) {
                    preferences.saveSidebarPosXDp(dp)
                    changed = true
                }
            }
            if (!preferences.sidebarLockY()) {
                val offsetPx = params.y + params.height / 2f - screenHeight / 2f
                val dp = (offsetPx / density).roundToInt()
                    .coerceIn(-MAX_SIDEBAR_OFFSET_DP, MAX_SIDEBAR_OFFSET_DP)
                if (dp != preferences.sidebarPosYDp()) {
                    preferences.saveSidebarPosYDp(dp)
                    changed = true
                }
            }
        } finally {
            suppressPreferenceApply = false
        }
        // Listener notifications were suppressed while saving; apply once with the final values.
        if (changed) applyHandle()
    }

    private fun openPanel() {
        runCatching {
            val intent = Intent(this, FloatingActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_IS_LEFT, preferences.sidebarSide() < 0)
            }
            startActivity(intent)
        }
    }

    /** Small horizontal grip lines drawn over the capsule so it stays recognisable at low alpha. */
    private class GripView(context: Context, lineColor: Int, density: Float) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            strokeWidth = 1.5f * density
            strokeCap = Paint.Cap.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val inset = w * 0.28f
            val gap = h / (GRIP_LINE_COUNT + 1)
            for (i in 1..GRIP_LINE_COUNT) {
                val y = gap * i
                canvas.drawLine(inset, y, w - inset, y, paint)
            }
        }

        private companion object {
            const val GRIP_LINE_COUNT = 3
        }
    }

    companion object {
        /** Foreground notification id of the sidebar handle. */
        const val NOTIFICATION_ID = 0x5349
        const val CHANNEL_ID = "luo_sidebar"

        /** Must match the extra read by [FloatingActivity]. */
        const val EXTRA_IS_LEFT = "isLeft"

        private const val CHANNEL_NAME = "侧边栏"
        private const val REQUEST_CODE_OPEN_PANEL = 0x534A
        private const val MIN_HANDLE_ALPHA = 0.05f
        private const val MAX_SIDEBAR_INSET_DP = 240
        private const val MAX_SIDEBAR_OFFSET_DP = 480
        private const val DISPLAY_REFRESH_DELAY_MS = 150L
        private val GRIP_COLOR = 0x80FFFFFF.toInt()

        private val WATCHED_KEYS = setOf(
            LuoPreferences.KEY_SIDEBAR_ENABLED,
            LuoPreferences.KEY_SIDEBAR_SIDE,
            LuoPreferences.KEY_SIDEBAR_LENGTH,
            LuoPreferences.KEY_SIDEBAR_WIDTH,
            LuoPreferences.KEY_SIDEBAR_POS_X,
            LuoPreferences.KEY_SIDEBAR_POS_Y,
            LuoPreferences.KEY_SIDEBAR_LOCK_X,
            LuoPreferences.KEY_SIDEBAR_LOCK_Y,
            LuoPreferences.KEY_SIDEBAR_ALPHA,
        )

        /**
         * Starts or stops the sidebar handle according to the stored settings and the overlay
         * permission. Safe to call from any UI callback; never starts without overlay permission.
         */
        fun sync(context: Context) {
            val appContext = context.applicationContext
            val enabled = runCatching { LuoPreferences(appContext).sidebarEnabled() }.getOrDefault(false)
            val canDrawOverlays = runCatching { Settings.canDrawOverlays(appContext) }.getOrDefault(false)
            val intent = Intent(appContext, SidebarService::class.java)
            runCatching {
                if (enabled && canDrawOverlays) {
                    ContextCompat.startForegroundService(appContext, intent)
                } else {
                    appContext.stopService(intent)
                }
            }
        }
    }
}
