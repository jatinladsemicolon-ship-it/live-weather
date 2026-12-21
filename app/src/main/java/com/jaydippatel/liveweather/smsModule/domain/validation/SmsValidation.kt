package com.jaydippatel.liveweather.smsModule.domain.validation

import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.domain.model.Attachment
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow

@Singleton
class MessageValidator @Inject constructor() {

    fun validateOutgoing(
        conversationId: String,
        recipientAddress: String,
        body: String,
        attachments: List<Attachment>
    ): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        if (recipientAddress.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_RECIPIENT))
        }
        if (body.isBlank() && attachments.isEmpty()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        if (body.length > SmsConstants.MAX_MESSAGE_BODY_LENGTH) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.BODY_TOO_LONG))
        }
        if (attachments.size > SmsConstants.MAX_ATTACHMENTS_PER_MESSAGE) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.TOO_MANY_ATTACHMENTS))
        }
        if (attachments.any { it.sizeBytes > SmsConstants.MAX_ATTACHMENT_SIZE_BYTES }) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.ATTACHMENT_TOO_LARGE))
        }
        return SmsResult.Success(Unit)
    }
}

@Singleton
class RetryPolicy @Inject constructor() {

    fun canRetry(message: Message, nowMillis: Long): SmsResult<Unit> {
        if (message.status != MessageStatus.FAILED && message.status != MessageStatus.QUEUED) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.RETRY_NOT_ALLOWED)
            )
        }
        if (message.deliveryState.attemptCount >= SmsConstants.MAX_RETRY_ATTEMPTS) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.MAX_RETRIES_EXCEEDED)
            )
        }
        val lastAttempt = message.deliveryState.lastAttemptAtMillis ?: return SmsResult.Success(Unit)
        val requiredDelay = backoffDelayMillis(message.deliveryState.attemptCount)
        if (nowMillis - lastAttempt < requiredDelay) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.RETRY_NOT_ALLOWED)
            )
        }
        return SmsResult.Success(Unit)
    }

    fun backoffDelayMillis(attemptCount: Int): Long {
        if (attemptCount <= 0) return 0L
        val multiplier = 2.0.pow((attemptCount - 1).coerceAtMost(6)).toLong()
        return SmsConstants.RETRY_BASE_BACKOFF_MILLIS * multiplier
    }
}
