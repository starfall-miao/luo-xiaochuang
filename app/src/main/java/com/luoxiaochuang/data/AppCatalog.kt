package com.luoxiaochuang.data

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserManager
import com.luoxiaochuang.systemapi.UserHandle as UserHandleCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/**
 * Builds one launchable entry per package and Android user.
 *
 * Mi-Freeform used LauncherApps too, but only through the old app-list Activity. The new
 * catalog is independent from the binder service, so the app library is usable before the
 * system module is installed and also works in work profiles.
 */
object AppCatalog {
    suspend fun load(context: Context): List<MiniApp> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
            ?: return@withContext emptyList()
        val userManager = context.getSystemService(UserManager::class.java)
            ?: return@withContext emptyList()
        val packageManager = context.packageManager
        val ownPackage = context.packageName
        val seen = HashSet<String>()
        val result = ArrayList<MiniApp>()

        for (profile in userManager.userProfiles) {
            val userId = UserHandleCompat.getUserId(profile)
            val activities = runCatching { launcherApps.getActivityList(null, profile) }
                .getOrNull()
                .orEmpty()

            for (activity in activities) {
                val component = activity.componentName ?: continue
                if (component.packageName == ownPackage) continue
                val dedupeKey = "${component.packageName}#$userId"
                if (!seen.add(dedupeKey)) continue

                val baseLabel = runCatching { activity.label?.toString() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: component.packageName
                val label = if (userId == 0) baseLabel else "$baseLabel · 用户$userId"
                val icon = runCatching { activity.getIcon(0) }.getOrNull()
                    ?: packageManager.defaultActivityIcon

                result += MiniApp(
                    key = AppKey(
                        packageName = component.packageName,
                        activityName = component.className,
                        userId = userId,
                    ),
                    label = label,
                    icon = icon,
                )
            }
        }

        val collator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE)
        result.sortWith { a, b -> collator.compare(a.label, b.label) }
        result
    }
}
