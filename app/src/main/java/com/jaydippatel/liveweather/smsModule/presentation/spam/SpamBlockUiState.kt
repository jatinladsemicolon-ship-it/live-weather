package com.jaydippatel.liveweather.smsModule.presentation.spam

import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword

data class SpamBlockUiState(
    val numbers: List<BlockedContact> = emptyList(),
    val keywords: List<BlockedKeyword> = emptyList()
)

sealed interface SpamBlockEvent {
    data object ActionFailed : SpamBlockEvent
    data object KeywordAdded : SpamBlockEvent
}
