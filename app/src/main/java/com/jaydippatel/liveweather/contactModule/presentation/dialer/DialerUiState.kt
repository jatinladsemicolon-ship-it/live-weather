package com.jaydippatel.liveweather.contactModule.presentation.dialer

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

enum class DialerCallFilter {
    ALL,
    MISSED,
    INCOMING,
    OUTGOING
}

enum class RecentCardEdge {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

sealed interface DayLabel {
    data object Today : DayLabel
    data object Yesterday : DayLabel
    data class Other(val text: String) : DayLabel
}

sealed interface RecentListItem {
    data class Header(
        val key: String,
        val label: DayLabel
    ) : RecentListItem

    data class Call(
        val id: Long,
        val title: String,
        val number: String,
        val timeText: String,
        @param:StringRes val detailPrefixRes: Int?,
        @param:ColorRes val subtitleColorRes: Int,
        @param:DrawableRes val directionIconRes: Int,
        val photoUri: String?,
        val avatarLetter: String,
        @param:ColorRes val avatarColorRes: Int,
        val isBlocked: Boolean,
        val cardEdge: RecentCardEdge,
        val callCount: Int = 1,
        val groupedIds: List<Long> = listOf(id)
    ) : RecentListItem
}

sealed interface DialerUiState {
    data object Loading : DialerUiState

    data class Ready(
        val filter: DialerCallFilter,
        val items: List<RecentListItem>,
        val selectedIds: Set<Long> = emptySet()
    ) : DialerUiState

    data class PermissionDenied(val openSettings: Boolean) : DialerUiState
}

sealed interface DialerEvent {
    data class PlaceCall(val number: String) : DialerEvent
}
