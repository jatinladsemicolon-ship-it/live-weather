package com.jaydippatel.liveweather.presentation.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.domain.usecase.SetDefaultCityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CityAddedUiEvent {
    data object ReturnToManageCities : CityAddedUiEvent
    data object ShowError : CityAddedUiEvent
}

@HiltViewModel
class CityAddedViewModel @Inject constructor(
    private val setDefaultCity: SetDefaultCityUseCase
) : ViewModel() {

    private val _uiEvent = MutableSharedFlow<CityAddedUiEvent>()
    val uiEvent = _uiEvent.asSharedFlow()

    fun setAsDefault(cityId: String) {
        viewModelScope.launch {
            try {
                setDefaultCity(cityId)
                _uiEvent.emit(CityAddedUiEvent.ReturnToManageCities)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(CityAddedUiEvent.ShowError)
            }
        }
    }

    fun returnWithoutSettingDefault() {
        viewModelScope.launch { _uiEvent.emit(CityAddedUiEvent.ReturnToManageCities) }
    }
}
