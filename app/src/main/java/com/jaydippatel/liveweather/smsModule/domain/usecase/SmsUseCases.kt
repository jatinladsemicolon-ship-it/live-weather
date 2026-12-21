package com.jaydippatel.liveweather.smsModule.domain.usecase

import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.domain.model.Attachment
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.model.SyncSummary
import com.jaydippatel.liveweather.smsModule.domain.repository.ConversationRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSender
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSyncRepository
import com.jaydippatel.liveweather.smsModule.domain.validation.MessageValidator
import com.jaydippatel.liveweather.smsModule.domain.validation.RetryPolicy
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveConversationsUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    operator fun invoke(): Flow<List<Conversation>> = conversationRepository.observeConversations()
}

class ObserveMessagesUseCase @Inject constructor(
    private val messageRepository: MessageRepository
) {
    operator fun invoke(
        conversationId: String,
        limit: Int = SmsConstants.DEFAULT_PAGE_SIZE
    ): Flow<List<Message>> = messageRepository.observeMessages(conversationId, limit)
}

class SendMessageUseCase @Inject constructor(
    private val messageRepository: MessageRepository,
    private val messageSender: MessageSender,
    private val validator: MessageValidator
) {
    suspend operator fun invoke(
        conversationId: String,
        recipientAddress: String,
        body: String,
        attachments: List<Attachment> = emptyList()
    ): SmsResult<Message> {
        val trimmedBody = body.trim()
        val validation = validator.validateOutgoing(
            conversationId = conversationId,
            recipientAddress = recipientAddress.trim(),
            body = trimmedBody,
            attachments = attachments
        )
        if (validation is SmsResult.Error) return validation

        val type = resolveMessageType(attachments)
        val created = messageRepository.createOutgoingMessage(
            conversationId = conversationId,
            recipientAddress = recipientAddress.trim(),
            body = trimmedBody,
            type = type,
            attachments = attachments
        )
        return when (created) {
            is SmsResult.Error -> created
            is SmsResult.Success -> messageSender.send(created.data)
        }
    }

    private fun resolveMessageType(attachments: List<Attachment>): MessageType {
        val first = attachments.firstOrNull() ?: return MessageType.TEXT
        return when {
            first.mimeType.startsWith("image/") -> MessageType.IMAGE
            first.mimeType.startsWith("video/") -> MessageType.VIDEO
            first.mimeType.startsWith("audio/") -> MessageType.AUDIO
            else -> MessageType.FILE
        }
    }
}

class RetryMessageUseCase @Inject constructor(
    private val messageRepository: MessageRepository,
    private val messageSender: MessageSender,
    private val retryPolicy: RetryPolicy,
    private val timeProvider: TimeProvider
) {
    suspend operator fun invoke(messageId: String): SmsResult<Message> {
        if (messageId.isBlank()) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID)
            )
        }
        val existing = messageRepository.getMessageById(messageId)
        if (existing is SmsResult.Error) return existing
        val message = (existing as SmsResult.Success).data

        val policyResult = retryPolicy.canRetry(message, timeProvider.nowMillis())
        if (policyResult is SmsResult.Error) return policyResult

        return messageSender.retry(messageId)
    }
}

class MarkConversationReadUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID)
            )
        }
        return conversationRepository.markConversationRead(conversationId)
    }
}

class MarkConversationUnreadUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID)
            )
        }
        return conversationRepository.markConversationUnread(conversationId)
    }
}

class DeleteConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID)
            )
        }
        return conversationRepository.deleteConversation(conversationId)
    }
}

class SyncMessagesUseCase @Inject constructor(
    private val syncRepository: MessageSyncRepository
) {
    suspend operator fun invoke(forceFull: Boolean = false): SmsResult<SyncSummary> {
        return syncRepository.sync(forceFull = forceFull)
    }
}

class LoadOlderMessagesUseCase @Inject constructor(
    private val messageRepository: MessageRepository
) {
    suspend operator fun invoke(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int = SmsConstants.DEFAULT_PAGE_SIZE
    ): SmsResult<List<Message>> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(
                SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID)
            )
        }
        return messageRepository.loadOlderMessages(
            conversationId = conversationId,
            beforeTimestampMillis = beforeTimestampMillis,
            limit = limit
        )
    }
}
