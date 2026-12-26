package com.jaydippatel.liveweather.recentAppsModule.data.local

import android.content.Context
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsConstants
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentAppsLegacyHistoryDataSource @Inject constructor(
    @ApplicationContext context: Context
) {

    private val prefs = context.getSharedPreferences(
        RecentAppsConstants.LEGACY_PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun readLegacyPackages(): List<String> {
        return prefs.getString(RecentAppsConstants.LEGACY_PACKAGES_KEY, null)
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
