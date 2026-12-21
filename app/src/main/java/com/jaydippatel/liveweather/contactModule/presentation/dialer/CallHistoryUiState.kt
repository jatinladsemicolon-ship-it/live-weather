package com.jaydippatel.liveweather.contactModule.presentation.dialer

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

data class CallHistoryRow(
    val id: Long,
    @param:StringRes val titleRes: Int,
    @param:ColorRes val titleColorRes: Int,
    @param:DrawableRes val iconRes: Int,
    val timeText: String,
    val cardEdge: RecentCardEdge
)

sealed interface CallHistoryUiState {
    data object Loading : CallHistoryUiState
    data class Ready(val rows: List<CallHistoryRow>) : CallHistoryUiState
    data object Empty : CallHistoryUiState
}

sealed interface CallHistoryEvent {
    data class ShowMessage(@param:StringRes val messageRes: Int) : CallHistoryEvent
}
