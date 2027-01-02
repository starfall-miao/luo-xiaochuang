package com.luoxiaochuang.rootless

import android.annotation.SuppressLint
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.luoxiaochuang.rootless.systemapi.InputManager
import com.luoxiaochuang.rootless.systemapi.ServiceManager
import kotlin.math.min

/**
 * Runs inside Shizuku's shell-identity user-service process.
 *
 * It owns the privileged parts of the root-free engine:
 *  - executing `am` commands as the shell user (launching an app on a virtual display),
 *  - injecting touch/back events into that display.
 *
 * The core mechanism and the reflection-based input bridge are adapted from Mi-Freeform's
 * root-free 2.5 branch (GPL-3.0), with proper event timestamps and pointer ids added here so
 * drags and multi-touch gestures do not arrive as unrelated taps.
 */
class ControlService : IControlService.Stub() {
    @Volatile
    private var inputManager: InputManager? = null

    override fun init(): Boolean {
        return try {
            inputManager = ServiceManager().getInputManager()
            inputManager != null
        } catch (throwable: Throwable) {
            Log.w(TAG, "init failed", throwable)
            false
        }
    }

    override fun execShell(command: String): String = ShellRunner.exec(command)

    override fun pressBack(displayId: Int) {
        val manager = inputManager ?: return
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)
        val up = KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)
        runCatching {
            val setSource = KeyEvent::class.java.getMethod("setSource", Int::class.javaPrimitiveType)
            setSource.invoke(down, InputDevice.SOURCE_KEYBOARD)
            setSource.invoke(up, InputDevice.SOURCE_KEYBOARD)
            manager.injectInputEvent(down, displayId)
            manager.injectInputEvent(up, displayId)
        }.onFailure { Log.w(TAG, "pressBack failed", it) }
    }

    @SuppressLint("Recycle")
    override fun touch(
        downTime: Long,
        eventTime: Long,
        action: Int,
        pointerIds: IntArray,
        xs: FloatArray,
        ys: FloatArray,
        metaState: Int,
        source: Int,
        flags: Int,
        displayId: Int,
    ) {
        val manager = inputManager ?: return
        val count = min(pointerIds.size, min(xs.size, ys.size))
        if (count <= 0) return

        val properties = Array(count) { index ->
            MotionEvent.PointerProperties().apply {
                id = pointerIds[index]
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(count) { index ->
            MotionEvent.PointerCoords().apply {
                x = xs[index]
                y = ys[index]
                pressure = 1f
                size = 1f
            }
        }

        val event = runCatching {
            MotionEvent.obtain(
                downTime,
                eventTime,
                action,
                count,
                properties,
                coords,
                metaState,
                0,
                1f,
                1f,
                -1,
                0,
                source,
                flags,
            )
        }.getOrNull() ?: return

        try {
            manager.injectInputEvent(event, displayId)
        } catch (throwable: Throwable) {
            Log.w(TAG, "touch failed", throwable)
        } finally {
            event.recycle()
        }
    }

    companion object {
        private const val TAG = "LuoRootlessControl"
    }
}
