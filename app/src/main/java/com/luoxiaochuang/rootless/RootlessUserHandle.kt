package com.luoxiaochuang.rootless

import android.content.Context
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/**
 * Resolves an Android user handle without touching the hidden `UserHandle.of(int)` API.
 *
 * The current process's own handle is public; work-profile handles come from
 * [UserManager.userProfiles] and are matched by their user id.
 */
object RootlessUserHandle {
    fun resolve(context: Context, userId: Int): UserHandle? {
        if (userId == 0) return Process.myUserHandle()
        val userManager = runCatching {
            context.getSystemService(UserManager::class.java)
        }.getOrNull() ?: return null
        val profiles = runCatching { userManager.userProfiles }.getOrNull().orEmpty()
        return profiles.firstOrNull {
            com.luoxiaochuang.systemapi.UserHandle.getUserId(it) == userId
        }
    }
}
