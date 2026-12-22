package com.jaydippatel.liveweather.newsModule.core

sealed interface NewsError {
    data object NetworkUnavailable : NewsError
    data object EmptyFeed : NewsError
    data class ValidationError(val reason: NewsValidationFailureReason) : NewsError
    data class CacheError(val message: String? = null) : NewsError
    data class Unknown(val message: String? = null) : NewsError
}

enum class NewsValidationFailureReason {
    INVALID_CATEGORY,
    INVALID_LIMIT,
    BLANK_ARTICLE_URL
}

sealed interface NewsResult<out T> {
    data class Success<out T>(val data: T) : NewsResult<T>
    data class Error(val error: NewsError) : NewsResult<Nothing>
}

inline fun <T, R> NewsResult<T>.map(transform: (T) -> R): NewsResult<R> = when (this) {
    is NewsResult.Success -> NewsResult.Success(transform(data))
    is NewsResult.Error -> this
}
