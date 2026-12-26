package com.jaydippatel.liveweather.recentAppsModule.domain.usecase

import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsConstants
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsError
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsResult
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsTimeProvider
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsValidationFailureReason
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentAppsLoad
import com.jaydippatel.liveweather.recentAppsModule.domain.repository.RecentAppsRepository
import javax.inject.Inject

class RecordRecentAppUseCase @Inject constructor(
    private val repository: RecentAppsRepository,
    private val timeProvider: RecentAppsTimeProvider
) {
    suspend operator fun invoke(packageName: String): RecentAppsResult<Unit> {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) {
            return RecentAppsResult.Error(
                RecentAppsError.ValidationError(RecentAppsValidationFailureReason.EMPTY_PACKAGE)
            )
        }
        if (trimmed == repository.ownPackageName()) {
            return RecentAppsResult.Success(Unit)
        }
        repository.recordOpened(trimmed, timeProvider.nowMillis())
        return RecentAppsResult.Success(Unit)
    }
}

class LoadRecentAppsUseCase @Inject constructor(
    private val repository: RecentAppsRepository
) {
    suspend operator fun invoke(
        limit: Int = RecentAppsConstants.OVERVIEW_LIMIT
    ): RecentAppsResult<RecentAppsLoad> {
        if (limit <= 0) {
            return RecentAppsResult.Error(
                RecentAppsError.ValidationError(RecentAppsValidationFailureReason.INVALID_LIMIT)
            )
        }
        repository.migrateLegacyHistoryIfNeeded()
        return RecentAppsResult.Success(repository.loadRecentApps(limit))
    }
}

class LaunchRecentAppUseCase @Inject constructor(
    private val repository: RecentAppsRepository
) {
    suspend operator fun invoke(packageName: String): RecentAppsResult<String> {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) {
            return RecentAppsResult.Error(
                RecentAppsError.ValidationError(RecentAppsValidationFailureReason.EMPTY_PACKAGE)
            )
        }
        if (!repository.isLaunchable(trimmed)) {
            repository.removePackage(trimmed)
            return RecentAppsResult.Error(RecentAppsError.AppUnavailable)
        }
        return RecentAppsResult.Success(trimmed)
    }
}

class RemoveRecentAppUseCase @Inject constructor(
    private val repository: RecentAppsRepository
) {
    suspend operator fun invoke(packageName: String) {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) return
        repository.removePackage(trimmed)
    }
}

class ClearRecentAppsUseCase @Inject constructor(
    private val repository: RecentAppsRepository,
    private val timeProvider: RecentAppsTimeProvider
) {
    suspend operator fun invoke() {
        repository.clearHistory(timeProvider.nowMillis())
    }
}

class HasUsageAccessUseCase @Inject constructor(
    private val repository: RecentAppsRepository
) {
    operator fun invoke(): Boolean = repository.hasUsageAccess()
}

class MigrateLegacyRecentAppsUseCase @Inject constructor(
    private val repository: RecentAppsRepository
) {
    suspend operator fun invoke() {
        repository.migrateLegacyHistoryIfNeeded()
    }
}
