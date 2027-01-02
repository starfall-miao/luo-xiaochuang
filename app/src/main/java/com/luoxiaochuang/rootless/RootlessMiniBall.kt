package com.luoxiaochuang.rootless

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import com.luoxiaochuang.data.LuoPreferences
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The floating app-icon ball shown after collapsing a window in [com.luoxiaochuang.data.MinimizeMode.MINI_BALL].
 *
 * The ball is only an entry point meaning "the window is still alive": it does not own any virtual
 * display. Tapping it asks the owning window to re-add the overlay; the window keeps its
 * VirtualDisplay and the app process, so nothing is relaunched.
 *
 * Like Mi-Freeform 2.5.x, the ball window is added only when the overlay permission is actually held.
 * Calling addView without it is recorded by Android as a rejected non-system overlay request which can
 * hide every later overlay of the process, so [show] checks first and never even attempts addView.
 */
internal class RootlessMiniBall(
    context: Context,
    private val packageName: String,
    private val userId: Int,
    private val label: String,
    private val onTap: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val windowManager: WindowManager = appContext.getSystemService(WindowManager::class.java)
    private val density = appContext.resources.displayMetrics.density
    private val prefs = LuoPreferences(appContext)
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop

    private var rootView: FrameLayout? = null
    private var windowParams: WindowManager.LayoutParams? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var dragging = false
    private var loggedDragFailure = false

    val isShowing: Boolean get() = rootView != null

    /**
     * Adds the ball to the window manager. Returns false (and logs) when the overlay permission is
     * missing or the system rejected the window; the caller keeps the window collapsed in that case.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun show(): Boolean {
        if (rootView != null) return true
        if (!Settings.canDrawOverlays(appContext)) {
            RootlessEngine.appendLog("无法显示悬浮球：缺少悬浮窗权限（$label）")
            return false
        }
        val sizeDp = prefs.miniBallSizeDp()
        val transparency = prefs.miniBallTransparency()
        val alpha = (1f - transparency / 10f).coerceIn(0f, 1f)
        val sizePx = (sizeDp * density).roundToInt().coerceAtLeast(1)
        val padding = dp(6)
        val containerSize = sizePx + padding * 2

        val metrics = appContext.resources.displayMetrics
        // Initial position: hug the right edge, vertically centred.
        val initialX = (metrics.widthPixels - containerSize).coerceAtLeast(0)
        val initialY = ((metrics.heightPixels - containerSize) / 2).coerceAtLeast(0)

        val icon = ImageView(appContext).apply {
            setImageDrawable(loadAppIcon())
            this.alpha = alpha
            contentDescription = label
            // App icons are square; clipping to a circle makes it look like a floating ball.
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
        }
        val container = FrameLayout(appContext).apply {
            setOnTouchListener { _, event -> handleTouch(event) }
        }
        container.addView(icon, FrameLayout.LayoutParams(sizePx, sizePx, Gravity.CENTER))

        val params = WindowManager.LayoutParams(
            containerSize,
            containerSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
            windowAnimations = android.R.style.Animation_Dialog
        }

        return try {
            windowManager.addView(container, params)
            rootView = container
            windowParams = params
            true
        } catch (throwable: Throwable) {
            // Never leave a half-attached view behind; a failed addView is swallowed and logged.
            runCatching { windowManager.removeViewImmediate(container) }
            RootlessEngine.appendLog(
                "无法显示悬浮球：$label（${throwable.message ?: throwable.javaClass.simpleName}）",
            )
            rootView = null
            windowParams = null
            false
        }
    }

    /** Removes the ball (called when restoring the window or closing it). Safe to call twice. */
    fun dismiss() {
        val view = rootView ?: return
        rootView = null
        windowParams = null
        runCatching { windowManager.removeViewImmediate(view) }
            .onFailure {
                RootlessEngine.appendLog(
                    "移除悬浮球失败：$label（${it.message ?: it.javaClass.simpleName}）",
                )
            }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun handleTouch(event: MotionEvent): Boolean {
        val params = windowParams ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                dragging = false
                loggedDragFailure = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dragging = true
                }
                if (dragging) {
                    params.x = (params.x + dx).roundToInt()
                    params.y = (params.y + dy).roundToInt()
                    clamp(params)
                    runCatching { windowManager.updateViewLayout(rootView, params) }
                        .onFailure {
                            if (!loggedDragFailure) {
                                loggedDragFailure = true
                                RootlessEngine.appendLog(
                                    "拖动悬浮球失败：$label（${it.message ?: it.javaClass.simpleName}）",
                                )
                            }
                        }
                    downRawX = event.rawX
                    downRawY = event.rawY
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasDragging = dragging
                dragging = false
                if (!wasDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                    // A tap (not a drag) restores the freeform window. The owner dismisses this ball
                    // from inside restore(), so do not touch any field after this call.
                    onTap()
                }
                return true
            }
        }
        return false
    }

    private fun clamp(params: WindowManager.LayoutParams) {
        val metrics = appContext.resources.displayMetrics
        params.x = params.x.coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
    }

    /** Loads the app icon, preferring the requested user's copy; falls back to a tinted circle. */
    private fun loadAppIcon(): Drawable {
        val pm = appContext.packageManager
        val launcherApps = runCatching { appContext.getSystemService(LauncherApps::class.java) }.getOrNull()
        val userHandle = RootlessUserHandle.resolve(appContext, userId)
        val fromUser = if (userHandle != null) {
            runCatching {
                launcherApps?.getApplicationInfo(packageName, 0, userHandle)?.loadIcon(pm)
            }.getOrNull()
        } else {
            null
        }
        if (fromUser != null) return fromUser
        val fromPackage = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        if (fromPackage != null) return fromPackage
        return runCatching { pm.getDefaultActivityIcon() }.getOrElse {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC6857D9.toInt())
            }
        }
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()
}
