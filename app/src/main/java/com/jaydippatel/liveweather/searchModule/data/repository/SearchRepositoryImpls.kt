package com.jaydippatel.liveweather.searchModule.data.repository

import com.jaydippatel.liveweather.searchModule.core.SearchConstants
import com.jaydippatel.liveweather.searchModule.core.SearchDispatcherProvider
import com.jaydippatel.liveweather.searchModule.core.SearchError
import com.jaydippatel.liveweather.searchModule.core.SearchOutcome
import com.jaydippatel.liveweather.searchModule.data.datasource.SearchLocalDataSource
import com.jaydippatel.liveweather.searchModule.domain.model.SearchContact
import com.jaydippatel.liveweather.searchModule.domain.model.SearchConversation
import com.jaydippatel.liveweather.searchModule.domain.model.SearchMessage
import com.jaydippatel.liveweather.searchModule.domain.model.UnifiedSearchResult
import com.jaydippatel.liveweather.searchModule.domain.query.SearchQuery
import com.jaydippatel.liveweather.searchModule.domain.query.SearchRanker
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchContactRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchConversationRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchMessageRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.UnifiedSearchRepository
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationWithParticipants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchContactRepositoryImpl @Inject constructor(
    private val localDataSource: SearchLocalDataSource,
    private val dispatchers: SearchDispatcherProvider
) : SearchContactRepository {

    override suspend fun searchContacts(
        query: String,
        limit: Int
    ): SearchOutcome<List<SearchContact>> = withContext(dispatchers.io) {
        runSearch {
            val parsed = SearchQuery.parse(query)
            if (parsed.isEmpty) return@runSearch emptyList()
            localDataSource.searchContacts(parsed)
                .map { entity ->
                    SearchContact(
                        id = entity.id,
                        name = entity.name,
                        phoneNumber = entity.phoneNumber,
                        phoneNumber2 = entity.phoneNumber2,
                        photoUri = entity.photoUri
                    )
                }
                .filter { SearchRanker.matches(parsed, it.name, it.phoneNumber, it.phoneNumber2) }
                .distinctBy { it.id }
                .sortedWith(
                    compareBy<SearchContact> {
                        SearchRanker.score(parsed, it.name, it.phoneNumber, it.phoneNumber2)
                    }.thenBy { it.name.lowercase() }
                )
                .take(limit.coerceAtMost(SearchConstants.MAX_CONTACTS))
        }
    }
}

@Singleton
class SearchConversationRepositoryImpl @Inject constructor(
    private val localDataSource: SearchLocalDataSource,
    private val dispatchers: SearchDispatcherProvider
) : SearchConversationRepository {

    override suspend fun searchConversations(
        query: String,
        limit: Int
    ): SearchOutcome<List<SearchConversation>> = withContext(dispatchers.io) {
        runSearch {
            val parsed = SearchQuery.parse(query)
            if (parsed.isEmpty) return@runSearch emptyList()
            localDataSource.searchConversations(parsed)
                .map { item ->
                    val participant = item.participants.firstOrNull { !it.isSelf }
                    val snippet = item.conversation.lastMessageId
                        ?.let { localDataSource.getMessageBody(it) }
                        .orEmpty()
                    SearchConversation(
                        id = item.conversation.id,
                        title = item.conversation.title,
                        address = participant?.address.orEmpty(),
                        snippet = snippet,
                        updatedAtMillis = item.conversation.updatedAtMillis,
                        photoUri = participant?.avatarUri
                    ) to item
                }
                .filter { (hit, item) ->
                    SearchRanker.matches(
                        parsed,
                        hit.title,
                        hit.address,
                        *item.participants.map { it.displayName }.toTypedArray(),
                        *item.participants.map { it.address }.toTypedArray()
                    )
                }
                .distinctBy { it.first.id }
                .sortedWith(
                    compareBy<Pair<SearchConversation, ConversationWithParticipants>> { pair ->
                        val hit = pair.first
                        val item = pair.second
                        SearchRanker.score(
                            parsed,
                            hit.title,
                            hit.address,
                            *item.participants.map { it.displayName }.toTypedArray(),
                            *item.participants.map { it.address }.toTypedArray()
                        )
                    }.thenByDescending { it.first.updatedAtMillis }
                )
                .map { it.first }
                .take(limit.coerceAtMost(SearchConstants.MAX_CONVERSATIONS))
        }
    }
}

@Singleton
class SearchMessageRepositoryImpl @Inject constructor(
    private val localDataSource: SearchLocalDataSource,
    private val dispatchers: SearchDispatcherProvider
) : SearchMessageRepository {

    override suspend fun searchMessages(
        query: String,
        limit: Int
    ): SearchOutcome<List<SearchMessage>> = withContext(dispatchers.io) {
        runSearch {
            val parsed = SearchQuery.parse(query)
            if (parsed.isEmpty) return@runSearch emptyList()
            localDataSource.searchMessages(parsed)
                .map { item ->
                    SearchMessage(
                        id = item.message.id,
                        conversationId = item.message.conversationId,
                        address = item.message.recipientAddress,
                        body = item.message.body,
                        createdAtMillis = item.message.createdAtMillis,
                        isIncoming = item.message.isIncoming
                    )
                }
                .filter { SearchRanker.matches(parsed, it.body, it.address) }
                .distinctBy { it.id }
                .sortedWith(
                    compareBy<SearchMessage> { SearchRanker.score(parsed, it.body, it.address) }
                        .thenByDescending { it.createdAtMillis }
                )
                .take(limit.coerceAtMost(SearchConstants.MAX_MESSAGES))
        }
    }
}

@Singleton
class UnifiedSearchRepositoryImpl @Inject constructor(
    private val contactRepository: SearchContactRepository,
    private val conversationRepository: SearchConversationRepository,
    private val messageRepository: SearchMessageRepository,
    private val dispatchers: SearchDispatcherProvider
) : UnifiedSearchRepository {

    override suspend fun search(query: String): SearchOutcome<UnifiedSearchResult> =
        withContext(dispatchers.default) {
            val parsed = SearchQuery.parse(query)
            if (parsed.isEmpty) {
                return@withContext SearchOutcome.Success(UnifiedSearchResult.empty())
            }
            coroutineScope {
                val contacts = async {
                    contactRepository.searchContacts(parsed.text, SearchConstants.MAX_CONTACTS)
                }
                val conversations = async {
                    conversationRepository.searchConversations(
                        parsed.text,
                        SearchConstants.MAX_CONVERSATIONS
                    )
                }
                val messages = async {
                    messageRepository.searchMessages(parsed.text, SearchConstants.MAX_MESSAGES)
                }
                val contactResult = contacts.await()
                val conversationResult = conversations.await()
                val messageResult = messages.await()
                val firstError = listOf(contactResult, conversationResult, messageResult)
                    .filterIsInstance<SearchOutcome.Error>()
                    .firstOrNull()
                if (firstError != null) {
                    firstError
                } else {
                    SearchOutcome.Success(
                        UnifiedSearchResult(
                            query = parsed.text,
                            contacts = (contactResult as SearchOutcome.Success).data,
                            conversations = (conversationResult as SearchOutcome.Success).data,
                            messages = (messageResult as SearchOutcome.Success).data
                        )
                    )
                }
            }
        }
}

private suspend inline fun <T> runSearch(crossinline block: suspend () -> T): SearchOutcome<T> {
    return try {
        SearchOutcome.Success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        SearchOutcome.Error(SearchError.DatabaseError(error.message))
    }
}
