package com.luoxiaochuang.rootless.systemapi

import android.annotation.SuppressLint
import android.os.IBinder
import android.os.IInterface
import java.lang.reflect.Method

/**
 * Borrows the platform's hidden input-manager interface from inside the Shizuku user service.
 *
 * The user-service process runs with shell identity and is documented by Shizuku as free from
 * non-SDK restrictions, so reflecting the platform's own Stub avoids shipping version-specific
 * AIDL transaction numbers for every Android release.
 */
@SuppressLint("DiscouragedPrivateApi", "PrivateApi")
class ServiceManager {
    private var inputManager: InputManager? = null

    private val getServiceMethod: Method? = try {
        Class.forName("android.os.ServiceManager").getDeclaredMethod("getService", String::class.java).apply {
            isAccessible = true
        }
    } catch (throwable: Throwable) {
        null
    }

    private fun getService(service: String, type: String): IInterface? {
        return try {
            val binder = getServiceMethod?.invoke(null, service) as? IBinder ?: return null
            val asInterface = Class.forName("$type\$Stub").getMethod("asInterface", IBinder::class.java)
            asInterface.invoke(null, binder) as? IInterface
        } catch (throwable: Throwable) {
            null
        }
    }

    fun getInputManager(): InputManager? {
        if (inputManager == null) {
            val service = getService("input", "android.hardware.input.IInputManager") ?: return null
            inputManager = InputManager(service)
        }
        return inputManager
    }
}
