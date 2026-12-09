package ua.kandove.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ItemType {
    APP,
    SHORTCUT
}

data class HomeItem(
    val id: String,
    val type: ItemType,
    val label: String,
    val packageName: String,
    val className: String = "",     // For APP
    val shortcutId: String = ""     // For SHORTCUT
)

object HomeStore {
    private const val PREFS_NAME = "kandove_launcher_prefs"
    private const val KEY_ITEMS = "home_items_json"
    private const val KEY_FONT_SIZE = "font_size_sp"

    const val MIN_FONT_SP = 18
    const val MAX_FONT_SP = 44
    const val DEFAULT_FONT_SP = 28

    fun getFontSizeSp(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_FONT_SIZE, DEFAULT_FONT_SP).coerceIn(MIN_FONT_SP, MAX_FONT_SP)
    }

    fun setFontSizeSp(context: Context, sizeSp: Int) {
        val clamped = sizeSp.coerceIn(MIN_FONT_SP, MAX_FONT_SP)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_FONT_SIZE, clamped)
            .apply()
    }

    fun loadItems(context: Context): MutableList<HomeItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ITEMS, null) ?: return mutableListOf()
        val result = mutableListOf<HomeItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val type = if (obj.optString("type") == "SHORTCUT") ItemType.SHORTCUT else ItemType.APP
                val item = HomeItem(
                    id = obj.optString("id"),
                    type = type,
                    label = obj.optString("label"),
                    packageName = obj.optString("packageName"),
                    className = obj.optString("className"),
                    shortcutId = obj.optString("shortcutId")
                )
                if (item.id.isNotBlank() && item.label.isNotBlank() && item.packageName.isNotBlank()) {
                    result.add(item)
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun saveItems(context: Context, items: List<HomeItem>) {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("type", item.type.name)
            obj.put("label", item.label)
            obj.put("packageName", item.packageName)
            obj.put("className", item.className)
            obj.put("shortcutId", item.shortcutId)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun addApp(context: Context, label: String, packageName: String, className: String): HomeItem {
        val items = loadItems(context)
        val existing = items.firstOrNull {
            it.type == ItemType.APP && it.packageName == packageName && it.className == className
        }
        if (existing != null) return existing

        val item = HomeItem(
            id = UUID.randomUUID().toString(),
            type = ItemType.APP,
            label = label.trim(),
            packageName = packageName,
            className = className
        )
        items.add(item)
        saveItems(context, items)
        return item
    }

    fun removeApp(context: Context, packageName: String, className: String) {
        val items = loadItems(context)
        if (items.removeAll { it.type == ItemType.APP && it.packageName == packageName && it.className == className }) {
            saveItems(context, items)
        }
    }

    fun addOrUpdateShortcut(context: Context, label: String, packageName: String, shortcutId: String): HomeItem {
        val items = loadItems(context)
        val idx = items.indexOfFirst {
            it.type == ItemType.SHORTCUT && it.packageName == packageName && it.shortcutId == shortcutId
        }
        if (idx >= 0) {
            val updated = items[idx].copy(label = label.trim())
            items[idx] = updated
            saveItems(context, items)
            return updated
        }
        val item = HomeItem(
            id = UUID.randomUUID().toString(),
            type = ItemType.SHORTCUT,
            label = label.trim(),
            packageName = packageName,
            shortcutId = shortcutId
        )
        items.add(item)
        saveItems(context, items)
        return item
    }

    fun removeItemById(context: Context, id: String) {
        val items = loadItems(context)
        if (items.removeAll { it.id == id }) {
            saveItems(context, items)
        }
    }

    fun renameItem(context: Context, id: String, newLabel: String) {
        val items = loadItems(context)
        val idx = items.indexOfFirst { it.id == id }
        if (idx >= 0 && newLabel.isNotBlank()) {
            items[idx] = items[idx].copy(label = newLabel.trim())
            saveItems(context, items)
        }
    }

    fun moveItem(context: Context, id: String, delta: Int) {
        val items = loadItems(context)
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return
        val newIdx = (idx + delta).coerceIn(0, items.lastIndex)
        if (newIdx == idx) return
        val moved = items.removeAt(idx)
        items.add(newIdx, moved)
        saveItems(context, items)
    }

    fun launchItem(context: Context, item: HomeItem): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        return try {
            when (item.type) {
                ItemType.APP -> {
                    val component = ComponentName(item.packageName, item.className)
                    launcherApps.startMainActivity(component, Process.myUserHandle(), null, null)
                    true
                }
                ItemType.SHORTCUT -> {
                    launcherApps.startShortcut(
                        item.packageName,
                        item.shortcutId,
                        null,
                        null,
                        Process.myUserHandle()
                    )
                    true
                }
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            // Fallback for apps using launch intent
            if (item.type == ItemType.APP) {
                try {
                    val intent = context.packageManager.getLaunchIntentForPackage(item.packageName)
                    if (intent != null) {
                        context.startActivity(intent)
                        return true
                    }
                } catch (_: Exception) {
                }
            }
            false
        }
    }
}
