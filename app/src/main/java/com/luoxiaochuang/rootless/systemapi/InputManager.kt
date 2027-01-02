package com.luoxiaochuang.rootless.systemapi

import android.annotation.SuppressLint
import android.os.IInterface
import android.view.InputEvent
import java.lang.reflect.Method

/**
 * Reflection wrapper around the platform IInputManager proxy.
 *
 * The two methods we need have kept their names and signatures from Android 8 through recent
 * releases: injectInputEvent(InputEvent, int) and InputEvent#setDisplayId(int). Calling them
 * reflectively on the platform's own proxy is what makes the root-free window independent of
 * the AIDL transaction layout of a particular Android version.
 */
@SuppressLint("DiscouragedPrivateApi", "PrivateApi")
class InputManager(private val manager: IInterface) {
    private var injectInputEventMethod: Method? = null
    private var setDisplayIdMethod: Method? = null

    private fun getInjectInputEventMethod(): Method? {
        if (injectInputEventMethod == null) {
            injectInputEventMethod = runCatching {
                manager.javaClass.getMethod(
                    "injectInputEvent",
                    InputEvent::class.java,
                    Int::class.javaPrimitiveType,
                )
            }.getOrNull()
        }
        return injectInputEventMethod
    }

    private fun getSetDisplayIdMethod(): Method? {
        if (setDisplayIdMethod == null) {
            setDisplayIdMethod = runCatching {
                InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
            }.getOrNull()
        }
        return setDisplayIdMethod
    }

    private fun setDisplayId(inputEvent: InputEvent, displayId: Int): Boolean {
        return runCatching {
            getSetDisplayIdMethod()?.invoke(inputEvent, displayId)
            true
        }.getOrDefault(false)
    }

    fun injectInputEvent(inputEvent: InputEvent, displayId: Int): Boolean {
        if (!setDisplayId(inputEvent, displayId)) return false
        return runCatching {
            val method = getInjectInputEventMethod() ?: return false
            method.invoke(manager, inputEvent, 0) as? Boolean ?: false
        }.getOrDefault(false)
    }
}
