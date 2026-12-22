package com.jaydippatel.liveweather.contactModule.presentation.search

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jaydippatel.liveweather.contactModule.presentation.dialer.RecentCardEdge

enum class DialerSearchSection {
    CONTACTS,
    RECENTS
}

sealed interface DialerSearchItem {
    val stableId: String

    data class Header(
        val section: DialerSearchSection,
        val count: Int,
        val isExpanded: Boolean
    ) : DialerSearchItem {
        override val stableId: String = "header_${section.name}"
    }

    data class ContactItem(
        val id: Long,
        val name: String,
        val number: String,
        val photoUri: String?,
        val avatarLetter: String,
        @ColorRes val avatarColorRes: Int,
        val query: String,
        val cardEdge: RecentCardEdge
    ) : DialerSearchItem {
        override val stableId: String = "contact_$id"
    }

    data class RecentItem(
        val id: Long,
        val title: String,
        val number: String,
        val callCount: Int,
        val timeText: String,
        @StringRes val detailPrefixRes: Int?,
        @ColorRes val subtitleColorRes: Int,
        @DrawableRes val directionIconRes: Int,
        val photoUri: String?,
        val avatarLetter: String,
        @ColorRes val avatarColorRes: Int,
        val isBlocked: Boolean,
        val query: String,
        val cardEdge: RecentCardEdge
    ) : DialerSearchItem {
        override val stableId: String = "recent_$id"
    }
}

sealed interface DialerSearchUiState {
    data object Loading : DialerSearchUiState
    data class Empty(val query: String) : DialerSearchUiState
    data class Content(val items: List<DialerSearchItem>) : DialerSearchUiState
}
