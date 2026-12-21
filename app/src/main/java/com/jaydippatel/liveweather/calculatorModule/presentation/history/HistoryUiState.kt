package com.jaydippatel.liveweather.calculatorModule

import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity

data class HistoryUiState(
    val historyList: List<CalculatorHistoryEntity> = emptyList(),
    val isLoading: Boolean = false
)
