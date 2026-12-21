package com.jaydippatel.liveweather.contactModule.presentation.quickcall

import com.jaydippatel.liveweather.contactModule.domain.model.QuickCallResponse

data class QuickCallUiState(
    val responses: List<QuickCallResponse> = emptyList()
)
