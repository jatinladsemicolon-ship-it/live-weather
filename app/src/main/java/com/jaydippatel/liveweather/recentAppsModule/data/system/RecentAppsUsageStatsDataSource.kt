package com.jaydippatel.liveweather.recentAppsModule.data.system

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsConstants
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsTimeProvider
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentAppsUsageStatsDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeProvider: RecentAppsTimeProvider
) {

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun queryLastUsed(
        lookbackDays: Long = RecentAppsConstants.USAGE_STATS_LOOKBACK_DAYS
    ): List<RecentAppEntry> {
        if (!hasUsageAccess()) return emptyList()
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyList()
        val end = timeProvider.nowMillis()
        val start = end - TimeUnit.DAYS.toMillis(lookbackDays.coerceAtLeast(1L))
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_BEST,
            start,
            end
        ) ?: return emptyList()
        return stats.mapNotNull { stat ->
            val packageName = stat.packageName?.trim().orEmpty()
            val lastUsed = stat.lastTimeUsed
            if (packageName.isEmpty() || lastUsed <= 0L) null
            else RecentAppEntry(packageName = packageName, lastOpenedTime = lastUsed)
        }
    }
}
