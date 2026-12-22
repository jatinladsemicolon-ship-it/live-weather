package com.jaydippatel.liveweather.searchModule.domain.repository

import com.jaydippatel.liveweather.searchModule.core.SearchOutcome
import com.jaydippatel.liveweather.searchModule.domain.model.SearchContact
import com.jaydippatel.liveweather.searchModule.domain.model.SearchConversation
import com.jaydippatel.liveweather.searchModule.domain.model.SearchMessage
import com.jaydippatel.liveweather.searchModule.domain.model.UnifiedSearchResult

interface SearchContactRepository {
    suspend fun searchContacts(query: String, limit: Int): SearchOutcome<List<SearchContact>>
}

interface SearchConversationRepository {
    suspend fun searchConversations(query: String, limit: Int): SearchOutcome<List<SearchConversation>>
}

interface SearchMessageRepository {
    suspend fun searchMessages(query: String, limit: Int): SearchOutcome<List<SearchMessage>>
}

interface UnifiedSearchRepository {
    suspend fun search(query: String): SearchOutcome<UnifiedSearchResult>
}
