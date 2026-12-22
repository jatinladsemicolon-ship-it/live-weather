package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jaydippatel.liveweather.contactModule.domain.model.CallType

data class AfterCallHistoryRow(
    val id: Long,
    val type: CallType,
    @param:DrawableRes val iconRes: Int,
    @param:StringRes val typeLabelRes: Int,
    val timestampMillis: Long,
    val durationSeconds: Long
)

sealed interface AfterCallUiState {
    data object Loading : AfterCallUiState
    data object Empty : AfterCallUiState
    data class Content(
        val number: String,
        val displayName: String,
        val callType: CallType,
        val photoUri: String?,
        val durationSeconds: Long,
        val savedContactId: Long? = null,
        val isBlocked: Boolean = false,
        val recentLogs: List<AfterCallHistoryRow> = emptyList()
    ) : AfterCallUiState
}

sealed interface AfterCallEvent {
    data class ShowMessage(@param:StringRes val messageRes: Int) : AfterCallEvent
    data class PlaceCall(val number: String) : AfterCallEvent
    data object Close : AfterCallEvent
}
