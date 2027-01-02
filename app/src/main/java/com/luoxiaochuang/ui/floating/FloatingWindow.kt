package com.luoxiaochuang.ui.floating

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.LauncherApps
import android.graphics.PixelFormat
import android.os.IBinder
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
import com.luoxiaochuang.service.FloatingService
import com.luoxiaochuang.utils.PackageUtils
import com.luoxiaochuang.utils.ServiceUtils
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
 * @author KindBrave
 * @since 2023/8/23
 */
class FloatingWindow(
    private val context: Context,
    private val isLeft: Boolean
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
    private var serviceConnection: ServiceConnection? = null
    private var service: FloatingService? = null
    private var dismissed = false
    private var preparing = false

    init {
        runCatching {
            userManager.userProfiles.forEach {
                userHandleMap[com.luoxiaochuang.systemapi.UserHandle.getUserId(it)] = it
            }
        }
        val intent = Intent(context, FloatingService::class.java)
        if (ServiceUtils.isServiceWork(context, "com.luoxiaochuang.service.FloatingService").not()) {
            // Background start may be refused depending on the caller; binding below still works.
            runCatching { context.startService(intent) }
        }
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (dismissed) {
                    unbindServiceConnection()
                    return
                }
                service = (binder as? FloatingService.MyBinder)?.getService()
                if (service?.getShowingSidebar() == true) {
                    // The legacy panel singleton says a panel is already on screen; do not stack one.
                    unbindServiceConnection()
                    scope.cancel()
                } else {
                    showFloatingView()
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
            }
        }
        serviceConnection = connection
        val bound = runCatching {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
        if (!bound) {
            // The service is only the single-instance guard; never let it block the panel itself.
            showFloatingView()
        }
    }

    private fun showFloatingView() {
        if (dismissed || preparing || floatingView != null) return
        preparing = true
        scope.launch(Dispatchers.IO) {
            val apps = runCatching { floatingViewModel.getAllFreeFormApps().first() }.getOrNull()
            allFreeFormApps = ArrayList(apps.orEmpty())
            withContext(Dispatchers.Main) {
                if (dismissed) return@withContext
                // Android 14: a rejected addView without overlay permission can poison the process
                // (all later overlay windows get hidden). Check right before attaching the view.
                if (!runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)) {
                    Toast.makeText(context, "请先授予「显示在其他应用上层」权限", Toast.LENGTH_SHORT).show()
                    cleanup()
                    return@withContext
                }
                val view = LayoutInflater.from(context).inflate(R.layout.view_floating, null, false)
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

                setFloatingViewContent(view)

                // Click outside the card closes the panel.
                view.setOnClickListener { removeWindow() }

                val added = runCatching {
                    windowManager.addView(view, floatingViewLayoutParams)
                }.isSuccess
                if (!added) {
                    Toast.makeText(context, "无法显示悬浮面板", Toast.LENGTH_SHORT).show()
                    cleanup()
                    return@withContext
                }
                runCatching { service?.setShowingSidebar(true) }
                observeRunningWindows()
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

    private fun setFloatingViewContent(root: View) {
        val recyclerAppsLayout = LayoutInflater.from(context).inflate(R.layout.view_choose_app, null, false)
        val recyclerView: RecyclerView = recyclerAppsLayout.findViewById(R.id.recycler_view)

        if (isLeft) {
            root.findViewById<LinearLayout>(R.id.recycler_view_contain_left)?.addView(recyclerAppsLayout)
        } else {
            root.findViewById<LinearLayout>(R.id.recycler_view_contain_right)?.addView(recyclerAppsLayout)
        }

        val apps = allFreeFormApps ?: ArrayList<FreeFormAppsEntity>().also { allFreeFormApps = it }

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

        if (noInstallAppsList.isNotEmpty()) {
            // Delete not-installed apps from the database.
            scope.launch(Dispatchers.IO) {
                floatingViewModel.deleteNotInstall(noInstallAppsList)
            }
        }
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
        runCatching { service?.setShowingSidebar(false) }
        unbindServiceConnection()
        scope.cancel()
    }

    private fun unbindServiceConnection() {
        val connection = serviceConnection ?: return
        serviceConnection = null
        runCatching { context.unbindService(connection) }
        service = null
    }

    abstract class ClickListener {
        open fun onClick() {}
    }

    inner class AppsComparable : Comparator<FreeFormAppsEntity> {
        override fun compare(o1: FreeFormAppsEntity?, o2: FreeFormAppsEntity?): Int {
            return (o1?.sortNum ?: 0).compareTo(o2?.sortNum ?: 0)
        }
    }
}
