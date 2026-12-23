package com.jaydippatel.liveweather.smsModule.domain.usecase

import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage
import com.jaydippatel.liveweather.smsModule.domain.model.ScheduledMessage
import com.jaydippatel.liveweather.smsModule.domain.repository.BlockedNumberRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ConversationRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.QuickMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.validation.SenderReplyabilityChecker
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ArchiveConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String, archived: Boolean): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.setArchived(conversationId, archived)
    }
}

class SaveDraftUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String, draftText: String?): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.setDraft(conversationId, draftText)
    }
}

class GetConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String): SmsResult<com.jaydippatel.liveweather.smsModule.domain.model.Conversation> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.getConversation(conversationId)
    }
}

class PinConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String, pinned: Boolean): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.setPinned(conversationId, pinned)
    }
}

class MuteConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String, muted: Boolean): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.setMuted(conversationId, muted)
    }
}

class TrashConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.moveToTrash(conversationId)
    }
}

class RestoreConversationUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.restoreFromTrash(conversationId)
    }
}

class ObserveArchivedConversationsUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    operator fun invoke(): Flow<List<Conversation>> = conversationRepository.observeArchivedConversations()
}

class ObserveTrashedConversationsUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    operator fun invoke(): Flow<List<Conversation>> = conversationRepository.observeTrashedConversations()
}

class StarMessageUseCase @Inject constructor(
    private val messageRepository: MessageRepository
) {
    suspend operator fun invoke(messageId: String, starred: Boolean): SmsResult<Unit> {
        if (messageId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return messageRepository.setStarred(messageId, starred)
    }
}

class DeleteMessagesUseCase @Inject constructor(
    private val messageRepository: MessageRepository
) {
    suspend operator fun invoke(messageIds: List<String>): SmsResult<Unit> {
        val cleanIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return messageRepository.deleteMessages(cleanIds)
    }
}

class ObserveStarredMessagesUseCase @Inject constructor(
    private val messageRepository: MessageRepository
) {
    operator fun invoke(): Flow<List<Message>> = messageRepository.observeStarredMessages()
}

class SearchMessagesUseCase @Inject constructor(
    private val messageRepository: MessageRepository
) {
    suspend operator fun invoke(query: String, limit: Int = 50): SmsResult<List<Message>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SmsResult.Success(emptyList())
        return messageRepository.searchMessages(trimmed, limit)
    }
}

class BlockNumberUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository
) {
    suspend operator fun invoke(address: String, contactName: String? = null): SmsResult<Unit> {
        if (address.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_RECIPIENT))
        }
        return blockedNumberRepository.blockNumber(address.trim(), contactName)
    }
}

class UnblockNumberUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository
) {
    suspend operator fun invoke(address: String): SmsResult<Unit> {
        if (address.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_RECIPIENT))
        }
        return blockedNumberRepository.unblockNumber(address.trim())
    }
}

class ObserveBlockedNumbersUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository
) {
    operator fun invoke(): Flow<List<BlockedContact>> = blockedNumberRepository.observeBlockedNumbers()
}

class ScheduleMessageUseCase @Inject constructor(
    private val scheduledMessageRepository: ScheduledMessageRepository
) {
    suspend operator fun invoke(
        conversationId: String,
        recipientAddress: String,
        body: String,
        scheduledAtMillis: Long
    ): SmsResult<ScheduledMessage> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        if (recipientAddress.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_RECIPIENT))
        }
        if (body.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return scheduledMessageRepository.scheduleMessage(
            conversationId = conversationId,
            recipientAddress = recipientAddress.trim(),
            body = body.trim(),
            scheduledAtMillis = scheduledAtMillis
        )
    }
}

class CancelScheduledMessageUseCase @Inject constructor(
    private val scheduledMessageRepository: ScheduledMessageRepository
) {
    suspend operator fun invoke(id: String): SmsResult<Unit> {
        if (id.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return scheduledMessageRepository.cancelScheduledMessage(id)
    }
}

class ObserveScheduledMessagesUseCase @Inject constructor(
    private val scheduledMessageRepository: ScheduledMessageRepository
) {
    operator fun invoke(): Flow<List<ScheduledMessage>> = scheduledMessageRepository.observeScheduledMessages()
}

class ResolveParticipantUseCase @Inject constructor(
    private val contactLookupRepository: ContactLookupRepository
) {
    suspend operator fun invoke(address: String): Participant =
        contactLookupRepository.resolveParticipant(address)
}

class HandleIncomingSmsUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository,
    private val messageRepository: MessageRepository
) {
    suspend operator fun invoke(
        conversationId: String,
        senderAddress: String,
        body: String,
        timestampMillis: Long,
        persistToSystemProvider: Boolean
    ): SmsResult<com.jaydippatel.liveweather.smsModule.domain.repository.IncomingSmsResult?> {
        if (blockedNumberRepository.isBlocked(senderAddress) ||
            blockedNumberRepository.isKeywordBlocked(body)
        ) {
            return SmsResult.Success(null)
        }
        return when (
            val result = messageRepository.saveIncomingMessage(
                conversationId = conversationId,
                senderAddress = senderAddress,
                body = body,
                timestampMillis = timestampMillis,
                persistToSystemProvider = persistToSystemProvider
            )
        ) {
            is SmsResult.Success -> SmsResult.Success(result.data)
            is SmsResult.Error -> result
        }
    }
}

class ObserveQuickMessagesUseCase @Inject constructor(
    private val quickMessageRepository: QuickMessageRepository
) {
    operator fun invoke(): Flow<List<QuickMessage>> =
        quickMessageRepository.observeQuickMessages()
}

class AddQuickMessageUseCase @Inject constructor(
    private val quickMessageRepository: QuickMessageRepository
) {
    suspend operator fun invoke(text: String): SmsResult<QuickMessage> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return quickMessageRepository.addQuickMessage(trimmed)
    }
}

class DeleteQuickMessageUseCase @Inject constructor(
    private val quickMessageRepository: QuickMessageRepository
) {
    suspend operator fun invoke(id: String): SmsResult<Unit> {
        if (id.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return quickMessageRepository.deleteQuickMessage(id)
    }
}

class CheckCanReplyUseCase @Inject constructor(
    private val replyabilityChecker: SenderReplyabilityChecker
) {
    operator fun invoke(address: String): Boolean = replyabilityChecker.canReply(address)
}
