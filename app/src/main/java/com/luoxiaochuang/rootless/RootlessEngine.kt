package com.luoxiaochuang.rootless

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.luoxiaochuang.BuildConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RootlessState {
    UNKNOWN,
    SHIZUKU_NOT_INSTALLED,
    SHIZUKU_NOT_RUNNING,
    PERMISSION_REQUIRED,
    BINDING,
    READY,
    BIND_FAILED,
}

data class ShellResult(
    val exitCode: Int,
    val output: String,
) {
    val isSuccess: Boolean get() = exitCode == 0
}

/**
 * Root-free backend: Shizuku authorization -> shell-identity control service.
 *
 * No root and no Zygisk module are required. The app creates a virtual display locally and asks
 * the Shizuku-launched control service to start the target app on that display; touch and back
 * events are injected by the same service. This is the mechanism used by Mi-Freeform 2.5.x.
 */
object RootlessEngine {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE = 0x4C55
    private const val TAG = "RootlessEngine"
    private const val MAX_LOG_CHARS = 32_000

    private lateinit var appContext: Context
    private var initialized = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(RootlessState.UNKNOWN)
    val state: StateFlow<RootlessState> = _state.asStateFlow()

    private val _logs = MutableStateFlow("")
    val logs: StateFlow<String> = _logs.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    @Volatile
    private var controlService: IControlService? = null

    @Volatile
    private var binding = false

    private val logLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            binding = false
            if (service == null) {
                bindFailed("Shizuku 返回了空的控制服务")
                return
            }
            val candidate = IControlService.Stub.asInterface(service)
            val ready = runCatching { candidate.init() }.getOrElse { throwable ->
                appendLog("初始化 Shizuku 控制服务失败：${throwable.message ?: throwable.javaClass.simpleName}")
                false
            }
            if (ready) {
                controlService = candidate
                setState(RootlessState.READY)
                appendLog("Shizuku 控制服务已连接")
            } else {
                controlService = null
                bindFailed("输入服务不可用，可能是系统限制了 INPUT 服务")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            controlService = null
            binding = false
            appendLog("Shizuku 控制服务已断开")
            if (initialized) {
                refresh()
            }
        }

        override fun onBindingDied(name: ComponentName?) {
            controlService = null
            binding = false
            appendLog("Shizuku 控制服务绑定失效")
            if (initialized) {
                refresh()
            }
        }

