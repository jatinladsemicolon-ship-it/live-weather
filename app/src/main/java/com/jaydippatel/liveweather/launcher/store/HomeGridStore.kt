package com.jaydippatel.liveweather.launcher.store

import android.content.Context
import com.jaydippatel.liveweather.launcher.model.HomeScreenGridItem
import com.jaydippatel.liveweather.launcher.util.ITEM_TYPE_ICON
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON-backed SharedPreferences store for the launcher home screen grid.
 *
 * Persists:
 * - App icon and folder positions (column, row, page, dock)
 * - Folder memberships (parentId)
 * - Gesture hint tour progress (completed, step, unlocked)
 *
 * All write operations are @Synchronized to prevent race conditions from the
 * background executor used by [DesktopPageFragment].
 */
class HomeGridStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ── Grid items ─────────────────────────────────────────────────────────────

    fun getAllItems(): MutableList<HomeScreenGridItem> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return mutableListOf()
        return try {
            val array = JSONArray(raw)
            val items = mutableListOf<HomeScreenGridItem>()
            var needsSave = false
            var nextId = prefs.getLong(KEY_NEXT_ID, 1L)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                var itemId = obj.optLong("id")
                    .takeIf { obj.has("id") && !obj.isNull("id") && it != 0L }
                if (itemId == null) {
                    itemId = nextId++
                    needsSave = true
                }
                items.add(
                    HomeScreenGridItem(
                        id = itemId,
                        left = obj.optInt("left", -1),
                        top = obj.optInt("top", -1),
                        right = obj.optInt("right", -1),
                        bottom = obj.optInt("bottom", -1),
                        page = obj.optInt("page", 0),
                        packageName = obj.optString("packageName"),
                        title = obj.optString("title"),
                        type = obj.optInt("type", ITEM_TYPE_ICON),
                        docked = obj.optBoolean("docked", false),
                        parentId = if (obj.has("parentId") && !obj.isNull("parentId")) {
                            obj.optLong("parentId")
                        } else {
                            null
                        }
                    )
                )
            }
            if (needsSave) {
                prefs.edit().putLong(KEY_NEXT_ID, nextId).apply()
                saveAll(items)
            }
            items
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    @Synchronized
    fun allocateId(): Long {
        val id = prefs.getLong(KEY_NEXT_ID, 1L)
        prefs.edit().putLong(KEY_NEXT_ID, id + 1).apply()
        return id
    }

    @Synchronized
    fun insert(item: HomeScreenGridItem): Long {
        val items = getAllItems()
        val id = allocateId()
        item.id = id
        items.add(item)
        saveAll(items)
        return id
    }

    @Synchronized
    fun updateItems(block: (MutableList<HomeScreenGridItem>) -> Boolean): Boolean {
        val items = getAllItems()
        val changed = block(items)
        if (changed) saveAll(items)
        return changed
    }

    @Synchronized
    fun saveAll(items: List<HomeScreenGridItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    if (item.id != null) put("id", item.id)
                    put("left", item.left)
                    put("top", item.top)
                    put("right", item.right)
                    put("bottom", item.bottom)
                    put("page", item.page)
                    put("packageName", item.packageName)
                    put("title", item.title)
                    put("type", item.type)
                    put("docked", item.docked)
                    if (item.parentId != null) put("parentId", item.parentId)
                    else put("parentId", JSONObject.NULL)
                }
            )
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    @Synchronized
    fun deleteByPackageName(packageName: String) {
        saveAll(getAllItems().filterNot { it.packageName == packageName })
    }

    @Synchronized
    fun deleteById(id: Long) {
        saveAll(getAllItems().filterNot { it.id == id || it.parentId == id })
    }

    @Synchronized
    fun updateTitle(id: Long, newTitle: String) {
        val items = getAllItems()
        val item = items.find { it.id == id } ?: return
        item.title = newTitle
        saveAll(items)
    }

    fun getFolderItems(folderId: Long): List<HomeScreenGridItem> =
        getAllItems().filter { it.parentId == folderId }

    fun isInitialized(): Boolean = prefs.getInt(KEY_SEED_VERSION, 0) >= CURRENT_SEED_VERSION

    fun setInitialized(value: Boolean) {
        prefs.edit()
            .putBoolean(KEY_INITIALIZED, value)
            .putInt(KEY_SEED_VERSION, if (value) CURRENT_SEED_VERSION else 0)
            .apply()
    }

    @Synchronized
    fun clearAll() {
        prefs.edit()
            .remove(KEY_ITEMS)
            .putLong(KEY_NEXT_ID, 1L)
            .apply()
    }

    // ── Gesture hints state ────────────────────────────────────────────────────

    var homeGestureHintsCompleted: Boolean
        get() = prefs.getBoolean(KEY_HINTS_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_HINTS_COMPLETED, value).apply()

    var homeGestureHintsStep: Int
        get() = prefs.getInt(KEY_HINTS_STEP, 0)
        set(value) = prefs.edit().putInt(KEY_HINTS_STEP, value).apply()

    var homeGestureHintsUnlocked: Boolean
        get() = prefs.getBoolean(KEY_HINTS_UNLOCKED, false)
        set(value) = prefs.edit().putBoolean(KEY_HINTS_UNLOCKED, value).apply()

    // ── Keys ───────────────────────────────────────────────────────────────────

    companion object {
        private const val PREFS_NAME = "home_screen_grid"
        private const val KEY_ITEMS = "items_json"
        private const val KEY_NEXT_ID = "next_id"
        private const val KEY_INITIALIZED = "default_apps_initialized"
        private const val KEY_SEED_VERSION = "seed_version"
        private const val CURRENT_SEED_VERSION = 2
        private const val KEY_HINTS_COMPLETED = "home_gesture_hints_completed"
        private const val KEY_HINTS_STEP = "home_gesture_hints_step"
        private const val KEY_HINTS_UNLOCKED = "home_gesture_hints_unlocked"
    }
}
