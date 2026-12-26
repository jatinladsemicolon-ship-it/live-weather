package com.jaydippatel.liveweather.recentAppsModule.domain.validation

import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppEntry

object RecentAppsMerger {

    fun merge(
        localHistory: List<RecentAppEntry>,
        usageHistory: List<RecentAppEntry>,
        ownPackageName: String,
        clearedAtMillis: Long,
        maxCount: Int
    ): List<RecentAppEntry> {
        if (maxCount <= 0) return emptyList()
        val ownPackage = ownPackageName.trim()
        val newestByPackage = LinkedHashMap<String, Long>()
        (localHistory + usageHistory).forEach { entry ->
            consider(
                target = newestByPackage,
                entry = entry,
                ownPackageName = ownPackage,
                clearedAtMillis = clearedAtMillis
            )
        }
        return newestByPackage.entries
            .sortedByDescending { it.value }
            .take(maxCount)
            .map { (packageName, lastOpenedTime) ->
                RecentAppEntry(packageName = packageName, lastOpenedTime = lastOpenedTime)
            }
    }

    private fun consider(
        target: LinkedHashMap<String, Long>,
        entry: RecentAppEntry,
        ownPackageName: String,
        clearedAtMillis: Long
    ) {
        val packageName = entry.packageName.trim()
        if (packageName.isEmpty()) return
        if (ownPackageName.isNotEmpty() && packageName == ownPackageName) return
        if (entry.lastOpenedTime <= 0L) return
        if (clearedAtMillis > 0L && entry.lastOpenedTime <= clearedAtMillis) return
        val previous = target[packageName]
        if (previous == null || entry.lastOpenedTime > previous) {
            target[packageName] = entry.lastOpenedTime
        }
    }
}