        override fun onNullBinding(name: ComponentName?) {
            controlService = null
            binding = false
            bindFailed("Shizuku 没有成功启动用户服务")
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        appendLog("检测到 Shizuku 服务")
        refresh()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        controlService = null
        binding = false
        appendLog("Shizuku 服务已断开")
        setState(
            if (isShizukuInstalled()) RootlessState.SHIZUKU_NOT_RUNNING
            else RootlessState.SHIZUKU_NOT_INSTALLED,
        )
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE) {
            appendLog(
                if (grantResult == PackageManager.PERMISSION_GRANTED) "已获得 Shizuku 授权"
                else "Shizuku 授权被拒绝",
            )
            refresh()
        }
    }

    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        initialized = true
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener, mainHandler)
        Shizuku.addBinderDeadListener(binderDeadListener, mainHandler)
        Shizuku.addRequestPermissionResultListener(permissionListener, mainHandler)
        refresh()
    }

    private fun isShizukuInstalled(): Boolean {
        return runCatching {
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    private fun userServiceArgs(): Shizuku.UserServiceArgs {
        return Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, ControlService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("rootless")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private fun releaseControlService() {
        val hadBinding = binding || controlService != null
        controlService = null
        binding = false
        if (hadBinding && runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            runCatching { Shizuku.unbindUserService(userServiceArgs(), serviceConnection, true) }
        }
    }

    private fun bindFailed(message: String) {
        controlService = null
        binding = false
        appendLog(message)
        setState(RootlessState.BIND_FAILED)
    }

    private fun permissionGranted(): Boolean {
        return runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun refresh() {
        if (!initialized) return
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            releaseControlService()
            setState(
                if (isShizukuInstalled()) RootlessState.SHIZUKU_NOT_RUNNING
                else RootlessState.SHIZUKU_NOT_INSTALLED,
            )
            return
        }
        if (!permissionGranted()) {
            releaseControlService()
            setState(RootlessState.PERMISSION_REQUIRED)
            return
        }
        if (controlService != null) {
            setState(RootlessState.READY)
            return
        }
        if (binding) {
            setState(RootlessState.BINDING)
            return
        }
        setState(RootlessState.BINDING)
        appendLog("正在连接 Shizuku 控制服务")
        binding = true
        runCatching {
            Shizuku.bindUserService(userServiceArgs(), serviceConnection)
        }.onFailure { throwable ->
            binding = false
            bindFailed("绑定 Shizuku 控制服务失败：${throwable.message ?: throwable.javaClass.simpleName}")
        }
    }

    fun requestShizukuPermission() {
        if (!initialized) return
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            appendLog("Shizuku 未运行，无法发起授权")
            refresh()
            return
        }
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
            .onSuccess { appendLog("已向 Shizuku 发起授权请求") }
            .onFailure {
                appendLog("发起 Shizuku 授权失败：${it.message ?: it.javaClass.simpleName}")
                refresh()
            }
    }

    fun openShizuku(): Boolean {
        if (!initialized) return false
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        val intent = launchIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun controlServiceOrNull(): IControlService? = controlService

    fun isReady(): Boolean = _state.value == RootlessState.READY && controlService != null

    fun execShell(command: String): ShellResult {
        val service = controlService ?: return ShellResult(-1, "Shizuku 控制服务未就绪")
        val raw = try {
            service.execShell(command)
        } catch (throwable: Throwable) {
            appendLog("命令执行失败：${throwable.message ?: throwable.javaClass.simpleName}")
            return ShellResult(-1, throwable.message ?: throwable.javaClass.simpleName)
        }
        val result = parseShellResult(raw.orEmpty())
        appendLog("$ $command")
        if (result.output.isNotBlank()) appendLog(result.output)
        return result
    }

    fun emitEvent(message: String) {
        appendLog(message)
        _events.tryEmit(message)
    }

    fun appendLog(message: String) {
        if (message.isBlank()) return
        synchronized(logLock) {
            val stamp = timeFormat.format(Date())
            val entry = "$stamp $message"
            val current = _logs.value
            val combined = if (current.isEmpty()) entry else "$current\n$entry"
            _logs.value = if (combined.length > MAX_LOG_CHARS) combined.takeLast(MAX_LOG_CHARS) else combined
        }
    }

    fun clearLogs() {
        synchronized(logLock) {
            _logs.value = ""
        }
    }

    private fun setState(newState: RootlessState) {
        val previous = _state.value
        if (previous == newState) return
        _state.value = newState
        if (previous != RootlessState.UNKNOWN) {
            appendLog("引擎状态：${label(previous)} → ${label(newState)}")
        }
    }

    private fun label(state: RootlessState): String = when (state) {
        RootlessState.UNKNOWN -> "检测中"
        RootlessState.SHIZUKU_NOT_INSTALLED -> "未安装 Shizuku"
        RootlessState.SHIZUKU_NOT_RUNNING -> "Shizuku 未运行"
        RootlessState.PERMISSION_REQUIRED -> "等待授权"
        RootlessState.BINDING -> "正在连接"
        RootlessState.READY -> "已就绪"
        RootlessState.BIND_FAILED -> "连接失败"
    }

    /**
     * ControlService always returns "exit=<code>\n<stdout+stderr>". Keep the parser pure so it is
     * easy to unit-test and so a malformed result is reported instead of silently treated as success.
     */
    internal fun parseShellResult(raw: String): ShellResult {
        val newline = raw.indexOf('\n')
        val header = if (newline >= 0) raw.substring(0, newline) else raw
        val code = header.removePrefix("exit=").trim().toIntOrNull() ?: -1
        val output = if (newline >= 0) raw.substring(newline + 1).trimEnd() else ""
        return ShellResult(code, output)
    }
}
