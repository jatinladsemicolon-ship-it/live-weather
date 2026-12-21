package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import androidx.annotation.ColorRes

data class SelectContactPerson(
    val id: Long,
    val name: String,
    val number: String,
    val photoUri: String?,
    val isFavorite: Boolean
)

sealed interface SelectContactSection {
    data object Favorite : SelectContactSection
    data class Letter(val value: String) : SelectContactSection
}

sealed interface SelectContactListItem {
    data class Header(val section: SelectContactSection) : SelectContactListItem

    data class Person(
        val contact: SelectContactPerson,
        @param:ColorRes val avatarColorRes: Int,
        val initial: String,
        val selectionVisible: Boolean,
        val selected: Boolean
    ) : SelectContactListItem

    data class SendTo(val number: String) : SelectContactListItem
}

data class SelectContactChip(
    val key: String,
    val name: String,
    val initial: String,
    @param:ColorRes val avatarColorRes: Int
)

data class SelectContactUiState(
    val isLoading: Boolean = false,
    val hasContacts: Boolean = false,
    val query: String = "",
    val items: List<SelectContactListItem> = emptyList(),
    val indexLetters: List<String> = emptyList(),
    val chips: List<SelectContactChip> = emptyList(),
    val title: String = "",
    val showGroup: Boolean = false,
    val showNext: Boolean = false,
    val nextEnabled: Boolean = false,
    val showDone: Boolean = false,
    val doneEnabled: Boolean = false,
    val coloredAvatars: Boolean = true
)

sealed interface SelectContactEvent {
    data class OpenCompose(val name: String, val number: String) : SelectContactEvent
    data class OpenCreateGroup(val people: List<SelectContactPerson>) : SelectContactEvent
    data class ReturnSingle(val name: String, val number: String) : SelectContactEvent
    data class ReturnMany(val names: List<String>, val numbers: List<String>) : SelectContactEvent
    data class ShowMessage(val message: String) : SelectContactEvent
    data object ShowPermissionDenied : SelectContactEvent
}
