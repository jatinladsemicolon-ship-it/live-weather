package com.jaydippatel.liveweather.presentation.alert

import com.jaydippatel.liveweather.domain.model.WeatherAlert

data class WeatherAlertUiState(
    val isLoading: Boolean = false,
    val alerts: List<WeatherAlert> = emptyList(),
    val isEmpty: Boolean = false
)

sealed interface WeatherAlertUiEvent {
    data object ShowLoadError : WeatherAlertUiEvent
}
