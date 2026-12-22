package com.jaydippatel.liveweather.searchModule.domain.usecase

import com.jaydippatel.liveweather.searchModule.core.SearchConstants
import com.jaydippatel.liveweather.searchModule.core.SearchOutcome
import com.jaydippatel.liveweather.searchModule.domain.model.SearchContact
import com.jaydippatel.liveweather.searchModule.domain.model.SearchConversation
import com.jaydippatel.liveweather.searchModule.domain.model.SearchMessage
import com.jaydippatel.liveweather.searchModule.domain.model.UnifiedSearchResult
import com.jaydippatel.liveweather.searchModule.domain.query.SearchQuery
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchContactRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchConversationRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchMessageRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.UnifiedSearchRepository
import javax.inject.Inject

class SearchContactsUseCase @Inject constructor(
    private val repository: SearchContactRepository
) {
    suspend operator fun invoke(
        query: String,
        limit: Int = SearchConstants.MAX_CONTACTS
    ): SearchOutcome<List<SearchContact>> {
        val parsed = SearchQuery.parse(query)
        if (parsed.isEmpty) return SearchOutcome.Success(emptyList())
        return repository.searchContacts(parsed.text, limit.coerceAtMost(SearchConstants.MAX_CONTACTS))
    }
}

class SearchConversationsUseCase @Inject constructor(
    private val repository: SearchConversationRepository
) {
    suspend operator fun invoke(
        query: String,
        limit: Int = SearchConstants.MAX_CONVERSATIONS
    ): SearchOutcome<List<SearchConversation>> {
        val parsed = SearchQuery.parse(query)
        if (parsed.isEmpty) return SearchOutcome.Success(emptyList())
        return repository.searchConversations(
            parsed.text,
            limit.coerceAtMost(SearchConstants.MAX_CONVERSATIONS)
        )
    }
}

class SearchMessagesUseCase @Inject constructor(
    private val repository: SearchMessageRepository
) {
    suspend operator fun invoke(
        query: String,
        limit: Int = SearchConstants.MAX_MESSAGES
    ): SearchOutcome<List<SearchMessage>> {
        val parsed = SearchQuery.parse(query)
        if (parsed.isEmpty) return SearchOutcome.Success(emptyList())
        return repository.searchMessages(parsed.text, limit.coerceAtMost(SearchConstants.MAX_MESSAGES))
    }
}

class UnifiedSearchUseCase @Inject constructor(
    private val repository: UnifiedSearchRepository
) {
    suspend operator fun invoke(query: String): SearchOutcome<UnifiedSearchResult> {
        val parsed = SearchQuery.parse(query)
        if (parsed.isEmpty) return SearchOutcome.Success(UnifiedSearchResult.empty())
        return repository.search(parsed.text)
    }
}
