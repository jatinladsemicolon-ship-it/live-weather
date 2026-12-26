package com.jaydippatel.liveweather.recentAppsModule.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsConstants
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentAppsHistoryDataSource @Inject constructor(
    @ApplicationContext context: Context,
    private val gson: Gson
) {

    private val prefs = context.getSharedPreferences(RecentAppsConstants.PREFS_NAME, Context.MODE_PRIVATE)
    private val listType = object : TypeToken<List<StoredRecentAppEntry>>() {}.type

    fun readEntries(): List<RecentAppEntry> {
        val raw = prefs.getString(RecentAppsConstants.KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<StoredRecentAppEntry>>(raw, listType).orEmpty()
                .mapNotNull { stored ->
                    val packageName = stored.packageName?.trim().orEmpty()
                    if (packageName.isEmpty()) null
                    else RecentAppEntry(
                        packageName = packageName,
                        lastOpenedTime = stored.lastOpenedTime
                    )
                }
        }.getOrDefault(emptyList())
    }

    fun writeEntries(entries: List<RecentAppEntry>) {
        val stored = entries.map {
            StoredRecentAppEntry(
                packageName = it.packageName,
                lastOpenedTime = it.lastOpenedTime
            )
        }
        prefs.edit()
            .putString(RecentAppsConstants.KEY_ENTRIES, gson.toJson(stored, listType))
            .apply()
    }

    fun readClearedAt(): Long = prefs.getLong(RecentAppsConstants.KEY_CLEARED_AT, 0L)

    fun writeClearedAt(clearedAtMillis: Long) {
        prefs.edit().putLong(RecentAppsConstants.KEY_CLEARED_AT, clearedAtMillis).apply()
    }

    fun isLegacyMigrated(): Boolean =
        prefs.getBoolean(RecentAppsConstants.KEY_LEGACY_MIGRATED, false)

    fun markLegacyMigrated() {
        prefs.edit().putBoolean(RecentAppsConstants.KEY_LEGACY_MIGRATED, true).apply()
    }

    private data class StoredRecentAppEntry(
        val packageName: String? = null,
        val lastOpenedTime: Long = 0L
    )
}
