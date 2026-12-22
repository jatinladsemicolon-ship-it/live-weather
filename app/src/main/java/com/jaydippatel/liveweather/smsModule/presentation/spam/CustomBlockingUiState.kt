package com.jaydippatel.liveweather.smsModule.presentation.spam

import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword

enum class CustomBlockingTab {
    KEYWORDS,
    NUMBERS
}

data class CustomBlockingUiState(
    val activeTab: CustomBlockingTab = CustomBlockingTab.KEYWORDS,
    val keywords: List<BlockedKeyword> = emptyList(),
    val numbers: List<BlockedContact> = emptyList()
)

sealed interface CustomBlockingRow {
    data class KeywordItem(val keyword: BlockedKeyword) : CustomBlockingRow
    data class NumberItem(val contact: BlockedContact) : CustomBlockingRow
}

sealed interface CustomBlockingEvent {
    data object ActionFailed : CustomBlockingEvent
}
