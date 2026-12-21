package com.jaydippatel.liveweather.smsModule.core

sealed interface SmsError {
    data object NetworkUnavailable : SmsError
    data object PermissionDenied : SmsError
    data object NotFound : SmsError
    data object DefaultSmsAppRequired : SmsError
    data class ValidationError(val reason: ValidationFailureReason) : SmsError
    data class DatabaseError(val message: String? = null) : SmsError
    data class SendFailed(val errorCode: Int? = null, val message: String? = null) : SmsError
    data class SyncFailed(val message: String? = null) : SmsError
    data class Unknown(val message: String? = null) : SmsError
}

enum class ValidationFailureReason {
    EMPTY_CONTENT,
    BODY_TOO_LONG,
    EMPTY_RECIPIENT,
    INVALID_CONVERSATION_ID,
    TOO_MANY_ATTACHMENTS,
    ATTACHMENT_TOO_LARGE,
    RETRY_NOT_ALLOWED,
    MAX_RETRIES_EXCEEDED,
    DUPLICATE_ENTRY,
    CANNOT_DELETE_DEFAULT,
    INVALID_PIN
}

sealed interface SmsResult<out T> {
    data class Success<out T>(val data: T) : SmsResult<T>
    data class Error(val error: SmsError) : SmsResult<Nothing>
}

inline fun <T, R> SmsResult<T>.map(transform: (T) -> R): SmsResult<R> = when (this) {
    is SmsResult.Success -> SmsResult.Success(transform(data))
    is SmsResult.Error -> this
}

inline fun <T> SmsResult<T>.onSuccess(action: (T) -> Unit): SmsResult<T> {
    if (this is SmsResult.Success) action(data)
    return this
}

inline fun <T> SmsResult<T>.onError(action: (SmsError) -> Unit): SmsResult<T> {
    if (this is SmsResult.Error) action(error)
    return this
}
