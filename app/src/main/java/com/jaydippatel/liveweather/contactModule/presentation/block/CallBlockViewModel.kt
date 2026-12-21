package com.jaydippatel.liveweather.contactModule.presentation.block

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.usecase.BlockCallNumberUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveBlockedCallNumbersUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.UnblockCallNumberUseCase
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
class CallBlockViewModel @Inject constructor(
    observeBlockedCallNumbersUseCase: ObserveBlockedCallNumbersUseCase,
    private val blockCallNumberUseCase: BlockCallNumberUseCase,
    private val unblockCallNumberUseCase: UnblockCallNumberUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(CallBlockUiState())
    val uiState: StateFlow<CallBlockUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CallBlockEvent>()
    val events: SharedFlow<CallBlockEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            observeBlockedCallNumbersUseCase().collect { numbers ->
                _uiState.value = CallBlockUiState(numbers = numbers)
            }
        }
    }

    fun blockNumber(number: String, contactName: String? = null) {
        viewModelScope.launch {
            when (blockCallNumberUseCase(number, contactName)) {
                is ContactResult.Success -> Unit
                is ContactResult.Error -> _events.emit(CallBlockEvent.ActionFailed)
            }
        }
    }

    fun unblockNumber(number: String) {
        viewModelScope.launch {
            when (unblockCallNumberUseCase(number)) {
                is ContactResult.Success -> Unit
                is ContactResult.Error -> _events.emit(CallBlockEvent.ActionFailed)
            }
        }
    }
}
