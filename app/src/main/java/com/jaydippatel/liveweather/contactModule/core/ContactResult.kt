package com.jaydippatel.liveweather.contactModule.core

sealed interface ContactError {
    data object PermissionDenied : ContactError
    data object NotFound : ContactError
    data object DefaultDialerRequired : ContactError
    data class ValidationError(val reason: ContactValidationFailureReason) : ContactError
    data class DatabaseError(val message: String? = null) : ContactError
    data class ProviderError(val message: String? = null) : ContactError
    data class Unknown(val message: String? = null) : ContactError
}

enum class ContactValidationFailureReason {
    EMPTY_NAME,
    EMPTY_PHONE_NUMBER,
    INVALID_SPEED_DIAL_KEY,
    EMPTY_CONTENT,
    DUPLICATE_ENTRY,
    CANNOT_DELETE_DEFAULT,
    INVALID_ID
}

sealed interface ContactResult<out T> {
    data class Success<out T>(val data: T) : ContactResult<T>
    data class Error(val error: ContactError) : ContactResult<Nothing>
}

inline fun <T, R> ContactResult<T>.map(transform: (T) -> R): ContactResult<R> = when (this) {
    is ContactResult.Success -> ContactResult.Success(transform(data))
    is ContactResult.Error -> this
}
