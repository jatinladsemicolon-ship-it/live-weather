package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.FilterCitiesUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.GetAvailableCitiesUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.SaveSelectedWorldClockUseCase
import com.jaydippatel.liveweather.alarmclockModule.presentation.selectcity.SelectCityUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SelectCityViewModel @Inject constructor(
    private val getAvailableCities: GetAvailableCitiesUseCase,
    private val filterCities: FilterCitiesUseCase,
    private val saveSelectedWorldClock: SaveSelectedWorldClockUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SelectCityUiState())
    val uiState: StateFlow<SelectCityUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private var allCities: List<WorldClock> = emptyList()

    init {
        viewModelScope.launch {
            allCities = withContext(Dispatchers.Default) { getAvailableCities() }
            _uiState.update { it.copy(cities = allCities) }
        }
    }

    fun onQueryChanged(query: String) {
        _uiState.update {
            it.copy(
                query = query,
                cities = filterCities(allCities, query)
            )
        }
    }

    fun onCitySelected(clock: WorldClock) {
        _uiState.update { it.copy(selectedTimezoneId = clock.timezoneId) }
    }

    fun onConfirmClicked() {
        val selectedId = _uiState.value.selectedTimezoneId ?: return
        val selected = allCities.firstOrNull { it.timezoneId == selectedId } ?: return
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            saveSelectedWorldClock(selected)
            _events.emit(Event.Saved)
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    sealed interface Event {
        data object Saved : Event
    }
}
