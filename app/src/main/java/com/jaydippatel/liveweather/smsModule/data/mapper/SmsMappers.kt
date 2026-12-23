package com.jaydippatel.liveweather.smsModule.data.mapper

import android.database.sqlite.SQLiteException
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.data.local.entity.AttachmentEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationWithParticipants
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageWithAttachments
import com.jaydippatel.liveweather.smsModule.data.local.entity.ParticipantEntity
import com.jaydippatel.liveweather.smsModule.data.telephony.TelephonySmsRecord
import com.jaydippatel.liveweather.smsModule.domain.model.Attachment
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import com.jaydippatel.liveweather.smsModule.domain.model.ConversationType
import com.jaydippatel.liveweather.smsModule.domain.model.DeliveryState
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

object SmsMappers {

    fun ParticipantEntity.toDomain(): Participant = Participant(
        id = id,
        address = address,
        displayName = displayName,
        avatarUri = avatarUri,
        isSelf = isSelf
    )

    fun AttachmentEntity.toDomain(): Attachment = Attachment(
        id = id,
        uri = uri,
        mimeType = mimeType,
        fileName = fileName,
        sizeBytes = sizeBytes,
        widthPx = widthPx,
        heightPx = heightPx,
        durationMs = durationMs
    )

    fun Attachment.toEntity(messageId: String): AttachmentEntity = AttachmentEntity(
        id = id,
        messageId = messageId,
        uri = uri,
        mimeType = mimeType,
        fileName = fileName,
        sizeBytes = sizeBytes,
        widthPx = widthPx,
        heightPx = heightPx,
        durationMs = durationMs
    )

    fun MessageWithAttachments.toDomain(): Message {
        val parsedStatus = enumValueOrDefault(message.status, MessageStatus.QUEUED)
        val parsedType = enumValueOrDefault(message.type, MessageType.TEXT)
        val failure = message.failureCode?.let { SmsError.SendFailed(message = it) }
        return Message(
            id = message.id,
            localId = message.localId,
            conversationId = message.conversationId,
            senderId = message.senderId,
            recipientAddress = message.recipientAddress,
            body = message.body,
            type = parsedType,
            status = parsedStatus,
            deliveryState = DeliveryState(
                status = parsedStatus,
                attemptCount = message.attemptCount,
                lastAttemptAtMillis = message.lastAttemptAtMillis,
                failureReason = failure
            ),
            attachments = attachments.map { it.toDomain() },
            createdAtMillis = message.createdAtMillis,
            updatedAtMillis = message.updatedAtMillis,
            isRead = message.isRead,
            isIncoming = message.isIncoming,
            isStarred = message.isStarred
        )
    }

    fun ConversationWithParticipants.toDomain(lastMessage: Message?): Conversation = Conversation(
        id = conversation.id,
        type = enumValueOrDefault(conversation.type, ConversationType.DIRECT),
        title = conversation.title,
        participants = participants.map { it.toDomain() },
        lastMessage = lastMessage,
        unreadCount = conversation.unreadCount,
        updatedAtMillis = conversation.updatedAtMillis,
        isArchived = conversation.isArchived,
        isPinned = conversation.isPinned,
        isMuted = conversation.isMuted,
        isTrashed = conversation.isTrashed,
        trashedAtMillis = conversation.trashedAtMillis,
        isPrivate = conversation.isPrivate,
        draftText = conversation.draftText,
        draftUpdatedAtMillis = conversation.draftUpdatedAtMillis
    )

    fun TelephonySmsRecord.toEntity(): MessageEntity {
        val isIncoming = smsType == 1
        val mappedStatus = when (smsType) {
            1 -> if (isRead) MessageStatus.READ else MessageStatus.DELIVERED
            2 -> MessageStatus.SENT
            5 -> MessageStatus.FAILED
            4, 6 -> MessageStatus.QUEUED
            else -> MessageStatus.SENT
        }
        val conversationKey = threadId.toString()
        val idStr = "sms_$providerId"
        return MessageEntity(
            id = idStr,
            localId = idStr,
            conversationId = conversationKey,
            senderId = if (isIncoming) address else "self",
            recipientAddress = address,
            body = body,
            type = MessageType.TEXT.name,
            status = mappedStatus.name,
            attemptCount = if (mappedStatus == MessageStatus.FAILED) 1 else 0,
            lastAttemptAtMillis = if (isIncoming) null else timestampMillis,
            failureCode = null,
            createdAtMillis = timestampMillis,
            updatedAtMillis = timestampMillis,
            isRead = isRead,
            isIncoming = isIncoming
        )
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: default
}

@Singleton
class SmsErrorMapper @Inject constructor() {
    fun map(throwable: Throwable): SmsError = when (throwable) {
        is SecurityException -> SmsError.PermissionDenied
        is SQLiteException -> SmsError.DatabaseError(throwable.message)
        is IOException -> SmsError.NetworkUnavailable
        is IllegalStateException -> SmsError.SendFailed(message = throwable.message)
        else -> SmsError.Unknown(throwable.message)
    }
}
