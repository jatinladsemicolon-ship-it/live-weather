package com.jaydippatel.liveweather.alarmclockModule.presentation.selectcity

import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock

data class SelectCityUiState(
    val query: String = "",
    val cities: List<WorldClock> = emptyList(),
    val selectedTimezoneId: String? = null,
    val isSaving: Boolean = false
)
