package com.jaydippatel.liveweather.recentAppsModule.domain.repository

import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppsLoad

interface RecentAppsRepository {
    suspend fun recordOpened(packageName: String, timestampMillis: Long)
    suspend fun loadRecentApps(limit: Int): RecentAppsLoad
    suspend fun removePackage(packageName: String)
    suspend fun clearHistory(clearedAtMillis: Long)
    suspend fun isLaunchable(packageName: String): Boolean
    fun hasUsageAccess(): Boolean
    fun ownPackageName(): String
    suspend fun migrateLegacyHistoryIfNeeded()
}
