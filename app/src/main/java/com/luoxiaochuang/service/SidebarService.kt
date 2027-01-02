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
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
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
import com.luoxiaochuang.ui.floating.FloatingWindow
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 全局侧边栏悬浮手柄。
 *
 * 前台服务只负责三件事：保活一条低优先级通知、在屏幕边缘显示一个可拖动/可点击的胶囊手柄、
 * 跟随 [LuoPreferences] 里的侧边栏设置实时更新。点击手柄直接在当前进程里创建 [FloatingWindow]
 * 覆盖层显示面板（不依赖后台 startActivity），再次点击切换关闭。
 *
 * 触摸模型：可见胶囊保持纤细贴边，但整个 overlay 窗口（胶囊 + 向屏幕内侧延伸的不可见触控热区）
 * 都能接收点击。窗口同时向系统申请系统手势排除区域，避免边缘返回手势吞掉点击。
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
    private var handleVisual: HandleVisualView? = null

    private var lastScreenWidth = 0
    private var lastScreenHeight = 0
    private var lastNotificationSide = 0
    private var destroyed = false
    private var suppressPreferenceApply = false
    private var panelShowing = false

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
        val density = resources.displayMetrics.density
        touchSlop = max(
            ViewConfiguration.get(this).scaledTouchSlop.toFloat(),
            MIN_TOUCH_SLOP_DP * density,
        )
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
        if (panelShowing) {
            // Do not leave an orphaned full-screen panel behind when the sidebar is switched off.
            panelShowing = false
            runCatching { FloatingWindow.dismissCurrent() }
        }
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

        val capsuleWidth = max(1, (preferences.sidebarWidthDp() * density).roundToInt())
        val capsuleLength = max(1, (preferences.sidebarLengthDp() * density).roundToInt())
        val glowPad = (GLOW_PAD_DP * density).roundToInt().coerceAtLeast(0)

        // Invisible touch lane: extends inward from the capsule so the slim handle is easy to hit.
        // While the panel is open it shrinks back to the visible capsule + glow, otherwise the lane
        // would cover the panel's own entry near the screen edge. Tapping the capsule still toggles
        // the panel closed, and tapping anywhere outside the panel does too.
        val hotExtra = if (panelShowing) {
            0
        } else {
            max(
                (MIN_HOT_EXTRA_DP * density).roundToInt(),
                (MIN_HOT_TOTAL_DP * density).roundToInt() - capsuleWidth,
            )
        }
        val totalWidth = capsuleWidth + glowPad + hotExtra
        val totalHeight = capsuleLength + glowPad * 2

        val side = preferences.sidebarSide()
        val insetPx = (preferences.sidebarPosXDp() * density).roundToInt()
        val offsetPx = (preferences.sidebarPosYDp() * density).roundToInt()
        // 0 = opaque, 10 = almost invisible. Keep a sliver so the handle can still be grabbed.
        val alpha = (1f - preferences.sidebarTransparency() / 10f).coerceIn(MIN_HANDLE_ALPHA, 1f)
        val accent = runCatching { preferences.themeColor() }.getOrDefault(DEFAULT_ACCENT)
        val x = xForInset(screen.x, totalWidth, insetPx, side)
        val y = topForOffset(screen.y, totalHeight, offsetPx)

        val view = handleView
        val params = handleParams
        if (view == null || params == null) {
            if (!canDrawOverlays()) {
                stopSelf()
                return
            }
            val newParams = WindowManager.LayoutParams().apply {
                this.width = totalWidth
                this.height = totalHeight
                this.x = x
                this.y = y
                this.alpha = 1f
                type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                format = PixelFormat.TRANSLUCENT
                gravity = handleGravity()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    // Let the handle sit in display cutouts / notch edges without being pushed in.
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // Do not let the system inset the handle window for status / navigation bars;
                    // the handle's own coordinates already include the full screen.
                    setFitInsetsTypes(0)
                    setFitInsetsSides(0)
                }
            }
            val newView = createHandleView(
                capsuleWidth = capsuleWidth,
                capsuleLength = capsuleLength,
                glowPad = glowPad,
                side = side,
                accent = accent,
                alpha = alpha,
                panelOpen = panelShowing,
            )
            attachTouchHandler(newView)
            val added = runCatching { windowManager.addView(newView, newParams) }.isSuccess
            if (!added) {
                // Never keep a half-attached window reference around (Android 14 poisons the
                // process after a rejected overlay addView).
                handleVisual = null
                stopSelf()
                return
            }
            handleView = newView
            handleParams = newParams
            updateGestureExclusion(newView, totalWidth, totalHeight)
        } else {
            params.width = totalWidth
            params.height = totalHeight
            params.x = x
            params.y = y
            handleVisual?.configure(
                capsuleWidth = capsuleWidth.toFloat(),
                capsuleLength = capsuleLength.toFloat(),
                side = side,
                accent = accent,
                panelOpen = panelShowing,
                glowPad = glowPad.toFloat(),
                alpha = alpha,
            )
            updateGestureExclusion(view, totalWidth, totalHeight)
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
        handleVisual = null
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
        }
    }

    /** Re-adds the handle so it sits above the panel overlay (same layer, newest window on top). */
    private fun bringHandleToFront() {
        if (destroyed) return
        removeHandleView()
        applyHandle()
    }

    /** Asks the system not to treat the handle area as a back-gesture edge zone (API 29+). */
    private fun updateGestureExclusion(view: View, width: Int, height: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val rects = listOf(Rect(0, 0, width, height))
        val apply = Runnable {
            // Set it on both the window root and the visual child so every Android 10+ collection
            // path finds the exclusion request.
            runCatching { view.setSystemGestureExclusionRects(rects) }
            runCatching { handleVisual?.setSystemGestureExclusionRects(rects) }
        }
        if (view.isAttachedToWindow) apply.run() else runCatching { view.post(apply) }
    }

    @Suppress("DEPRECATION")
    private fun handleGravity(): Int = Gravity.TOP or Gravity.LEFT

    private fun createHandleView(
        capsuleWidth: Int,
        capsuleLength: Int,
        glowPad: Int,
        side: Int,
        accent: Int,
        alpha: Float,
        panelOpen: Boolean,
    ): View {
        val container = FrameLayout(this)
        container.contentDescription = "侧边栏手柄"
        val visual = HandleVisualView(this)
        visual.configure(
            capsuleWidth = capsuleWidth.toFloat(),
            capsuleLength = capsuleLength.toFloat(),
            side = side,
            accent = accent,
            panelOpen = panelOpen,
            glowPad = glowPad.toFloat(),
            alpha = alpha,
        )
        container.addView(
            visual,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        handleVisual = visual
        return container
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
                    // Respond right on ACTION_UP so a tap never feels delayed.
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

    /**
     * Opens / closes the panel directly as an overlay — no background Activity launch. The handle
     * is re-added above the panel on [onShown] so the next tap closes it again instead of stacking.
     */
    private fun openPanel() {
        FloatingWindow.toggle(
            context = applicationContext,
            isLeft = preferences.sidebarSide() < 0,
            onShown = {
                panelShowing = true
                mainHandler.post {
                    if (!destroyed) {
                        // Repost: never remove the handle window from inside its own touch callback.
                        bringHandleToFront()
                    }
                }
            },
            onDismissed = {
                panelShowing = false
                if (!destroyed) applyHandle()
            },
        )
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
        private const val MIN_TOUCH_SLOP_DP = 6f

        /** Visual glow room drawn around / inward of the capsule. */
        private const val GLOW_PAD_DP = 3f

        /** Invisible touch lane beyond the capsule's inner edge (28..36dp target). */
        private const val MIN_HOT_EXTRA_DP = 28f
        private const val MIN_HOT_TOTAL_DP = 36f

        private val DEFAULT_ACCENT = 0xFFF44847.toInt()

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
            LuoPreferences.KEY_THEME_COLOR,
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

/**
 * 可见的侧边栏手柄：强调色渐变的圆角胶囊 + 柔光/细描边 + 向内箭头（展开面板时翻转为向外）+ 握持点。
 *
 * 该 View 铺满整个 overlay 窗口，但只在外侧绘制纤细胶囊；窗口其余部分由 [SidebarService] 当作
 * 不可见触控热区处理。
 */
private class HandleVisualView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val capsuleRect = RectF()
    private val chevronPath = Path()

    private var capsuleWidth = 0f
    private var capsuleLength = 0f
    private var side = 1
    private var accent = Color.RED
    private var panelOpen = false
    private var glowPad = 0f

    fun configure(
        capsuleWidth: Float,
        capsuleLength: Float,
        side: Int,
        accent: Int,
        panelOpen: Boolean,
        glowPad: Float,
        alpha: Float,
    ) {
        this.capsuleWidth = capsuleWidth
        this.capsuleLength = capsuleLength
        this.side = side
        this.accent = accent
        this.panelOpen = panelOpen
        this.glowPad = glowPad
        this.alpha = alpha.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || capsuleWidth <= 0f || capsuleLength <= 0f) return
        val top = glowPad
        val bottom = top + capsuleLength
        // The capsule hugs the screen edge; the rest of the window is the invisible touch lane.
        val left = if (side < 0) 0f else w - capsuleWidth
        val right = left + capsuleWidth
        capsuleRect.set(left, top, right, bottom)
        val radius = min(capsuleWidth, capsuleLength) / 2f

        // Soft glow: a few expanding translucent rings around the capsule (clipped at screen edge).
        if (glowPad > 0f) {
            for (i in GLOW_RINGS downTo 1) {
                val expand = glowPad * i / GLOW_RINGS
                glowPaint.color = withAlpha(accent, 16 + (GLOW_RINGS - i) * 12)
                canvas.drawRoundRect(
                    left - expand,
                    top - expand,
                    right + expand,
                    bottom + expand,
                    radius + expand,
                    radius + expand,
                    glowPaint,
                )
            }
        }

        // Capsule body: vertical accent gradient derived from prefs.themeColor().
        fillPaint.shader = LinearGradient(
            0f,
            top,
            0f,
            bottom,
            lightenColor(accent, 0.30f),
            darkenColor(accent, 0.18f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(capsuleRect, radius, radius, fillPaint)
        fillPaint.shader = null

        // Fine light border for definition against any wallpaper.
        strokePaint.strokeWidth = (1f * density).coerceAtLeast(1f)
        strokePaint.color = withAlpha(Color.WHITE, 140)
        canvas.drawRoundRect(capsuleRect, radius, radius, strokePaint)

        // Inward chevron: "pull the panel out". Flips outward while the panel is open ("close").
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        val inward = if (side < 0) 1f else -1f
        val direction = if (panelOpen) -inward else inward
        glyphPaint.strokeWidth = (capsuleWidth * 0.16f)
            .coerceIn(1f * density, 2.4f * density)
        glyphPaint.color = withAlpha(Color.WHITE, 235)
        val halfWidth = (capsuleWidth * 0.20f).coerceIn(0.7f * density, 3f * density)
        val halfHeight = (halfWidth * 1.9f).coerceIn(1.4f * density, 5.5f * density)
        chevronPath.reset()
        chevronPath.moveTo(cx - direction * halfWidth, cy - halfHeight)
        chevronPath.lineTo(cx + direction * halfWidth, cy)
        chevronPath.lineTo(cx - direction * halfWidth, cy + halfHeight)
        canvas.drawPath(chevronPath, glyphPaint)

        // Grip dots above and below the chevron so it reads as a handle at low opacity.
        val dotRadius = (capsuleWidth * 0.085f).coerceIn(0.65f * density, 1.3f * density)
        val dotGap = 3.4f * density
        val firstOffset = halfHeight + 4f * density
        val margin = 5f * density
        dotPaint.color = withAlpha(Color.WHITE, 150)
        for (i in 0 until GRIP_DOTS) {
            val upY = cy - firstOffset - i * dotGap
            if (upY - dotRadius > top + margin) {
                canvas.drawCircle(cx, upY, dotRadius, dotPaint)
            }
            val downY = cy + firstOffset + i * dotGap
            if (downY + dotRadius < bottom - margin) {
                canvas.drawCircle(cx, downY, dotRadius, dotPaint)
            }
        }
    }

    private companion object {
        const val GLOW_RINGS = 3
        const val GRIP_DOTS = 2
    }
}

private fun lightenColor(color: Int, amount: Float): Int {
    val f = amount.coerceIn(0f, 1f)
    val r = (Color.red(color) + (255 - Color.red(color)) * f).roundToInt().coerceIn(0, 255)
    val g = (Color.green(color) + (255 - Color.green(color)) * f).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(color) + (255 - Color.blue(color)) * f).roundToInt().coerceIn(0, 255)
    return Color.argb(Color.alpha(color), r, g, b)
}

private fun darkenColor(color: Int, amount: Float): Int {
    val f = 1f - amount.coerceIn(0f, 1f)
    val r = (Color.red(color) * f).roundToInt().coerceIn(0, 255)
    val g = (Color.green(color) * f).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(color) * f).roundToInt().coerceIn(0, 255)
    return Color.argb(Color.alpha(color), r, g, b)
}

private fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
