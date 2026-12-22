package com.jaydippatel.liveweather.presentation.tabs

import androidx.annotation.ColorRes

enum class UnifiedSearchSection {
    CONTACTS,
    CONVERSATIONS,
    MESSAGES
}

enum class UnifiedSearchPermission {
    CONTACTS,
    SMS
}

sealed interface UnifiedSearchListItem {
    val stableId: String

    data class Header(
        val section: UnifiedSearchSection,
        val count: Int
    ) : UnifiedSearchListItem {
        override val stableId: String = "header_${section.name}"
    }

    data class Contact(
        val id: Long,
        val name: String,
        val number: String,
        val photoUri: String?,
        val avatarLetter: String,
        @ColorRes val avatarColorRes: Int
    ) : UnifiedSearchListItem {
        override val stableId: String = "contact_$id"
    }

    data class Conversation(
        val id: String,
        val title: String,
        val address: String,
        val snippet: String,
        val timeText: String,
        val photoUri: String?,
        val avatarLetter: String,
        @ColorRes val avatarColorRes: Int
    ) : UnifiedSearchListItem {
        override val stableId: String = "conversation_$id"
    }

    data class Message(
        val id: String,
        val conversationId: String,
        val address: String,
        val body: String,
        val timeText: String,
        val avatarLetter: String,
        @ColorRes val avatarColorRes: Int
    ) : UnifiedSearchListItem {
        override val stableId: String = "message_$id"
    }
}

data class RightDrawerUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val contactsOpenSettings: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val smsOpenSettings: Boolean = false,
    val items: List<UnifiedSearchListItem> = emptyList(),
    val isEmpty: Boolean = false,
    val isError: Boolean = false
) {
    val showResultsCard: Boolean
        get() = query.isNotBlank()
}
