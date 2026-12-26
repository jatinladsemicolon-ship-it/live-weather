package com.jaydippatel.liveweather.recentAppsModule.core

sealed interface RecentAppsError {
    data class ValidationError(val reason: RecentAppsValidationFailureReason) : RecentAppsError
    data object AppUnavailable : RecentAppsError
    data class Unknown(val message: String? = null) : RecentAppsError
}

enum class RecentAppsValidationFailureReason {
    EMPTY_PACKAGE,
    INVALID_LIMIT
}

sealed interface RecentAppsResult<out T> {
    data class Success<out T>(val data: T) : RecentAppsResult<T>
    data class Error(val error: RecentAppsError) : RecentAppsResult<Nothing>
}

inline fun <T, R> RecentAppsResult<T>.map(transform: (T) -> R): RecentAppsResult<R> = when (this) {
    is RecentAppsResult.Success -> RecentAppsResult.Success(transform(data))
    is RecentAppsResult.Error -> this
}
