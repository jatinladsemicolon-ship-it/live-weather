package com.jaydippatel.liveweather.presentation.radar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.domain.model.RadarWeatherLayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal data class RadarLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

internal data class RadarUiState(
    val layer: RadarWeatherLayer = RadarWeatherLayer.PRECIPITATION,
    val theme: RadarMapTheme = RadarMapTheme.LIGHT,
    val hourOffset: Int = 0,
    val isPlaying: Boolean = false,
    val location: RadarLocation? = null
)

@HiltViewModel
internal class RadarViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RadarUiState(
            layer = RadarWeatherLayer.fromName(savedStateHandle[KEY_LAYER]),
            theme = RadarMapTheme.fromName(savedStateHandle[KEY_THEME]),
            hourOffset = (savedStateHandle[KEY_HOUR_OFFSET] ?: 0).coerceIn(0, MAX_FORECAST_HOURS),
            location = readSavedLocation()
        )
    )
    val uiState: StateFlow<RadarUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null

    fun selectLayer(layer: RadarWeatherLayer) {
        savedStateHandle[KEY_LAYER] = layer.name
        _uiState.update { it.copy(layer = layer) }
    }

    fun selectTheme(theme: RadarMapTheme) {
        savedStateHandle[KEY_THEME] = theme.name
        _uiState.update { it.copy(theme = theme) }
    }

    fun selectHourOffset(offset: Int) {
        val safeOffset = offset.coerceIn(0, MAX_FORECAST_HOURS)
        savedStateHandle[KEY_HOUR_OFFSET] = safeOffset
        _uiState.update { it.copy(hourOffset = safeOffset) }
    }

    fun selectLocation(location: RadarLocation) {
        savedStateHandle[KEY_LOCATION_NAME] = location.name
        savedStateHandle[KEY_LATITUDE] = location.latitude
        savedStateHandle[KEY_LONGITUDE] = location.longitude
        _uiState.update { it.copy(location = location) }
    }

    fun clearLocation() {
        savedStateHandle.remove<String>(KEY_LOCATION_NAME)
        savedStateHandle.remove<Double>(KEY_LATITUDE)
        savedStateHandle.remove<Double>(KEY_LONGITUDE)
        _uiState.update { it.copy(location = null) }
    }

    fun togglePlayback() {
        if (playbackJob?.isActive == true) {
            stopPlayback()
            return
        }

        if (_uiState.value.hourOffset >= MAX_FORECAST_HOURS) {
            selectHourOffset(0)
        }
        _uiState.update { it.copy(isPlaying = true) }
        playbackJob = viewModelScope.launch {
            while (_uiState.value.hourOffset < MAX_FORECAST_HOURS) {
                delay(PLAYBACK_INTERVAL_MS)
                selectHourOffset(_uiState.value.hourOffset + 1)
            }
            _uiState.update { it.copy(isPlaying = false) }
            playbackJob = null
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false) }
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }

    private fun readSavedLocation(): RadarLocation? {
        val name = savedStateHandle.get<String>(KEY_LOCATION_NAME) ?: return null
        val latitude = savedStateHandle.get<Double>(KEY_LATITUDE) ?: return null
        val longitude = savedStateHandle.get<Double>(KEY_LONGITUDE) ?: return null
        return RadarLocation(name, latitude, longitude)
    }

    private companion object {
        const val MAX_FORECAST_HOURS = 72
        const val PLAYBACK_INTERVAL_MS = 900L
        const val KEY_LAYER = "radar_layer"
        const val KEY_THEME = "radar_theme"
        const val KEY_HOUR_OFFSET = "radar_hour_offset"
        const val KEY_LOCATION_NAME = "radar_location_name"
        const val KEY_LATITUDE = "radar_latitude"
        const val KEY_LONGITUDE = "radar_longitude"
    }
}
