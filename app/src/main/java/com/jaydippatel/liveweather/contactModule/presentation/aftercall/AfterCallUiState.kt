package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import androidx.annotation.StringRes
import com.jaydippatel.liveweather.contactModule.domain.model.CallType

sealed interface AfterCallUiState {
    data object Loading : AfterCallUiState
    data object Empty : AfterCallUiState
    data class Content(
        val number: String,
        val displayName: String,
        val callType: CallType,
        val photoUri: String?,
        val durationSeconds: Long
    ) : AfterCallUiState
}

sealed interface AfterCallEvent {
    data class ShowMessage(@param:StringRes val messageRes: Int) : AfterCallEvent
}
