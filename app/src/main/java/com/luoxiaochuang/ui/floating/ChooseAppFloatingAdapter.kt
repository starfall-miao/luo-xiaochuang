package com.luoxiaochuang.ui.floating

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.UserHandle
import android.os.UserManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.luoxiaochuang.R
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.WindowSummary
import com.luoxiaochuang.rootless.RootlessOpenResult
import com.luoxiaochuang.rootless.RootlessWindowManager
import com.luoxiaochuang.room.FreeFormAppsEntity
import com.luoxiaochuang.ui.main.MainActivity

/**
 * 悬浮面板里的应用适配器。
 *
 * 列表结构（从上到下）：
 *   1. 运行中小窗区块（有窗口时显示）：小标题 + 每个窗口一项（状态「运行中/已收起」，点击恢复，长按或点 × 关闭）；
 *   2. 「应用库」入口；
 *   3. 快捷应用网格；
 *   4. 「设置」入口。
 *
 * 运行中窗口的数据由 [FloatingWindow] 收集 RootlessWindowManager.windows 后通过
 * [submitWindows] 推送过来。
 */
class ChooseAppFloatingAdapter(
    private val context: Context,
    private val viewModel: FloatingViewModel,
    private val apps: List<FreeFormAppsEntity>?,
    private val callback: FloatingWindow.ClickListener,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val userHandleMap = HashMap<Int, UserHandle>()
    private val runningIcons = HashMap<String, Drawable?>()
    private var windows: List<WindowSummary> = emptyList()

    init {
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val profiles = runCatching { userManager?.userProfiles }.getOrNull().orEmpty()
        profiles.forEach {
            userHandleMap[com.luoxiaochuang.systemapi.UserHandle.getUserId(it)] = it
        }
    }

    private val appList: List<FreeFormAppsEntity> get() = apps.orEmpty()

    /** Header row plus one row per running window, or 0 when there is no running window. */
    private val runningRowCount: Int get() = if (windows.isEmpty()) 0 else windows.size + 1

    /** Called by [FloatingWindow] whenever RootlessWindowManager.windows emits. */
    fun submitWindows(list: List<WindowSummary>) {
        windows = list
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = runningRowCount + appList.size + 2

    override fun getItemViewType(position: Int): Int {
        val runRows = runningRowCount
        return when {
            runRows > 0 && position == 0 -> TYPE_RUNNING_HEADER
            runRows > 0 && position <= windows.size -> TYPE_RUNNING_WINDOW
            else -> TYPE_ENTRY
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_RUNNING_HEADER ->
                SectionHolder(inflater.inflate(R.layout.item_floating_section, parent, false))
            TYPE_RUNNING_WINDOW ->
                RunningHolder(inflater.inflate(R.layout.item_floating_running, parent, false))
            else ->
                EntryHolder(inflater.inflate(R.layout.item_floating, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is SectionHolder -> holder.title.text = "运行中 · ${windows.size}"
            is RunningHolder -> {
                val window = windows.getOrNull(position - 1) ?: return
                bindRunningWindow(holder, window)
            }
            is EntryHolder -> bindEntryAt(holder, position)
        }
    }

    // ---------------------------------------------------------------------
    // Running windows
    // ---------------------------------------------------------------------

    private fun bindRunningWindow(holder: RunningHolder, window: WindowSummary) {
        val cacheKey = "${window.packageName}#${window.userId}"
        val icon = if (runningIcons.containsKey(cacheKey)) {
            runningIcons[cacheKey]
        } else {
            val loaded = loadAppIcon(window)
            runningIcons[cacheKey] = loaded
            loaded
        }
        holder.icon.setImageDrawable(icon ?: context.getDrawable(R.drawable.ic_all))
        val label = window.label.ifBlank { resolveAppLabel(window.packageName) ?: window.packageName }
        holder.appName.text = label
        holder.status.text = if (window.collapsed) "已收起" else "运行中"
        holder.status.setTextColor(
            context.getColor(if (window.collapsed) R.color.color_text else R.color.color_primary),
        )
        holder.click.setOnClickListener {
            val restored = runCatching { RootlessWindowManager.restore(window.key) }
                .getOrDefault(false)
            if (restored) {
                // Restored window is now on screen; close the panel so it is not covered.
                callback.onClick()
            } else {
                Toast.makeText(context, "无法恢复，小窗可能已经关闭", Toast.LENGTH_SHORT).show()
                submitWindows(RootlessWindowManager.windows.value)
            }
        }
        holder.click.setOnLongClickListener {
            closeWindow(window.key)
            true
        }
        holder.close.setOnClickListener { closeWindow(window.key) }
    }

    private fun closeWindow(key: String) {
        runCatching { RootlessWindowManager.close(key) }
        // Optimistically drop the row; the StateFlow collection will publish the authoritative list.
        submitWindows(windows.filterNot { it.key == key })
    }

    private fun loadAppIcon(window: WindowSummary): Drawable? {
        val user = userHandleMap[window.userId] ?: userHandleMap[0]
        val launcher = launcherApps
        if (user != null && launcher != null) {
            val viaLauncher = runCatching {
                launcher.getApplicationInfo(window.packageName, 0, user)
                    .loadIcon(context.packageManager)
            }.getOrNull()
            if (viaLauncher != null) return viaLauncher
        }
        return runCatching { context.packageManager.getApplicationIcon(window.packageName) }.getOrNull()
    }

    private fun resolveAppLabel(packageName: String): String? = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrNull()

    // ---------------------------------------------------------------------
    // Entries / quick apps
    // ---------------------------------------------------------------------

    private fun bindEntryAt(holder: EntryHolder, position: Int) {
        val runRows = runningRowCount
        val list = appList
        when (position) {
            runRows -> bindEntry(
                holder = holder,
                iconRes = R.drawable.ic_all,
                label = context.getString(R.string.all_apps),
                tab = MainActivity.TAB_APPS,
            )

            runRows + 1 + list.size -> bindEntry(
                holder = holder,
                iconRes = R.drawable.ic_setting,
                label = context.getString(R.string.panel_settings),
                tab = MainActivity.TAB_SETTINGS,
            )

            else -> {
                val entity = list.getOrNull(position - runRows - 1) ?: return
                bindQuickApp(holder, entity)
            }
        }
    }

    private fun bindQuickApp(holder: EntryHolder, entity: FreeFormAppsEntity) {
        val user = userHandleMap[entity.userId] ?: userHandleMap[0] ?: return
        val launcher = launcherApps ?: return
        val appInfo: ApplicationInfo = try {
            launcher.getApplicationInfo(entity.packageName, 0, user)
        } catch (_: PackageManager.NameNotFoundException) {
            return
        }
        holder.icon.setImageDrawable(
            runCatching { appInfo.loadIcon(context.packageManager) }.getOrNull(),
        )
        holder.appName.text = getLabel(appInfo, entity.userId)
        holder.click.setOnClickListener {
            val windowConfig = viewModel.windowConfig()
            val outcome = RootlessWindowManager.open(
                context = context,
                app = AppKey(entity.packageName, entity.activityName, entity.userId),
                label = getLabel(appInfo, entity.userId).toString(),
                config = windowConfig,
            )
            val error = when (outcome) {
                RootlessOpenResult.STARTED -> null
                RootlessOpenResult.ALREADY_OPEN -> "已在小窗中打开"
                RootlessOpenResult.NOT_READY -> "请先在落·小窗中完成 Shizuku 授权"
                RootlessOpenResult.NO_OVERLAY_PERMISSION -> "请先授予悬浮窗权限"
                RootlessOpenResult.FAILED -> "无法打开小窗，请查看运行日志"
            }
            if (error != null) {
                Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            }
            callback.onClick()
        }
    }

    private fun bindEntry(holder: EntryHolder, iconRes: Int, label: String, tab: Int) {
        holder.icon.setImageResource(iconRes)
        holder.appName.text = label
        holder.click.setOnClickListener {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP,
                )
                putExtra(MainActivity.EXTRA_TAB, tab)
            }
            runCatching { context.startActivity(intent) }
            callback.onClick()
        }
    }

    private fun getLabel(applicationInfo: ApplicationInfo, userId: Int): CharSequence {
        val base = context.packageManager.getApplicationLabel(applicationInfo)
        return if (userId == 0) base else "$base · 用户$userId"
    }

    // ---------------------------------------------------------------------
    // View holders
    // ---------------------------------------------------------------------

    private class EntryHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = itemView.findViewById(R.id.imageView_icon)
        val click: View = itemView.findViewById(R.id.view_click)
        val appName: TextView = itemView.findViewById(R.id.textView_appName)
    }

    private class RunningHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = itemView.findViewById(R.id.imageView_icon)
        val appName: TextView = itemView.findViewById(R.id.textView_appName)
        val status: TextView = itemView.findViewById(R.id.textView_status)
        val click: View = itemView.findViewById(R.id.view_click)
        val close: ImageView = itemView.findViewById(R.id.imageView_close)
    }

    private class SectionHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = itemView.findViewById(R.id.textView_section)
    }

    companion object {
        private const val TYPE_RUNNING_HEADER = 0
        private const val TYPE_RUNNING_WINDOW = 1
        private const val TYPE_ENTRY = 2
    }
}
