package com.jaydippatel.liveweather.searchModule.domain.model

data class SearchContact(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val phoneNumber2: String? = null,
    val photoUri: String? = null
)

data class SearchConversation(
    val id: String,
    val title: String,
    val address: String,
    val snippet: String,
    val updatedAtMillis: Long,
    val photoUri: String? = null
)

data class SearchMessage(
    val id: String,
    val conversationId: String,
    val address: String,
    val body: String,
    val createdAtMillis: Long,
    val isIncoming: Boolean
)

data class UnifiedSearchResult(
    val query: String,
    val contacts: List<SearchContact>,
    val conversations: List<SearchConversation>,
    val messages: List<SearchMessage>
) {
    val isEmpty: Boolean
        get() = contacts.isEmpty() && conversations.isEmpty() && messages.isEmpty()

    companion object {
        fun empty(query: String = "") = UnifiedSearchResult(
            query = query,
            contacts = emptyList(),
            conversations = emptyList(),
            messages = emptyList()
        )
    }
}
