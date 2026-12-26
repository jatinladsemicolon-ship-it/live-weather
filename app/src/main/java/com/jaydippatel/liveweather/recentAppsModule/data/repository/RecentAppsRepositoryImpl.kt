package com.jaydippatel.liveweather.recentAppsModule.data.repository

import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsConstants
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsDispatcherProvider
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsTimeProvider
import com.jaydippatel.liveweather.recentAppsModule.data.local.RecentAppsHistoryDataSource
import com.jaydippatel.liveweather.recentAppsModule.data.local.RecentAppsLegacyHistoryDataSource
import com.jaydippatel.liveweather.recentAppsModule.data.system.RecentAppsPackageCatalog
import com.jaydippatel.liveweather.recentAppsModule.data.system.RecentAppsUsageStatsDataSource
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentApp
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppEntry
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppsLoad
import com.jaydippatel.liveweather.recentAppsModule.domain.repository.RecentAppsRepository
import com.jaydippatel.liveweather.recentAppsModule.domain.validation.RecentAppsMerger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentAppsRepositoryImpl @Inject constructor(
    private val historyDataSource: RecentAppsHistoryDataSource,
    private val legacyHistoryDataSource: RecentAppsLegacyHistoryDataSource,
    private val packageCatalog: RecentAppsPackageCatalog,
    private val usageStatsDataSource: RecentAppsUsageStatsDataSource,
    private val dispatchers: RecentAppsDispatcherProvider,
    private val timeProvider: RecentAppsTimeProvider
) : RecentAppsRepository {

    private val mutex = Mutex()

    override suspend fun recordOpened(packageName: String, timestampMillis: Long) {
        withContext(dispatchers.io) {
            mutex.withLock {
                val trimmed = packageName.trim()
                if (trimmed.isEmpty() || trimmed == packageCatalog.ownPackageName()) return@withLock
                if (timestampMillis <= 0L) return@withLock
                val updated = historyDataSource.readEntries()
                    .filterNot { it.packageName == trimmed }
                    .toMutableList()
                    .apply { add(0, RecentAppEntry(trimmed, timestampMillis)) }
                    .take(RecentAppsConstants.OVERVIEW_LIMIT)
                historyDataSource.writeEntries(updated)
            }
        }
    }

    override suspend fun loadRecentApps(limit: Int): RecentAppsLoad = withContext(dispatchers.io) {
        mutex.withLock {
            migrateLocked()
            val usageAccessGranted = usageStatsDataSource.hasUsageAccess()
            val merged = RecentAppsMerger.merge(
                localHistory = historyDataSource.readEntries(),
                usageHistory = if (usageAccessGranted) {
                    usageStatsDataSource.queryLastUsed()
                } else {
                    emptyList()
                },
                ownPackageName = packageCatalog.ownPackageName(),
                clearedAtMillis = historyDataSource.readClearedAt(),
                maxCount = RecentAppsConstants.OVERVIEW_LIMIT
            )
            val launchable = merged.filter { packageCatalog.isLaunchable(it.packageName) }
            persistResolved(launchable)
            RecentAppsLoad(
                apps = launchable.take(limit.coerceAtLeast(0)).map { entry ->
                    RecentApp(
                        packageName = entry.packageName,
                        lastOpenedTime = entry.lastOpenedTime
                    )
                },
                usageAccessGranted = usageAccessGranted
            )
        }
    }

    override suspend fun removePackage(packageName: String) {
        withContext(dispatchers.io) {
            mutex.withLock {
                val trimmed = packageName.trim()
                if (trimmed.isEmpty()) return@withLock
                val updated = historyDataSource.readEntries().filterNot { it.packageName == trimmed }
                historyDataSource.writeEntries(updated)
            }
        }
    }

    override suspend fun clearHistory(clearedAtMillis: Long) {
        withContext(dispatchers.io) {
            mutex.withLock {
                historyDataSource.writeEntries(emptyList())
                historyDataSource.writeClearedAt(clearedAtMillis.coerceAtLeast(0L))
            }
        }
    }

    override suspend fun isLaunchable(packageName: String): Boolean = withContext(dispatchers.io) {
        packageCatalog.isLaunchable(packageName)
    }

    override fun hasUsageAccess(): Boolean = usageStatsDataSource.hasUsageAccess()

    override fun ownPackageName(): String = packageCatalog.ownPackageName()

    override suspend fun migrateLegacyHistoryIfNeeded() {
        withContext(dispatchers.io) {
            mutex.withLock { migrateLocked() }
        }
    }

    private fun migrateLocked() {
        if (historyDataSource.isLegacyMigrated()) return
        if (historyDataSource.readEntries().isNotEmpty()) {
            historyDataSource.markLegacyMigrated()
            return
        }
        val legacyPackages = legacyHistoryDataSource.readLegacyPackages()
            .filter { it != packageCatalog.ownPackageName() }
            .distinct()
        if (legacyPackages.isNotEmpty()) {
            val now = timeProvider.nowMillis()
            val migrated = legacyPackages.mapIndexed { index, packageName ->
                RecentAppEntry(
                    packageName = packageName,
                    lastOpenedTime = now - index
                )
            }.take(RecentAppsConstants.OVERVIEW_LIMIT)
            historyDataSource.writeEntries(migrated)
        }
        historyDataSource.markLegacyMigrated()
    }

    private fun persistResolved(entries: List<RecentAppEntry>) {
        val stored = historyDataSource.readEntries()
        val capped = entries.take(RecentAppsConstants.OVERVIEW_LIMIT)
        if (stored.size == capped.size &&
            stored.zip(capped).all { (old, new) ->
                old.packageName == new.packageName && old.lastOpenedTime == new.lastOpenedTime
            }
        ) {
            return
        }
        historyDataSource.writeEntries(capped)
    }
}
