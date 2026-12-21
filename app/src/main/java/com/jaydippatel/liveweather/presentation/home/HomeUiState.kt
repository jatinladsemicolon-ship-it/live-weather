package com.jaydippatel.liveweather.presentation.home

import com.jaydippatel.liveweather.domain.model.WeatherOverview

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val weather: WeatherOverview? = null,
    val isHourlyExpanded: Boolean = true,
    val isDetailsExpanded: Boolean = true,
    val isDailyExpanded: Boolean = true,
    val isSunriseExpanded: Boolean = true,
    val isRadarExpanded: Boolean = true,
    val isAqiExpanded: Boolean = true
)

sealed interface HomeUiEvent {
    data object ShowLoadError : HomeUiEvent
    data object ShowRefreshCooldown : HomeUiEvent
}
