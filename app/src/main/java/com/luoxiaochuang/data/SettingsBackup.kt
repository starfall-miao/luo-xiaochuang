package com.luoxiaochuang.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.luoxiaochuang.LuoApp
import com.luoxiaochuang.room.DatabaseRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Export / import of every user setting plus the quick-app list.
 *
 * The format is a readable JSON document. SharedPreferences' own XML carries type prefixes
 * (int/bool/set) that do not survive cross-version restores as cleanly, so settings are stored
 * as typed JSON entries instead. Remembered per-app window geometry is runtime state and is
 * intentionally not part of the backup (matching Mi-Freeform 2.5.39's backup behaviour).
 */
object SettingsBackup {
    private const val MAGIC = "LuoXiaochuangSettings"
    private const val VERSION = 1

    fun export(context: Context, uri: Uri): Boolean = runCatching {
        val target = context.contentResolver.openOutputStream(uri) ?: error("output stream unavailable")
        target.use { it.write(exportString(context).toByteArray(Charsets.UTF_8)) }
        true
    }.getOrDefault(false)

    fun import(context: Context, uri: Uri): Boolean = runCatching {
        val source = context.contentResolver.openInputStream(uri) ?: error("input stream unavailable")
        val text = source.use { it.bufferedReader(Charsets.UTF_8).readText() }
        importString(context, text)
    }.getOrDefault(false)

    fun exportString(context: Context): String {
        val root = JSONObject()
        root.put("magic", MAGIC)
        root.put("version", VERSION)
        root.put("settings", settingsToJson(preferences(context)))
        root.put("quick_apps", quickAppsToJson(DatabaseRepository(context)))
        return root.toString(2)
    }

    fun importString(context: Context, text: String): Boolean {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return false
        if (root.optString("magic") != MAGIC) return false

        val prefs = preferences(context)
        root.optJSONArray("settings")?.let { restoreSettings(prefs, it) }
        root.optJSONArray("quick_apps")?.let {
            restoreQuickApps(DatabaseRepository(context), it)
        }
        return true
    }

    private fun preferences(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(LuoApp.CONFIG, Context.MODE_PRIVATE)

    private fun settingsToJson(sp: SharedPreferences): JSONArray {
        val array = JSONArray()
        for ((key, value) in sp.all) {
            val entry = JSONObject()
            entry.put("key", key)
            when (value) {
                is Boolean -> {
                    entry.put("type", "boolean")
                    entry.put("value", value)
                }
                is Int -> {
                    entry.put("type", "int")
                    entry.put("value", value)
                }
                is Long -> {
                    entry.put("type", "long")
                    entry.put("value", value)
                }
                is Float -> {
                    entry.put("type", "float")
                    entry.put("value", value.toDouble())
                }
                is String -> {
                    entry.put("type", "string")
                    entry.put("value", value)
                }
                is Set<*> -> {
                    entry.put("type", "set")
                    entry.put("value", JSONArray(value.mapNotNull { it?.toString() }))
                }
                else -> continue
            }
            array.put(entry)
        }
        return array
    }

    private fun restoreSettings(sp: SharedPreferences, array: JSONArray) {
        val editor = sp.edit()
        editor.clear()
        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val key = entry.optString("key")
            if (key.isEmpty()) continue
            when (entry.optString("type")) {
                "boolean" -> editor.putBoolean(key, entry.optBoolean("value"))
                "int" -> editor.putInt(key, entry.optInt("value"))
                "long" -> editor.putLong(key, entry.optLong("value"))
                "float" -> editor.putFloat(key, entry.optDouble("value").toFloat())
                "string" -> editor.putString(key, entry.optString("value"))
                "set" -> {
                    val set = HashSet<String>()
                    val values = entry.optJSONArray("value")
                    if (values != null) {
                        for (j in 0 until values.length()) {
                            val item = values.optString(j)
                            if (item.isNotEmpty()) set.add(item)
                        }
                    }
                    editor.putStringSet(key, set)
                }
            }
        }
        editor.apply()
    }

    private fun quickAppsToJson(repository: DatabaseRepository): JSONArray {
        val array = JSONArray()
        repository.getAllFreeFormWithoutLiveData().orEmpty().forEach { entity ->
            array.put(
                JSONObject()
                    .put("packageName", entity.packageName)
                    .put("activityName", entity.activityName)
                    .put("userId", entity.userId),
            )
        }
        return array
    }

    private fun restoreQuickApps(repository: DatabaseRepository, array: JSONArray) {
        repository.deleteAllFreeForm()
        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val packageName = entry.optString("packageName")
            val activityName = entry.optString("activityName")
            if (packageName.isEmpty() || activityName.isEmpty()) continue
            repository.insertFreeForm(packageName, activityName, entry.optInt("userId", 0))
        }
    }
}
