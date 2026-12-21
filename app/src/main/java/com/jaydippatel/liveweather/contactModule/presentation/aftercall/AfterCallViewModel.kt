package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.AfterCallSummary
import com.jaydippatel.liveweather.contactModule.domain.usecase.LoadAfterCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.PlaceCallUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AfterCallViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loadAfterCallUseCase: LoadAfterCallUseCase,
    private val placeCallUseCase: PlaceCallUseCase
) : ViewModel() {

    private val requestedNumber: String? =
        savedStateHandle.get<String>(AfterCallActivity.EXTRA_NUMBER)

    private val _uiState = MutableStateFlow<AfterCallUiState>(AfterCallUiState.Loading)
    val uiState: StateFlow<AfterCallUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AfterCallEvent>()
    val events: SharedFlow<AfterCallEvent> = _events.asSharedFlow()

    init {
        load()
    }

    fun callAgain() {
        val number = (_uiState.value as? AfterCallUiState.Content)?.number ?: return
        viewModelScope.launch {
            when (placeCallUseCase(number)) {
                is ContactResult.Success -> Unit
                is ContactResult.Error ->
                    _events.emit(AfterCallEvent.ShowMessage(R.string.contact_call_unavailable))
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.value = AfterCallUiState.Loading
            _uiState.value = when (val result = loadAfterCallUseCase(requestedNumber)) {
                is ContactResult.Success -> result.data?.toContent() ?: AfterCallUiState.Empty
                is ContactResult.Error -> AfterCallUiState.Empty
            }
        }
    }

    private fun AfterCallSummary.toContent(): AfterCallUiState.Content {
        val displayName = name?.takeIf { it.isNotBlank() } ?: number
        return AfterCallUiState.Content(
            number = number,
            displayName = displayName,
            callType = type,
            photoUri = photoUri?.takeIf { it.isNotBlank() },
            durationSeconds = durationSeconds
        )
    }
}
