package com.jaydippatel.liveweather.searchModule.data.datasource

import com.jaydippatel.liveweather.contactModule.data.local.dao.ContactDao
import com.jaydippatel.liveweather.contactModule.data.local.entity.CachedContactEntity
import com.jaydippatel.liveweather.searchModule.core.SearchConstants
import com.jaydippatel.liveweather.searchModule.domain.query.SearchQuery
import com.jaydippatel.liveweather.smsModule.data.local.dao.ConversationDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.MessageDao
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationWithParticipants
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageWithAttachments
import javax.inject.Inject
import javax.inject.Singleton

interface SearchLocalDataSource {
    suspend fun searchContacts(query: SearchQuery): List<CachedContactEntity>
    suspend fun searchConversations(query: SearchQuery): List<ConversationWithParticipants>
    suspend fun searchMessages(query: SearchQuery): List<MessageWithAttachments>
    suspend fun getMessageBody(messageId: String): String?
}

@Singleton
class RoomSearchLocalDataSource @Inject constructor(
    private val contactDao: ContactDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) : SearchLocalDataSource {

    override suspend fun searchContacts(query: SearchQuery): List<CachedContactEntity> {
        return contactDao.searchContactsForUnified(
            escapedQuery = query.escapedLike,
            digits = query.digits.takeIf { it.length >= SearchConstants.MIN_PHONE_DIGITS }.orEmpty(),
            candidateLimit = SearchConstants.CANDIDATE_LIMIT
        )
    }

    override suspend fun searchConversations(query: SearchQuery): List<ConversationWithParticipants> {
        return conversationDao.searchConversationsForUnified(
            escapedQuery = query.escapedLike,
            digits = query.digits.takeIf { it.length >= SearchConstants.MIN_PHONE_DIGITS }.orEmpty(),
            candidateLimit = SearchConstants.CANDIDATE_LIMIT
        )
    }

    override suspend fun searchMessages(query: SearchQuery): List<MessageWithAttachments> {
        return messageDao.searchMessagesForUnified(
            escapedQuery = query.escapedLike,
            digits = query.digits.takeIf { it.length >= SearchConstants.MIN_PHONE_DIGITS }.orEmpty(),
            candidateLimit = SearchConstants.CANDIDATE_LIMIT
        )
    }

    override suspend fun getMessageBody(messageId: String): String? {
        return messageDao.getMessageById(messageId)?.message?.body
    }
}
