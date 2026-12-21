package com.jaydippatel.liveweather.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.domain.model.SavedCity
import com.jaydippatel.liveweather.domain.usecase.GetWeatherForecastUseCase
import com.jaydippatel.liveweather.domain.usecase.ObserveDefaultCityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getWeatherForecastUseCase: GetWeatherForecastUseCase,
    private val observeDefaultCity: ObserveDefaultCityUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(isLoading = true))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<HomeUiEvent>()
    val uiEvent: SharedFlow<HomeUiEvent> = _uiEvent.asSharedFlow()

    private var currentQuery: String = ""
    private var hasExplicitLocationSelection = false
    private var weatherLoadJob: Job? = null
    private var hasObservedDefaultCity = false
    private var observedDefaultCityId: String? = null

    init {
        viewModelScope.launch {
            try {
                observeDefaultCity().collect { city ->
                    if (!hasObservedDefaultCity) {
                        hasObservedDefaultCity = true
                        observedDefaultCityId = city?.id
                    } else if (observedDefaultCityId != city?.id) {
                        observedDefaultCityId = city?.id
                        loadWeatherForDefaultCity(city)
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(HomeUiEvent.ShowLoadError)
            }
        }
    }

    fun loadInitialWeatherIfNeeded() {
        if (hasExplicitLocationSelection ||
            (currentQuery.isNotEmpty() && _uiState.value.weather != null)
        ) return

        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            val defaultCity = try {
                observeDefaultCity().first()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
            val selectedQuery = try {
                getWeatherForecastUseCase.getSelectedCityQuery().first()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                ""
            }
            val savedQuery = when {
                selectedQuery.isNotBlank() -> selectedQuery
                defaultCity != null -> "${defaultCity.lat},${defaultCity.lon}"
                else -> ""
            }
            if (savedQuery.isNotBlank() && !hasExplicitLocationSelection) {
                loadWeather(savedQuery)
            }
        }
    }

    fun loadWeatherForSelection(query: String) {
        if (query.isBlank()) return

        hasExplicitLocationSelection = true
        currentQuery = query
        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            getWeatherForecastUseCase.saveSelectedCityQuery(query)
            loadWeather(query)
        }
    }

    fun loadWeatherForCurrentLocation(query: String) {
        if (query.isBlank()) return

        hasExplicitLocationSelection = true
        currentQuery = query
        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            if (_uiState.value.weather == null) {
                restorePreviouslySelectedWeather(query)
            }
            getWeatherForecastUseCase.saveSelectedCityQuery(query)
            loadWeather(query)
        }
    }

    fun loadWeatherTemporarily(query: String) {
        if (query.isBlank()) return

        hasExplicitLocationSelection = true
        currentQuery = query
        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            loadWeather(query)
        }
    }

    fun retryLoadWeather() {
        val targetQuery = currentQuery
        if (targetQuery.isBlank()) return
        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            loadWeather(targetQuery)
        }
    }

    fun refreshWeather(): Boolean {
        val state = _uiState.value
        if (state.isLoading) return false
        val query = currentQuery.takeIf { it.isNotBlank() } ?: run {
            _uiState.update { it.copy(isRefreshing = false) }
            return false
        }
        if (!ApiProtectionConfig.tryAcquireHomeRefresh(query)) {
            _uiState.update { it.copy(isRefreshing = false) }
            viewModelScope.launch {
                _uiEvent.emit(HomeUiEvent.ShowRefreshCooldown)
            }
            return false
        }

        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            loadWeather(query, isRefreshing = state.weather != null)
        }
        return true
    }

    private fun loadWeatherForDefaultCity(city: SavedCity?) {
        hasExplicitLocationSelection = false
        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            val query = city?.let { "${it.lat},${it.lon}" }.orEmpty()
            if (query.isNotBlank()) {
                loadWeather(query)
            }
        }
    }

    fun toggleHourlySection() {
        _uiState.update { it.copy(isHourlyExpanded = !it.isHourlyExpanded) }
    }

    fun toggleDetailsSection() {
        _uiState.update { it.copy(isDetailsExpanded = !it.isDetailsExpanded) }
    }

    fun toggleDailySection() {
        _uiState.update { it.copy(isDailyExpanded = !it.isDailyExpanded) }
    }

    fun toggleSunriseSection() {
        _uiState.update { it.copy(isSunriseExpanded = !it.isSunriseExpanded) }
    }

    fun toggleRadarSection() {
        _uiState.update { it.copy(isRadarExpanded = !it.isRadarExpanded) }
    }

    fun toggleAqiSection() {
        _uiState.update { it.copy(isAqiExpanded = !it.isAqiExpanded) }
    }

    private suspend fun loadWeather(query: String, isRefreshing: Boolean = false) {
        if (query.isBlank()) {
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            return
        }
        currentQuery = query
        _uiState.update {
            it.copy(isLoading = true, isRefreshing = isRefreshing)
        }

        val cachedWeather = getWeatherForecastUseCase.getCachedWeatherForecast(query)
        if (cachedWeather != null && currentQuery == query) {
            _uiState.update { it.copy(weather = cachedWeather) }
        }

        getWeatherForecastUseCase(query = query)
            .onSuccess { overview ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        weather = overview
                    )
                }
            }
            .onFailure {
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false)
                }
                _uiEvent.emit(HomeUiEvent.ShowLoadError)
            }
    }

    private suspend fun restorePreviouslySelectedWeather(currentLocationQuery: String) {
        val previousQuery = try {
            getWeatherForecastUseCase.getSelectedCityQuery().first()
                .takeIf(String::isNotBlank)
                ?: observeDefaultCity().first()?.let { "${it.lat},${it.lon}" }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        } ?: return

        if (previousQuery == currentLocationQuery) return

        val cachedWeather = getWeatherForecastUseCase.getCachedWeatherForecast(previousQuery)
        if (cachedWeather != null && _uiState.value.weather == null) {
            _uiState.update { it.copy(weather = cachedWeather) }
        }
    }
}
