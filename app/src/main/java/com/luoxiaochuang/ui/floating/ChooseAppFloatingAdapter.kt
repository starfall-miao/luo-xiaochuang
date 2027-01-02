package com.luoxiaochuang.ui.floating

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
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
import com.luoxiaochuang.rootless.RootlessOpenResult
import com.luoxiaochuang.rootless.RootlessWindowManager
import com.luoxiaochuang.room.FreeFormAppsEntity
import com.luoxiaochuang.ui.main.MainActivity

/**
 * 悬浮面板里的应用适配器。
 *
 * 与旧版不同：顶部两个入口改为打开新的主应用（应用库 / 设置），不再尝试启动
 * 已被移除的 AppListActivity / FreeformAppActivity。
 */
class ChooseAppFloatingAdapter(
    private val context: Context,
    private val viewModel: FloatingViewModel,
    private val apps: List<FreeFormAppsEntity>?,
    private val callback: FloatingWindow.ClickListener,
) : RecyclerView.Adapter<ChooseAppFloatingAdapter.ViewHolder>() {

    private var launcherApps: LauncherApps? = null
    private val userHandleMap = HashMap<Int, UserHandle>()

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = itemView.findViewById(R.id.imageView_icon)
        val click: View = itemView.findViewById(R.id.view_click)
        val appName: TextView = itemView.findViewById(R.id.textView_appName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
        launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        userManager.userProfiles.forEach {
            userHandleMap[com.luoxiaochuang.systemapi.UserHandle.getUserId(it)] = it
        }
        return ViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_floating, parent, false),
        )
    }

    override fun getItemCount(): Int = (apps?.size ?: 0) + 2

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val list = apps.orEmpty()
        when (position) {
            0 -> {
                bindEntry(
                    holder = holder,
                    iconRes = R.drawable.ic_all,
                    label = context.getString(R.string.all_apps),
                    tab = MainActivity.TAB_APPS,
                )
            }
            list.size + 1 -> {
                bindEntry(
                    holder = holder,
                    iconRes = R.drawable.ic_setting,
                    label = context.getString(R.string.panel_settings),
                    tab = MainActivity.TAB_SETTINGS,
                )
            }
            else -> {
                val entity = list[position - 1]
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
        }
    }

    private fun bindEntry(holder: ViewHolder, iconRes: Int, label: String, tab: Int) {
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
}
