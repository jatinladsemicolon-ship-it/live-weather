package com.jaydippatel.liveweather.contactModule.presentation.block

import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber

data class CallBlockUiState(
    val numbers: List<BlockedCallNumber> = emptyList()
)

sealed interface CallBlockEvent {
    data object ActionFailed : CallBlockEvent
}
