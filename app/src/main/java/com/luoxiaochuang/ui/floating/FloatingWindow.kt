package com.luoxiaochuang.ui.floating

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.PixelFormat
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.luoxiaochuang.R
import com.luoxiaochuang.room.FreeFormAppsEntity
import com.luoxiaochuang.utils.PackageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.Comparator

/**
 * 小窗面板（overlay 窗口）。
 *
 * 面板直接以 TYPE_APPLICATION_OVERLAY 窗口呈现，不再依赖 Activity 或旧的面板单例服务：
 *  - 侧边栏手柄点击 → [toggle]（直接在当前进程显示/关闭）；
 *  - FloatingActivity（磁贴、通知、ASSIST）→ 同样走 [toggle]，不会叠加第二个面板。
 *
 * [onShown] 在覆盖层真正添加到 WindowManager 之后回调，[onDismissed] 在面板关闭（或显示失败）时
 * 回调恰好一次；两者都在主线程调用。
 */
class FloatingWindow(
    private val context: Context,
    private val isLeft: Boolean,
    private val onShown: (() -> Unit)? = null,
    private val onDismissed: (() -> Unit)? = null,
) {
    private val scope = MainScope()
    private val windowManager: WindowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val launcherApps: LauncherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager: UserManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val userHandleMap = HashMap<Int, UserHandle>()
    private val floatingViewModel = FloatingViewModel(context)
    private var allFreeFormApps: ArrayList<FreeFormAppsEntity>? = null
    private var floatingView: View? = null
    private val floatingViewLayoutParams = WindowManager.LayoutParams()
    private var adapter: ChooseAppFloatingAdapter? = null
    private var windowsJob: Job? = null
    private var shown = false
    private var dismissed = false

    init {
        if (current != null) {
            // Never stack a second panel; use toggle()/dismiss() from new callers.
            dismissed = true
        } else {
            current = this
            runCatching {
                userManager.userProfiles.forEach {
                    userHandleMap[com.luoxiaochuang.systemapi.UserHandle.getUserId(it)] = it
                }
            }
            showFloatingView()
        }
    }

    private fun showFloatingView() {
        if (dismissed || shown) return
        // Android 14: a rejected addView without overlay permission can poison the process (all
        // later overlay windows get hidden). Check right before attaching the view.
        if (!runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)) {
            Toast.makeText(context, "请先授予「显示在其他应用上层」权限", Toast.LENGTH_SHORT).show()
            cleanup()
            return
        }
        val view = runCatching {
            LayoutInflater.from(context).inflate(R.layout.view_floating, null, false)
        }.getOrNull()
        if (view == null) {
            cleanup()
            return
        }
        floatingView = view
        floatingViewLayoutParams.apply {
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            format = PixelFormat.RGBA_8888
            gravity = Gravity.CENTER_VERTICAL
            windowAnimations = if (isLeft) R.style.FloatingViewLeftAnim else R.style.FloatingViewRightAnim
        }

        // The adapter is attached immediately with an empty mutable list; the pinned apps are
        // loaded from Room right after the overlay is on screen, so the panel opens instantly.
        val apps = ArrayList<FreeFormAppsEntity>()
        allFreeFormApps = apps
        setFloatingViewContent(view, apps)

        // Click outside the card closes the panel.
        view.setOnClickListener { removeWindow() }

        val added = runCatching {
            windowManager.addView(view, floatingViewLayoutParams)
        }.isSuccess
        if (!added) {
            Toast.makeText(context, "无法显示悬浮面板", Toast.LENGTH_SHORT).show()
            cleanup()
            return
        }
        shown = true
        runCatching { onShown?.invoke() }
        observeRunningWindows()
        loadPinnedApps(apps)
    }

    /** Loads the pinned quick apps and fills the adapter list once the database answers. */
    private fun loadPinnedApps(apps: ArrayList<FreeFormAppsEntity>) {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { floatingViewModel.getAllFreeFormApps().first() }.getOrNull()
            }.orEmpty()
            if (dismissed) return@launch
            apps.clear()
            apps.addAll(loaded)

            // Drop apps that have been uninstalled since they were pinned to the panel.
            val noInstallAppsList = ArrayList<FreeFormAppsEntity>()
            apps.forEach {
                if (it.userId == 0) {
                    if (!PackageUtils.hasInstallThisPackage(it.packageName, context.packageManager)) {
                        noInstallAppsList.add(it)
                    }
                } else {
                    val userHandle = userHandleMap[it.userId] ?: userHandleMap[0]
                    if (userHandle == null ||
                        !PackageUtils.hasInstallThisPackageWithUserId(it.packageName, launcherApps, userHandle)
                    ) {
                        noInstallAppsList.add(it)
                    }
                }
            }
            apps.removeAll(noInstallAppsList)
            Collections.sort(apps, AppsComparable())
            runCatching { adapter?.notifyDataSetChanged() }

            if (noInstallAppsList.isNotEmpty()) {
                // Delete not-installed apps from the database.
                scope.launch(Dispatchers.IO) {
                    runCatching { floatingViewModel.deleteNotInstall(noInstallAppsList) }
                }
            }
        }
    }

    /** Collects RootlessWindowManager.windows and feeds the panel adapter. */
    private fun observeRunningWindows() {
        windowsJob?.cancel()
        windowsJob = scope.launch {
            floatingViewModel.runningWindows().collect { windows ->
                if (!dismissed) {
                    adapter?.submitWindows(windows)
                }
            }
        }
    }

    private fun setFloatingViewContent(root: View, apps: ArrayList<FreeFormAppsEntity>) {
        val recyclerAppsLayout = LayoutInflater.from(context).inflate(R.layout.view_choose_app, null, false)
        val recyclerView: RecyclerView = recyclerAppsLayout.findViewById(R.id.recycler_view)

        if (isLeft) {
            root.findViewById<LinearLayout>(R.id.recycler_view_contain_left)?.addView(recyclerAppsLayout)
        } else {
            root.findViewById<LinearLayout>(R.id.recycler_view_contain_right)?.addView(recyclerAppsLayout)
        }

        val panelAdapter = ChooseAppFloatingAdapter(
            context,
            floatingViewModel,
            apps,
            object : ClickListener() {
                override fun onClick() {
                    removeWindow()
                }
            }
        )
        adapter = panelAdapter
        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter = panelAdapter
    }

    /** Closes the panel. Safe to call multiple times. */
    fun dismiss() {
        removeWindow()
    }

    private fun removeWindow() {
        if (dismissed) return
        cleanup()
    }

    /** Removes the overlay window and releases everything this panel registered. */
    private fun cleanup() {
        if (dismissed) return
        dismissed = true
        windowsJob?.cancel()
        windowsJob = null
        adapter = null
        val view = floatingView
        floatingView = null
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
        }
        if (current === this) current = null
        scope.cancel()
        runCatching { onDismissed?.invoke() }
    }

    abstract class ClickListener {
        open fun onClick() {}
    }

    inner class AppsComparable : Comparator<FreeFormAppsEntity> {
        override fun compare(o1: FreeFormAppsEntity?, o2: FreeFormAppsEntity?): Int {
            return (o1?.sortNum ?: 0).compareTo(o2?.sortNum ?: 0)
        }
    }

    companion object {
        @Volatile
        private var current: FloatingWindow? = null

        /** True while a panel is on screen or being prepared. */
        fun isShowing(): Boolean = current?.dismissed == false

        /**
         * Shows a panel when none is showing. Returns true when a new panel was started, false when
         * a panel was already showing (never stacks).
         */
        fun show(
            context: Context,
            isLeft: Boolean,
            onShown: (() -> Unit)? = null,
            onDismissed: (() -> Unit)? = null,
        ): Boolean {
            if (isShowing()) return false
            FloatingWindow(context.applicationContext, isLeft, onShown, onDismissed)
            return true
        }

        /**
         * Toggles the panel: closes the current one if it is showing, otherwise opens a new one.
         * Returns true when the panel is now (being) shown, false when it was dismissed.
         */
        fun toggle(
            context: Context,
            isLeft: Boolean,
            onShown: (() -> Unit)? = null,
            onDismissed: (() -> Unit)? = null,
        ): Boolean {
            val existing = current
            if (existing != null && !existing.dismissed) {
                existing.dismiss()
                return false
            }
            FloatingWindow(context.applicationContext, isLeft, onShown, onDismissed)
            return true
        }

        /** Closes the panel if one is showing. */
        fun dismissCurrent() {
            current?.dismiss()
        }
    }
}
