package com.jaydippatel.liveweather.presentation.alert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import com.jaydippatel.liveweather.domain.usecase.GetWeatherAlertsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WeatherAlertViewModel @Inject constructor(
    private val getWeatherAlertsUseCase: GetWeatherAlertsUseCase,
    private val weatherRepository: WeatherRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeatherAlertUiState(isLoading = true))
    val uiState: StateFlow<WeatherAlertUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<WeatherAlertUiEvent>()
    val uiEvent: SharedFlow<WeatherAlertUiEvent> = _uiEvent.asSharedFlow()

    private var currentQuery: String = ""

    fun loadAlerts(explicitQuery: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isEmpty = false) }
            val query = explicitQuery?.takeIf { it.isNotBlank() } ?: runCatching {
                weatherRepository.getSelectedCityQuery().first()
            }.getOrDefault("")
            currentQuery = query

            if (query.isBlank()) {
                _uiState.update { it.copy(isLoading = false, isEmpty = true) }
                return@launch
            }

            getWeatherAlertsUseCase(query)
                .onSuccess { alerts ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            alerts = alerts,
                            isEmpty = alerts.isEmpty()
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isEmpty = it.alerts.isEmpty()
                        )
                    }
                    _uiEvent.emit(WeatherAlertUiEvent.ShowLoadError)
                }
        }
    }

    fun retry() {
        loadAlerts(currentQuery)
    }
}
