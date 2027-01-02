package com.luoxiaochuang.rootless

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.luoxiaochuang.R
import com.luoxiaochuang.data.LuoPreferences
import com.luoxiaochuang.data.MinimizeMode
import com.luoxiaochuang.data.ScaleMode
import com.luoxiaochuang.data.WindowAction
import com.luoxiaochuang.data.WindowMemory
import com.luoxiaochuang.data.WindowPlacement
import com.luoxiaochuang.data.WindowSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One root-free freeform window.
 *
 * A private virtual display is rendered into a TextureView inside a TYPE_APPLICATION_OVERLAY
 * window. The target app is launched on the virtual display by the Shizuku control service;
 * touches are mapped from the TextureView's measured size to the virtual display's buffer and
 * injected through the same service. This is the VirtualDisplay + Shizuku approach used by
 * Mi-Freeform 2.5.x, not the system freeform windowing mode (which many phones disable).
 *
 * Responsibilities added on top of the original 0.2.0 engine:
 *  - per-app position/size memory (WindowPlacement MEMORY/CASCADE/CENTER),
 *  - dragging (top bar / bottom middle), window scaling (side handles and the bottom-left dot,
 *    proportional or free) and content scale (the bottom-right handle changes the VirtualDisplay
 *    density without changing the window's pixel size),
 *  - three configurable top-bar actions plus a configurable bottom-bar double tap,
 *  - collapse into a sidebar entry or a draggable floating ball while the virtual display and the
 *    app keep running; restoring re-attaches the overlay and re-binds the same virtual display,
 *  - screenshot to the gallery, rotation, centring, fullscreen via shell.
 */
class RootlessFreeformWindow(
    context: Context,
    val spec: RootlessWindowSpec,
    private val cascade: Int,
    private val onDismissed: () -> Unit,
    private val onStateChanged: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val windowManager: WindowManager = appContext.getSystemService(WindowManager::class.java)
    private val displayManager: DisplayManager =
        appContext.getSystemService(DisplayManager::class.java)
    private val density = appContext.resources.displayMetrics.density
    private val prefs = LuoPreferences(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop

    private val rootView: View
    private val windowFrame: RootlessWindowFrame
    private val textureView: TextureView
    private val loadingView: ProgressBar
    private val topBar: View
    private val titleView: TextView
    private val topActionButtons: List<ImageButton>
    private val bottomBar: View
    private val closeButton: ImageButton
    private val backButton: ImageButton
    private val leftDot: View
    private val rightDot: View
    private val middleDragView: View
    private val leftScaleHandle: View
    private val rightScaleHandle: View
    private val chromeHeight: Int

    private var screenWidth = 0
    private var screenHeight = 0
    private var contentWidth = 0
    private var contentHeight = 0
    private var posX = 0
    private var posY = 0
    /** Per-window content scale: VirtualDisplay density. Window pixel size does not depend on it. */
    private var densityDpi: Int = spec.densityDpi.coerceIn(
        LuoPreferences.MIN_DPI,
        LuoPreferences.MAX_DPI,
    )
    private var windowParams: WindowManager.LayoutParams? = null

    private var virtualDisplay: VirtualDisplay? = null
    private var displaySurface: Surface? = null
    private var boundTexture: SurfaceTexture? = null
    private var displayId = Display.INVALID_DISPLAY
    private var lastDisplayWidth = 0
    private var lastDisplayHeight = 0
    private var lastDisplayDensity = 0

    private var attached = false
    private var collapsed = false
    private var closed = false
    private var launchedOnce = false
    private var miniBall: RootlessMiniBall? = null

    // Drag state (top bar and bottom middle).
    private var dragging = false
    private var dragDownRawX = 0f
    private var dragDownRawY = 0f
    private var dragOriginX = 0
    private var dragOriginY = 0

    // Scale gesture state.
    private var activeScaleHandle: ScaleHandle? = null
    private var scaleStartRawX = 0f
    private var scaleStartRawY = 0f
    private var scaleStartWidth = 0
    private var scaleStartHeight = 0
    private var scaleStartRatio = 1f
    private var scaleMode = ScaleMode.PROPORTIONAL
    private var scaleChanged = false
    private var lastScaleCommitUptime = 0L

    // Content-scale (bottom-bar right handle) gesture state.
    private var contentScaleDragging = false
    private var contentScaleStartRawY = 0f
    private var contentScaleStartDpi = 0
    private var contentScaleChanged = false
    private var lastContentScaleApplyUptime = 0L

    private val doubleTapDetector = GestureDetector(
        appContext,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (closed || collapsed) return false
                runAction(prefs.bottomDoubleTapAction())
                return true
            }
        },
    )

    val isCollapsed: Boolean get() = collapsed
    val isClosed: Boolean get() = closed
    val summary: WindowSummary
        get() = WindowSummary(
            key = spec.key,
            packageName = spec.packageName,
            activityName = spec.activityName,
            userId = spec.userId,
            label = spec.label,
            collapsed = collapsed,
        )

    private val surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            handleSurfaceAvailable(surface)
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
            if (closed || contentWidth <= 0 || contentHeight <= 0) return
            runCatching { surface.setDefaultBufferSize(contentWidth, contentHeight) }
        }

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            if (boundTexture === surface) {
                boundTexture = null
                if (!closed && !collapsed) {
                    runCatching { virtualDisplay?.setSurface(null) }
                }
                releaseDisplaySurface()
            }
            // The TextureView owns and releases the SurfaceTexture itself.
            return true
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
    }

    init {
        val inflater = LayoutInflater.from(appContext)
        rootView = inflater.inflate(R.layout.view_rootless_window, null)
        windowFrame = rootView as RootlessWindowFrame
        textureView = rootView.findViewById(R.id.textureView)
        loadingView = rootView.findViewById(R.id.loadingView)
        topBar = rootView.findViewById(R.id.topBar)
        titleView = rootView.findViewById(R.id.windowTitle)
        topActionButtons = listOf(
            rootView.findViewById(R.id.topAction0),
            rootView.findViewById(R.id.topAction1),
            rootView.findViewById(R.id.topAction2),
        )
        bottomBar = rootView.findViewById(R.id.bottomBar)
        closeButton = rootView.findViewById(R.id.closeButton)
        backButton = rootView.findViewById(R.id.backButton)
        leftDot = rootView.findViewById(R.id.leftDot)
        rightDot = rootView.findViewById(R.id.rightDot)
        middleDragView = rootView.findViewById(R.id.middleDragView)
        leftScaleHandle = rootView.findViewById(R.id.leftScale)
        rightScaleHandle = rootView.findViewById(R.id.rightScale)
        chromeHeight = appContext.resources.getDimensionPixelSize(R.dimen.rootless_top_bar_height) +
            appContext.resources.getDimensionPixelSize(R.dimen.rootless_bottom_bar_height)

        titleView.text = spec.label
        setupInteraction()
        textureView.surfaceTextureListener = surfaceTextureListener
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupInteraction() {
        closeButton.setOnClickListener { close() }
        backButton.setOnClickListener { pressBack() }

        topBar.setOnTouchListener { _, event -> handleDragEvent(event, requireDragSlop = false) }
        middleDragView.setOnTouchListener { _, event ->
            doubleTapDetector.onTouchEvent(event)
            handleDragEvent(event, requireDragSlop = true)
            true
        }

        topActionButtons.forEachIndexed { slot, button ->
            button.setOnClickListener {
                // Re-read on click so a change made in settings takes effect immediately and the
                // icon that was just shown matches the action that runs.
                val action = prefs.topBarAction(slot)
                applyTopBarIcon(button, action)
                runAction(action)
            }
        }

        leftScaleHandle.setOnTouchListener { _, event ->
            handleScaleTouch(ScaleHandle.LEFT_SIDE, event)
        }
        rightScaleHandle.setOnTouchListener { _, event ->
            handleScaleTouch(ScaleHandle.RIGHT_SIDE, event)
        }
        leftDot.setOnTouchListener { _, event ->
            handleScaleTouch(ScaleHandle.LEFT_DOT, event)
        }
        rightDot.setOnTouchListener { _, event ->
            handleContentScaleTouch(event)
        }

        textureView.setOnTouchListener { _, event ->
            injectTouch(event)
            true
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Show / restore / collapse / close
    // ---------------------------------------------------------------------------------------------

    /** Adds the overlay window. Returns false (and reports dismissal) when it could not be shown. */
    fun show(): Boolean {
        if (closed) return false
        if (attached) return true
        refreshScreenMetrics()
        if (screenWidth <= 0 || screenHeight <= 0) {
            RootlessEngine.appendLog("无法显示小窗：无法获取屏幕尺寸（${spec.label}）")
            cleanup(notifyDismissed = true)
            return false
        }
        applyAppearance()
        refreshTopBarActions()
        placeWindow()
        if (!Settings.canDrawOverlays(appContext)) {
            RootlessEngine.appendLog("无法显示小窗：缺少悬浮窗权限（${spec.label}）")
            cleanup(notifyDismissed = true)
            return false
        }
        val params = buildWindowParams()
        windowParams = params
        return try {
            windowManager.addView(rootView, params)
            attached = true
            collapsed = false
            onStateChanged()
            saveMemory()
            // The listener normally fires after attach; this covers a texture that is already
            // available (for example the view was never torn down).
            rootView.post { boundHandler() }
            true
        } catch (throwable: Throwable) {
            RootlessEngine.appendLog(
                "无法显示小窗：${spec.label}（${throwable.message ?: throwable.javaClass.simpleName}）",
            )
            attached = false
            runCatching { windowManager.removeViewImmediate(rootView) }
            cleanup(notifyDismissed = true)
            false
        }
    }

    /**
     * Re-adds the overlay after a collapse and re-binds the still-running virtual display.
     * The app is NOT relaunched and no second VirtualDisplay is created. Only when re-binding the
     * surface fails does [handleSurfaceAvailable] fall back to recreating the display.
     */
    fun restore(): Boolean {
        if (closed) return false
        if (!collapsed && attached) return true
        refreshScreenMetrics()
        if (screenWidth <= 0 || screenHeight <= 0) return false
        val (widthRange, heightRange) = contentBounds()
        contentWidth = contentWidth.coerceIn(widthRange.first, widthRange.last)
        contentHeight = contentHeight.coerceIn(heightRange.first, heightRange.last)
        clampPosition()
        applyAppearance()
        refreshTopBarActions()
        if (!Settings.canDrawOverlays(appContext)) {
            RootlessEngine.appendLog("恢复小窗失败：缺少悬浮窗权限（${spec.label}）")
            return false
        }
        // Only remove the ball once the overlay is really about to be shown again; if addView
        // fails below, a new ball is put back so the window is not lost while still collapsed.
        val hadBall = miniBall != null
        miniBall?.dismiss()
        miniBall = null
        val params = windowParams?.also {
            it.width = contentWidth
            it.height = contentHeight + chromeHeight
            it.x = posX
            it.y = posY
        } ?: buildWindowParams().also { windowParams = it }
        return try {
            windowManager.addView(rootView, params)
            attached = true
            collapsed = false
            if (launchedOnce) {
                loadingView.visibility = View.GONE
                textureView.alpha = 1f
            } else {
                loadingView.visibility = View.VISIBLE
                textureView.alpha = 0f
            }
            onStateChanged()
            // Rebind right away when the texture survived; otherwise onSurfaceTextureAvailable does it.
            if (textureView.isAvailable) {
                handleSurfaceAvailable(textureView.surfaceTexture)
            } else {
                rootView.post { boundHandler() }
            }
            true
        } catch (throwable: Throwable) {
            RootlessEngine.appendLog(
                "恢复小窗失败：${spec.label}（${throwable.message ?: throwable.javaClass.simpleName}）",
            )
            runCatching { windowManager.removeViewImmediate(rootView) }
            attached = false
            collapsed = true
            if (hadBall) {
                val ball = RootlessMiniBall(
                    appContext,
                    spec.packageName,
                    spec.userId,
                    spec.label,
                ) { onMiniBallTapped() }
                if (ball.show()) miniBall = ball
            }
            onStateChanged()
            false
        }
    }

    /** Collapses the window: detaches the virtual display surface, removes the overlay, keeps the app. */
    private fun collapse() {
        if (closed || collapsed) return
        saveMemory()
        // A TextureView's SurfaceTexture dies with the view. Detach it from the virtual display
        // BEFORE removeView so the display never keeps pointing at a dead surface.
        detachDisplaySurface()
        if (attached) {
            runCatching { windowManager.removeViewImmediate(rootView) }
                .onFailure {
                    RootlessEngine.appendLog(
                        "收起小窗失败：${spec.label}（${it.message ?: it.javaClass.simpleName}）",
                    )
                }
            attached = false
        }
        collapsed = true
        onStateChanged()
    }

    private fun minimizeWindow() {
        if (closed || collapsed) return
        saveMemory()
        val mode = prefs.minimizeMode()
        collapse()
        if (mode != MinimizeMode.MINI_BALL) {
            RootlessEngine.appendLog("已收起小窗：${spec.label}")
            return
        }
        if (!Settings.canDrawOverlays(appContext)) {
            // Never call addView without the permission; the window stays in the collapsed list.
            val message = "无法显示悬浮球：缺少悬浮窗权限（${spec.label}）"
            RootlessEngine.appendLog(message)
            toast(message)
            return
        }
        val ball = RootlessMiniBall(appContext, spec.packageName, spec.userId, spec.label) {
            onMiniBallTapped()
        }
        if (ball.show()) {
            miniBall = ball
            RootlessEngine.appendLog("已收起为悬浮球：${spec.label}")
        } else {
            val message = "无法显示悬浮球：${spec.label}"
            RootlessEngine.appendLog(message)
            toast(message)
        }
    }

    private fun onMiniBallTapped() {
        if (closed) return
        if (!restore()) {
            RootlessEngine.appendLog("从悬浮球恢复小窗失败：${spec.label}")
        }
    }

    /** Closes the window for good: ball, overlay, virtual display, surfaces and callbacks are released. */
    fun close() {
        if (closed) return
        saveMemory()
        RootlessEngine.appendLog("关闭小窗：${spec.label}")
        cleanup(notifyDismissed = true)
    }

    private fun cleanup(notifyDismissed: Boolean) {
        if (closed) return
        closed = true
        miniBall?.dismiss()
        miniBall = null
        runCatching { virtualDisplay?.setSurface(null) }
        releaseDisplaySurface()
        boundTexture = null
        if (attached) {
            runCatching { windowManager.removeViewImmediate(rootView) }
            attached = false
        }
        // Drop the listeners so a late callback can never resurrect a closed window.
        runCatching { textureView.surfaceTextureListener = null }
        runCatching { topBar.setOnTouchListener(null) }
        runCatching { middleDragView.setOnTouchListener(null) }
        runCatching { leftScaleHandle.setOnTouchListener(null) }
        runCatching { rightScaleHandle.setOnTouchListener(null) }
        runCatching { leftDot.setOnTouchListener(null) }
        runCatching { rightDot.setOnTouchListener(null) }
        runCatching { textureView.setOnTouchListener(null) }
        runCatching { closeButton.setOnClickListener(null) }
        runCatching { backButton.setOnClickListener(null) }
        topActionButtons.forEach { button ->
            runCatching { button.setOnClickListener(null) }
        }
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        displayId = Display.INVALID_DISPLAY
        lastDisplayWidth = 0
        lastDisplayHeight = 0
        lastDisplayDensity = 0
        runCatching { scope.cancel() }
        if (notifyDismissed) onDismissed()
    }

    // ---------------------------------------------------------------------------------------------
    // Placement, geometry and memory
    // ---------------------------------------------------------------------------------------------

    private fun refreshScreenMetrics() {
        val display = runCatching { displayManager.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
            ?: return
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        runCatching { display.getRealMetrics(metrics) }
        if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
            screenWidth = metrics.widthPixels
            screenHeight = metrics.heightPixels
        }
    }

    /** Allowed content-size ranges for the current screen; always valid (min <= max). */
    private fun contentBounds(): Pair<IntRange, IntRange> {
        val maxWidth = screenWidth.coerceAtLeast(1)
        val maxHeight = (screenHeight - chromeHeight).coerceAtLeast(1)
        // Minimum width fits the bottom bar's close/back buttons, the left resize dot and the
        // right content-scale handle; minimum height is the generous 240px/120dp floor. Both are
        // clamped to the current screen.
        val minWidth = max(LuoPreferences.MIN_SIDE, dp(MIN_CONTENT_WIDTH_DP))
        val minHeight = max(LuoPreferences.MIN_SIDE, dp(MIN_CONTENT_HEIGHT_DP))
        return (min(maxWidth, minWidth)..maxWidth) to (min(maxHeight, minHeight)..maxHeight)
    }

    private fun clampContentSize(width: Int, height: Int): Pair<Int, Int> {
        val (widthRange, heightRange) = contentBounds()
        return width.coerceIn(widthRange.first, widthRange.last) to
            height.coerceIn(heightRange.first, heightRange.last)
    }

    private fun clampPosition() {
        val windowWidth = contentWidth.coerceAtLeast(1)
        val windowHeight = (contentHeight + chromeHeight).coerceAtLeast(1)
        posX = posX.coerceIn(0, max(0, screenWidth - windowWidth))
        posY = posY.coerceIn(0, max(0, screenHeight - windowHeight))
    }

    private fun placeWindow() {
        val (widthRange, heightRange) = contentBounds()
        val memory = prefs.windowMemory(spec.key)
        val placement = prefs.windowPlacement()
        val requestedWidth = memory?.widthPx ?: spec.widthPx
        val requestedHeight = memory?.heightPx ?: spec.heightPx
        contentWidth = requestedWidth.coerceIn(widthRange.first, widthRange.last)
        contentHeight = requestedHeight.coerceIn(heightRange.first, heightRange.last)
        // Content scale: the per-app memory wins (if it ever stored one), else the window config.
        densityDpi = (memory?.densityDpi?.takeIf { it > 0 } ?: spec.densityDpi)
            .coerceIn(LuoPreferences.MIN_DPI, LuoPreferences.MAX_DPI)
        val windowHeight = contentHeight + chromeHeight
        val offset = cascade * dp(CASCADE_OFFSET_DP)
        val centeredX = (screenWidth - contentWidth) / 2
        val centeredY = (screenHeight - windowHeight) / 2
        when {
            placement == WindowPlacement.MEMORY && memory != null -> {
                posX = memory.x
                posY = memory.y
            }
            placement == WindowPlacement.CENTER -> {
                posX = centeredX
                posY = centeredY
            }
            else -> {
                // CASCADE, or MEMORY without remembered geometry: the original cascade.
                posX = centeredX + offset
                posY = (centeredY + offset).coerceAtLeast(dp(CASCADE_MIN_Y_DP))
            }
        }
        clampPosition()
    }

    private fun buildWindowParams(): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        return WindowManager.LayoutParams(
            contentWidth,
            contentHeight + chromeHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = posX
            y = posY
            windowAnimations = android.R.style.Animation_Dialog
        }
    }

    /** Pushes the current content size / position to the overlay, the TextureView and the display. */
    private fun commitLiveGeometry() {
        clampPosition()
        val params = windowParams
        if (params != null) {
            params.width = contentWidth
            params.height = contentHeight + chromeHeight
            params.x = posX
            params.y = posY
            if (attached) {
                runCatching { windowManager.updateViewLayout(rootView, params) }
            }
        }
        val layoutParams = textureView.layoutParams
        if (layoutParams != null &&
            (layoutParams.width != contentWidth || layoutParams.height != contentHeight)
        ) {
            layoutParams.width = contentWidth
            layoutParams.height = contentHeight
            runCatching { textureView.layoutParams = layoutParams }
        }
        if (textureView.isAvailable) {
            runCatching { textureView.surfaceTexture?.setDefaultBufferSize(contentWidth, contentHeight) }
        }
        val display = virtualDisplay
        if (display != null && (lastDisplayWidth != contentWidth ||
                lastDisplayHeight != contentHeight ||
                lastDisplayDensity != densityDpi)
        ) {
            val resized = runCatching {
                display.resize(contentWidth, contentHeight, densityDpi)
            }.isSuccess
            if (resized) {
                lastDisplayWidth = contentWidth
                lastDisplayHeight = contentHeight
                lastDisplayDensity = densityDpi
            }
        }
    }

    /** Persists this app's current geometry. Only the per-app memory is written, never the defaults. */
    private fun saveMemory() {
        if (contentWidth <= 0 || contentHeight <= 0) return
        runCatching {
            prefs.saveWindowMemory(
                spec.key,
                WindowMemory(posX, posY, contentWidth, contentHeight, densityDpi),
            )
        }
    }

    private fun applyAppearance() {
        // RootlessWindowFrame paints the surface fill + thin inner border and clips the top bar,
        // the TextureView content and the bottom bar to one rounded outline (radius 0 = square).
        // There is no elevation, so no shadow can be cut off at the overlay window bounds.
        runCatching { windowFrame.cornerRadiusPx = dp(prefs.windowCornerRadiusDp()).toFloat() }
        rootView.alpha = prefs.windowOpacity().coerceIn(0.4f, 1f)
    }

    // ---------------------------------------------------------------------------------------------
    // Touch: drag and inject
    // ---------------------------------------------------------------------------------------------

    private fun handleDragEvent(event: MotionEvent, requireDragSlop: Boolean): Boolean {
        if (closed || collapsed) return false
        val params = windowParams ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                refreshScreenMetrics()
                dragDownRawX = event.rawX
                dragDownRawY = event.rawY
                dragOriginX = params.x
                dragOriginY = params.y
                dragging = !requireDragSlop
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - dragDownRawX
                val dy = event.rawY - dragDownRawY
                if (!dragging && requireDragSlop && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dragging = true
                }
                if (dragging) {
                    posX = dragOriginX + dx.roundToInt()
                    posY = dragOriginY + dy.roundToInt()
                    clampPosition()
                    params.x = posX
                    params.y = posY
                    runCatching { windowManager.updateViewLayout(rootView, params) }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) saveMemory()
                dragging = false
            }
        }
        return true
    }

    private fun injectTouch(event: MotionEvent) {
        if (closed || collapsed) return
        val id = displayId
        if (id == Display.INVALID_DISPLAY) return
        val service = RootlessEngine.controlServiceOrNull() ?: return
        val count = event.pointerCount
        if (count <= 0) return
        // Map from the TextureView's measured size (what the user actually touches) to the
        // virtual display's buffer, exactly like FreeformTouchMapper in Mi-Freeform.
        val viewWidth = textureView.width
        val viewHeight = textureView.height
        if (viewWidth <= 0 || viewHeight <= 0) return
        val pointerIds = IntArray(count) { event.getPointerId(it) }
        val xs = FloatArray(count) { event.getX(it) * contentWidth / viewWidth }
        val ys = FloatArray(count) { event.getY(it) * contentHeight / viewHeight }
        runCatching {
            service.touch(
                event.downTime,
                event.eventTime,
                event.action,
                pointerIds,
                xs,
                ys,
                event.metaState,
                event.source,
                event.flags,
                id,
            )
        }
    }

    private fun pressBack() {
        if (closed) return
        val id = displayId
        if (id == Display.INVALID_DISPLAY) return
        runCatching { RootlessEngine.controlServiceOrNull()?.pressBack(id) }
            .onFailure {
                RootlessEngine.appendLog("返回键注入失败：${it.message ?: it.javaClass.simpleName}")
            }
    }

    // ---------------------------------------------------------------------------------------------
    // Touch: scaling
    // ---------------------------------------------------------------------------------------------

    private enum class ScaleHandle(val horizontalSign: Int) {
        LEFT_SIDE(-1),
        RIGHT_SIDE(1),
        LEFT_DOT(-1),
    }

    private fun scaleModeFor(handle: ScaleHandle): ScaleMode =
        if (handle == ScaleHandle.LEFT_SIDE || handle == ScaleHandle.RIGHT_SIDE) {
            prefs.cornerScaleMode()
        } else {
            prefs.dotScaleMode()
        }

    private fun handleScaleTouch(handle: ScaleHandle, event: MotionEvent): Boolean {
        if (closed || collapsed) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                refreshScreenMetrics()
                activeScaleHandle = handle
                scaleStartRawX = event.rawX
                scaleStartRawY = event.rawY
                scaleStartWidth = contentWidth
                scaleStartHeight = contentHeight
                scaleStartRatio = if (contentHeight > 0) {
                    contentWidth.toFloat() / contentHeight.toFloat()
                } else {
                    1f
                }
                scaleMode = scaleModeFor(handle)
                scaleChanged = false
                lastScaleCommitUptime = 0L
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeScaleHandle != handle) return true
                applyScale(handle, event.rawX - scaleStartRawX, event.rawY - scaleStartRawY)
                if (scaleChanged) {
                    val now = SystemClock.uptimeMillis()
                    // A full updateViewLayout of a large overlay costs more than a frame; cap live
                    // commits to ~30fps. ACTION_UP always commits the exact final size.
                    if (now - lastScaleCommitUptime >= SCALE_COMMIT_INTERVAL_MS) {
                        lastScaleCommitUptime = now
                        commitLiveGeometry()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (activeScaleHandle == handle) {
                    if (scaleChanged) commitLiveGeometry()
                    activeScaleHandle = null
                    scaleChanged = false
                    saveMemory()
                }
                return true
            }
        }
        return false
    }

    private fun applyScale(handle: ScaleHandle, dx: Float, dy: Float) {
        val (widthRange, heightRange) = contentBounds()
        val newWidth: Int
        val newHeight: Int
        if (scaleMode == ScaleMode.FREE) {
            // Left handles: dragging left (dx < 0) widens. Right handles: dragging right widens.
            val widthDelta = if (handle.horizontalSign > 0) dx else -dx
            newWidth = (scaleStartWidth + widthDelta).roundToInt()
                .coerceIn(widthRange.first, widthRange.last)
            newHeight = (scaleStartHeight + dy).roundToInt()
                .coerceIn(heightRange.first, heightRange.last)
        } else {
            // Proportional: the height follows the finger and the width is derived from the aspect
            // ratio recorded when the gesture started, so the shape is preserved.
            val ratio = if (scaleStartRatio > 0f) scaleStartRatio else 1f
            val minimumHeight = max(heightRange.first, ceil(widthRange.first / ratio).toInt())
            val maximumHeight = min(heightRange.last, floor(widthRange.last / ratio).toInt())
            val height = if (minimumHeight <= maximumHeight) {
                (scaleStartHeight + dy).roundToInt()
                    .coerceIn(minimumHeight, maximumHeight)
            } else {
                (scaleStartHeight + dy).roundToInt()
                    .coerceIn(heightRange.first, heightRange.last)
            }
            newHeight = height
            newWidth = (height * ratio).roundToInt().coerceIn(widthRange.first, widthRange.last)
        }
        if (newWidth != contentWidth || newHeight != contentHeight) {
            contentWidth = newWidth
            contentHeight = newHeight
            scaleChanged = true
        }
    }

    /**
     * Bottom-bar right handle: content scale (VirtualDisplay density), not window size.
     *
     * Swipe up = zoom the app content in (larger density, more pixels per inch, same buffer),
     * swipe down = zoom out. Only `VirtualDisplay.resize(w, h, newDpi)` with the unchanged
     * content width/height is called, so the overlay window's pixel size and the touch mapping
     * stay exactly as they are. The new density is saved with the window memory on release.
     */
    private fun handleContentScaleTouch(event: MotionEvent): Boolean {
        if (closed || collapsed) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                contentScaleDragging = true
                contentScaleStartRawY = event.rawY
                contentScaleStartDpi = densityDpi
                contentScaleChanged = false
                lastContentScaleApplyUptime = 0L
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!contentScaleDragging) return true
                val dy = event.rawY - contentScaleStartRawY
                // Negative dy (swipe up) increases the density. 4 dpi per dp of travel gives the
                // full 160..640 range in roughly 120dp of dragging.
                val deltaDpi = (-dy / density * DPI_PER_DP).roundToInt()
                val target = (contentScaleStartDpi + deltaDpi)
                    .coerceIn(LuoPreferences.MIN_DPI, LuoPreferences.MAX_DPI)
                if (target != densityDpi) {
                    densityDpi = target
                    contentScaleChanged = true
                    val now = SystemClock.uptimeMillis()
                    // Live VirtualDisplay.resize capped to ~30fps: each resize re-lays out the app.
                    // ACTION_UP always applies the exact final density.
                    if (now - lastContentScaleApplyUptime >= SCALE_COMMIT_INTERVAL_MS) {
                        lastContentScaleApplyUptime = now
                        applyContentScale()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (contentScaleDragging) {
                    contentScaleDragging = false
                    if (contentScaleChanged) applyContentScale()
                    contentScaleChanged = false
                    saveMemory()
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val message = "内容缩放 $densityDpi dpi"
                        RootlessEngine.appendLog("${spec.label}：$message")
                        toast(message)
                    }
                }
                return true
            }
        }
        return false
    }

    /** Applies the current density to the running display without touching the window geometry. */
    private fun applyContentScale() {
        val display = virtualDisplay
        // Display not created yet: createVirtualDisplayAndLaunch() will pick up densityDpi.
        if (display == null) return
        val applied = runCatching {
            display.resize(contentWidth, contentHeight, densityDpi)
        }.isSuccess
        if (applied) {
            lastDisplayWidth = contentWidth
            lastDisplayHeight = contentHeight
            lastDisplayDensity = densityDpi
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Top-bar actions
    // ---------------------------------------------------------------------------------------------

    private fun refreshTopBarActions() {
        topActionButtons.forEachIndexed { slot, button ->
            applyTopBarIcon(button, prefs.topBarAction(slot))
        }
    }

    private fun applyTopBarIcon(button: ImageButton, action: WindowAction) {
        val icon = iconFor(action)
        if (icon != 0) {
            button.setImageResource(icon)
            button.contentDescription = labelFor(action)
            button.alpha = 1f
        } else {
            // NONE: hide the glyph but keep the button (same size, still clickable, does nothing).
            button.setImageDrawable(null)
            button.contentDescription = null
            button.alpha = 1f
        }
    }

    private fun iconFor(action: WindowAction): Int = when (action) {
        WindowAction.CLOSE -> R.drawable.ic_action_close
        WindowAction.FULL_SCREEN -> R.drawable.ic_action_full_screen
        WindowAction.MINIMIZE -> R.drawable.ic_action_minimize
        WindowAction.BACK -> R.drawable.ic_action_back
        WindowAction.SCREENSHOT -> R.drawable.ic_action_screenshot
        WindowAction.ROTATE -> R.drawable.ic_action_rotate
        WindowAction.CENTER -> R.drawable.ic_action_center
        WindowAction.NONE -> 0
    }

    private fun labelFor(action: WindowAction): String = when (action) {
        WindowAction.CLOSE -> "关闭小窗"
        WindowAction.FULL_SCREEN -> "全屏运行"
        WindowAction.MINIMIZE -> "收起小窗"
        WindowAction.BACK -> "返回"
        WindowAction.SCREENSHOT -> "截屏"
        WindowAction.ROTATE -> "旋转小窗"
        WindowAction.CENTER -> "居中"
        WindowAction.NONE -> "无操作"
    }

    private fun runAction(action: WindowAction) {
        if (closed || collapsed) return
        when (action) {
            WindowAction.CLOSE -> close()
            WindowAction.FULL_SCREEN -> moveToFullScreen()
            WindowAction.MINIMIZE -> minimizeWindow()
            WindowAction.BACK -> pressBack()
            WindowAction.SCREENSHOT -> captureScreenshot()
            WindowAction.ROTATE -> rotateWindow()
            WindowAction.CENTER -> centerWindow()
            WindowAction.NONE -> Unit
        }
    }

    private fun moveToFullScreen() {
        if (closed) return
        val command = "am start -n ${spec.packageName}/${spec.activityName} " +
            "--user ${spec.userId} --display 0"
        scope.launch {
            val result = withContext(Dispatchers.IO) { RootlessEngine.execShell(command) }
            if (closed) return@launch
            if (shellFailed(result)) {
                val detail = failureDetail(result)
                val message = "全屏启动失败：${spec.label}（${detail.take(120)}）"
                RootlessEngine.appendLog(message)
                runCatching {
                    Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
                }
            } else {
                RootlessEngine.appendLog("全屏运行：${spec.label}")
            }
            close()
        }
    }

    private fun rotateWindow() {
        if (closed || collapsed) return
        if (contentWidth <= 0 || contentHeight <= 0) return
        refreshScreenMetrics()
        val oldWidth = contentWidth
        val oldHeight = contentHeight
        val (newWidth, newHeight) = clampContentSize(oldHeight, oldWidth)
        contentWidth = newWidth
        contentHeight = newHeight
        clampPosition()
        commitLiveGeometry()
        saveMemory()
        RootlessEngine.appendLog(
            "旋转小窗：${spec.label}（$oldWidth×$oldHeight → $contentWidth×$contentHeight）",
        )
    }

    private fun centerWindow() {
        if (closed || collapsed) return
        refreshScreenMetrics()
        posX = (screenWidth - contentWidth) / 2
        posY = (screenHeight - (contentHeight + chromeHeight)) / 2
        clampPosition()
        commitLiveGeometry()
        saveMemory()
    }

    // ---------------------------------------------------------------------------------------------
    // Screenshot
    // ---------------------------------------------------------------------------------------------

    private fun captureScreenshot() {
        if (closed) return
        val bitmap = runCatching { textureView.bitmap }.getOrNull()
        if (bitmap == null) {
            RootlessEngine.appendLog("截屏失败：画面尚未就绪（${spec.label}）")
            toast("截屏失败")
            return
        }
        val displayName = "luo_freeform_${sanitize(spec.packageName)}_${System.currentTimeMillis()}.png"
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                val ok = saveBitmap(bitmap, displayName)
                runCatching { bitmap.recycle() }
                ok
            }
            if (saved) {
                val message = "已保存到相册：Pictures/$SCREENSHOT_ALBUM"
                RootlessEngine.appendLog("截屏已保存：${spec.label} → $message")
                toast(message)
            } else {
                RootlessEngine.appendLog("截屏保存失败：${spec.label}")
                toast("截屏失败")
            }
        }
    }

    private fun saveBitmap(bitmap: Bitmap, displayName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(bitmap, displayName)
            } else {
                // Pre-Q: the only public API is insertImage; it throws when storage permission is
                // missing, which is treated as a failed capture.
                @Suppress("DEPRECATION")
                val uri = MediaStore.Images.Media.insertImage(
                    appContext.contentResolver,
                    bitmap,
                    displayName,
                    SCREENSHOT_ALBUM,
                )
                !uri.isNullOrEmpty()
            }
        } catch (throwable: Throwable) {
            RootlessEngine.appendLog(
                "截屏写入失败：${throwable.message ?: throwable.javaClass.simpleName}",
            )
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveViaMediaStore(bitmap: Bitmap, displayName: String): Boolean {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$SCREENSHOT_ALBUM",
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        var uri: Uri? = null
        return try {
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            val stream = resolver.openOutputStream(uri) ?: return false
            stream.use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw IOException("PNG 编码失败")
                }
            }
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            true
        } catch (throwable: Throwable) {
            // Remove the empty row so the gallery never shows a broken image.
            uri?.let { runCatching { resolver.delete(it, null, null) } }
            RootlessEngine.appendLog(
                "截屏写入失败：${throwable.message ?: throwable.javaClass.simpleName}",
            )
            false
        }
    }

    private fun sanitize(packageName: String): String =
        packageName.replace(Regex("[^A-Za-z0-9_]"), "_").take(24).ifEmpty { "app" }

    private fun toast(message: String) {
        runCatching { Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show() }
    }

    // ---------------------------------------------------------------------------------------------
    // Virtual display and surface lifecycle
    // ---------------------------------------------------------------------------------------------

    /** Post-attach safety net; a no-op unless the surface is already available. */
    private fun boundHandler() {
        if (closed || collapsed || !attached) return
        if (!textureView.isAvailable) return
        handleSurfaceAvailable(textureView.surfaceTexture)
    }

    /**
     * Binds a fresh SurfaceTexture to the virtual display. First open / fallback: create the
     * display and launch the app. Restore: re-bind the existing display without relaunching.
     * Only when re-binding fails is the display dropped and recreated.
     */
    private fun handleSurfaceAvailable(texture: SurfaceTexture?) {
        if (texture == null) return
        if (closed || collapsed) return
        if (contentWidth <= 0 || contentHeight <= 0) return
        runCatching { texture.setDefaultBufferSize(contentWidth, contentHeight) }
        val existing = virtualDisplay
        if (existing != null) {
            if (attachExistingDisplay(existing, texture)) {
                // If the first launch is still in flight, keep the spinner until its result arrives;
                // marking the content visible here would show an empty frame and swallow "已打开".
                if (launchedOnce) {
                    markContentVisible()
                } else {
                    loadingView.visibility = View.VISIBLE
                    textureView.alpha = 0f
                }
                return
            }
            RootlessEngine.appendLog("重新挂载虚拟显示失败，回退重建：${spec.label}")
            runCatching { existing.setSurface(null) }
            runCatching { existing.release() }
            virtualDisplay = null
            displayId = Display.INVALID_DISPLAY
            boundTexture = null
            lastDisplayWidth = 0
            lastDisplayHeight = 0
            lastDisplayDensity = 0
            releaseDisplaySurface()
        }
        createVirtualDisplayAndLaunch(texture)
    }

    private fun attachExistingDisplay(display: VirtualDisplay, texture: SurfaceTexture): Boolean {
        if (boundTexture === texture) {
            return resizeDisplayIfNeeded(display)
        }
        val bound = runCatching {
            texture.setDefaultBufferSize(contentWidth, contentHeight)
            val surface = Surface(texture)
            releaseDisplaySurface()
            displaySurface = surface
            // VirtualDisplay.surface = setSurface(...); the old (dead) surface is replaced.
            display.surface = surface
            boundTexture = texture
        }.isSuccess
        if (!bound) {
            boundTexture = null
            releaseDisplaySurface()
            return false
        }
        return resizeDisplayIfNeeded(display)
    }

    private fun resizeDisplayIfNeeded(display: VirtualDisplay): Boolean {
        if (lastDisplayWidth == contentWidth &&
            lastDisplayHeight == contentHeight &&
            lastDisplayDensity == densityDpi
        ) {
            return true
        }
        val resized = runCatching {
            display.resize(contentWidth, contentHeight, densityDpi)
        }.isSuccess
        if (resized) {
            lastDisplayWidth = contentWidth
            lastDisplayHeight = contentHeight
            lastDisplayDensity = densityDpi
        }
        return resized
    }

    private fun createVirtualDisplayAndLaunch(texture: SurfaceTexture) {
        if (closed || collapsed) return
        val surface = runCatching { Surface(texture) }.getOrNull()
        if (surface == null) {
            RootlessEngine.emitEvent("无法创建虚拟显示表面：${spec.label}")
            close()
            return
        }
        releaseDisplaySurface()
        displaySurface = surface
        val display = runCatching {
            displayManager.createVirtualDisplay(
                "LuoFreeform-${spec.packageName}",
                contentWidth,
                contentHeight,
                densityDpi,
                surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
            )
        }.getOrNull()
        if (display == null) {
            releaseDisplaySurface()
            boundTexture = null
            RootlessEngine.emitEvent("无法创建虚拟显示：${spec.label}")
            close()
            return
        }
        virtualDisplay = display
        displayId = display.display.displayId
        boundTexture = texture
        lastDisplayWidth = contentWidth
        lastDisplayHeight = contentHeight
        lastDisplayDensity = densityDpi
        RootlessEngine.appendLog(
            "虚拟显示已创建：${contentWidth}×${contentHeight} @${densityDpi}dpi，displayId=$displayId",
        )
        launchApp()
    }

    private fun launchApp() {
        val id = displayId
        if (id == Display.INVALID_DISPLAY) return
        val command = "am start -n ${spec.packageName}/${spec.activityName} " +
            "--user ${spec.userId} --display $id"
        loadingView.visibility = View.VISIBLE
        textureView.alpha = 0f
        scope.launch {
            val result = withContext(Dispatchers.IO) { RootlessEngine.execShell(command) }
            if (closed) return@launch
            if (shellFailed(result)) {
                val detail = failureDetail(result)
                val message = "打开失败：${spec.label}（${detail.take(120)}）"
                RootlessEngine.emitEvent(message)
                runCatching { Toast.makeText(appContext, message, Toast.LENGTH_LONG).show() }
                close()
            } else {
                val firstLaunch = !launchedOnce
                markContentVisible()
                if (firstLaunch) RootlessEngine.emitEvent("已打开：${spec.label}")
            }
        }
    }

    private fun markContentVisible() {
        launchedOnce = true
        loadingView.visibility = View.GONE
        textureView.alpha = 1f
    }

    private fun detachDisplaySurface() {
        runCatching { virtualDisplay?.setSurface(null) }
        releaseDisplaySurface()
        boundTexture = null
    }

    private fun releaseDisplaySurface() {
        val surface = displaySurface
        displaySurface = null
        if (surface != null) runCatching { surface.release() }
    }

    private fun shellFailed(result: ShellResult): Boolean {
        if (!result.isSuccess) return true
        val output = result.output
        return output.contains("Error", ignoreCase = true) ||
            output.contains("Exception", ignoreCase = true) ||
            output.contains("does not exist", ignoreCase = true)
    }

    private fun failureDetail(result: ShellResult): String {
        val lines = result.output.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return lines.firstOrNull {
            it.contains("Error", ignoreCase = true) || it.contains("Exception", ignoreCase = true)
        } ?: lines.firstOrNull() ?: "exit=${result.exitCode}"
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private companion object {
        // close 36 + left dot 28 + zoom handle 40 + back 36 + 2*2 padding = 144dp fixed chrome.
        const val MIN_CONTENT_WIDTH_DP = 144
        const val MIN_CONTENT_HEIGHT_DP = 120
        /** Content-scale gesture sensitivity: density delta (dpi) per dp of vertical travel. */
        const val DPI_PER_DP = 4f
        const val CASCADE_OFFSET_DP = 24
        const val CASCADE_MIN_Y_DP = 16
        const val SCALE_COMMIT_INTERVAL_MS = 33L
        const val SCREENSHOT_ALBUM = "落·小窗"
    }
}
