package com.luoxiaochuang.rootless

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import com.luoxiaochuang.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One root-free freeform window.
 *
 * A private virtual display is rendered into a TextureView inside a TYPE_APPLICATION_OVERLAY
 * window. The target app is launched on the virtual display by the Shizuku control service;
 * touches are mapped from the TextureView to the virtual display's pixel space and injected
 * through the same service. This is the VirtualDisplay + Shizuku approach used by Mi-Freeform
 * 2.5.x, not the system freeform windowing mode (which many phones disable).
 */
class RootlessFreeformWindow(
    context: Context,
    private val spec: RootlessWindowSpec,
    private val cascade: Int,
    private val onDismissed: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val density = appContext.resources.displayMetrics.density

    private val rootView: View
    private val textureView: TextureView
    private val loadingView: ProgressBar
    private val topBar: View
    private val chromeHeight: Int

    private var screenWidth = 0
    private var screenHeight = 0
    private var contentWidth = 0
    private var contentHeight = 0
    private var virtualDisplay: VirtualDisplay? = null
    private var displaySurface: Surface? = null
    private var displayId = Display.INVALID_DISPLAY
    private var windowParams: WindowManager.LayoutParams? = null
    private var attached = false
    private var dismissed = false

    private var dragDownX = 0f
    private var dragDownY = 0f
    private var dragWindowX = 0
    private var dragWindowY = 0

    init {
        val inflater = LayoutInflater.from(appContext)
        rootView = inflater.inflate(R.layout.view_rootless_window, null)
        textureView = rootView.findViewById(R.id.textureView)
        loadingView = rootView.findViewById(R.id.loadingView)
        topBar = rootView.findViewById(R.id.topBar)
        chromeHeight = appContext.resources.getDimensionPixelSize(R.dimen.rootless_top_bar_height) +
            appContext.resources.getDimensionPixelSize(R.dimen.rootless_bottom_bar_height)

        rootView.findViewById<ImageButton>(R.id.closeButton).setOnClickListener { dismiss() }
        rootView.findViewById<ImageButton>(R.id.backButton).setOnClickListener { pressBack() }
        topBar.setOnTouchListener { _, event -> handleDrag(event) }
        textureView.setOnTouchListener { _, event ->
            injectTouch(event)
            true
        }
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                surface.setDefaultBufferSize(contentWidth, contentHeight)
                startVirtualDisplay(surface)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                surface.setDefaultBufferSize(contentWidth, contentHeight)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
    }

    fun show(): Boolean {
        if (dismissed) return false
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return false
        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels

        val maxContentHeight = max(240, screenHeight - chromeHeight - dp(48))
        val maxContentWidth = max(240, min(screenWidth - dp(8), maxContentHeight - dp(48)))
        contentWidth = spec.widthPx.coerceIn(240, maxContentWidth)
        val minHeight = min(maxContentHeight, contentWidth + dp(80))
        contentHeight = spec.heightPx.coerceIn(min(minHeight, maxContentHeight), maxContentHeight)

        textureView.layoutParams = FrameLayout.LayoutParams(contentWidth, contentHeight)

        val totalHeight = contentHeight + chromeHeight
        val offset = cascade * dp(24)
        val x = ((screenWidth - contentWidth) / 2 + offset).coerceIn(0, max(0, screenWidth - contentWidth))
        val y = ((screenHeight - totalHeight) / 2 + offset)
            .coerceIn(dp(16), max(dp(16), screenHeight - totalHeight))

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        val params = WindowManager.LayoutParams(
            contentWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            windowAnimations = android.R.style.Animation_Dialog
        }
        windowParams = params

        return try {
            windowManager.addView(rootView, params)
            attached = true
            true
        } catch (throwable: Throwable) {
            RootlessEngine.appendLog("无法显示小窗：${throwable.message ?: throwable.javaClass.simpleName}")
            cleanup()
            false
        }
    }

    private fun startVirtualDisplay(surfaceTexture: SurfaceTexture) {
        if (dismissed || displayId != Display.INVALID_DISPLAY) return
        if (contentWidth <= 0 || contentHeight <= 0) return
        val surface = Surface(surfaceTexture)
        displaySurface = surface
        val display = runCatching {
            displayManager.createVirtualDisplay(
                "LuoFreeform-${spec.packageName}",
                contentWidth,
                contentHeight,
                spec.densityDpi,
                surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
            )
        }.getOrNull()
        if (display == null) {
            RootlessEngine.emitEvent("无法创建虚拟显示：${spec.label}")
            cleanup()
            return
        }
        virtualDisplay = display
        displayId = display.display.displayId
        RootlessEngine.appendLog(
            "虚拟显示已创建：${contentWidth}×${contentHeight} @${spec.densityDpi}dpi，displayId=$displayId",
        )
        launchApp()
    }

    private fun launchApp() {
        val id = displayId
        if (id == Display.INVALID_DISPLAY) return
        val command = "am start -n ${spec.packageName}/${spec.activityName} " +
            "--user ${spec.userId} --display $id"
        scope.launch {
            val result = withContext(Dispatchers.IO) { RootlessEngine.execShell(command) }
            if (dismissed) return@launch
            val lines = result.output.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val failed = !result.isSuccess ||
                result.output.contains("Error", ignoreCase = true) ||
                result.output.contains("Exception", ignoreCase = true) ||
                result.output.contains("does not exist", ignoreCase = true)
            if (failed) {
                val detail = lines.firstOrNull {
                    it.contains("Error", ignoreCase = true) || it.contains("Exception", ignoreCase = true)
                } ?: lines.firstOrNull() ?: "exit=${result.exitCode}"
                val message = "打开失败：${spec.label}（${detail.take(120)}）"
                RootlessEngine.emitEvent(message)
                Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
                dismiss()
            } else {
                loadingView.visibility = View.GONE
                textureView.alpha = 1f
                RootlessEngine.emitEvent("已打开：${spec.label}")
            }
        }
    }

    private fun injectTouch(event: MotionEvent) {
        if (dismissed) return
        val id = displayId
        if (id == Display.INVALID_DISPLAY) return
        val service = RootlessEngine.controlServiceOrNull() ?: return
        val count = event.pointerCount
        if (count <= 0) return
        val viewWidth = textureView.width.coerceAtLeast(1)
        val viewHeight = textureView.height.coerceAtLeast(1)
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
        if (dismissed) return
        val id = displayId
        if (id == Display.INVALID_DISPLAY) return
        runCatching { RootlessEngine.controlServiceOrNull()?.pressBack(id) }
    }

    private fun handleDrag(event: MotionEvent): Boolean {
        val params = windowParams ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragDownX = event.rawX
                dragDownY = event.rawY
                dragWindowX = params.x
                dragWindowY = params.y
            }
            MotionEvent.ACTION_MOVE -> {
                val width = rootView.width.takeIf { it > 0 } ?: contentWidth
                val height = rootView.height.takeIf { it > 0 } ?: (contentHeight + chromeHeight)
                params.x = (dragWindowX + (event.rawX - dragDownX).toInt())
                    .coerceIn(0, max(0, screenWidth - width))
                params.y = (dragWindowY + (event.rawY - dragDownY).toInt())
                    .coerceIn(0, max(0, screenHeight - height))
                runCatching { windowManager.updateViewLayout(rootView, params) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> Unit
        }
        return true
    }

    private fun dismiss() {
        if (dismissed) return
        RootlessEngine.appendLog("关闭小窗：${spec.label}")
        cleanup()
    }

    private fun cleanup() {
        if (dismissed) return
        dismissed = true
        scope.cancel()
        if (attached) {
            runCatching { windowManager.removeViewImmediate(rootView) }
            attached = false
        }
        runCatching { virtualDisplay?.release() }
        runCatching { displaySurface?.release() }
        virtualDisplay = null
        displaySurface = null
        displayId = Display.INVALID_DISPLAY
        onDismissed()
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

}
