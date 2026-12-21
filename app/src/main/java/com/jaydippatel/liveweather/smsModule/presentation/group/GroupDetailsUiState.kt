package com.jaydippatel.liveweather.smsModule.presentation.group

data class GroupMemberUi(
    val id: String,
    val name: String,
    val number: String,
    val initial: String,
    val avatarColorRes: Int
)

data class GroupDetailsUiState(
    val title: String,
    val members: List<GroupMemberUi> = emptyList()
)

sealed interface GroupDetailsEvent {
    data object Closed : GroupDetailsEvent
    data object NameRequired : GroupDetailsEvent
    data object DuplicateMember : GroupDetailsEvent
    data object UpdateFailed : GroupDetailsEvent
}
