package com.jaydippatel.liveweather.smsModule.presentation.spam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.usecase.AddBlockedKeywordUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedKeywordsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedNumbersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RemoveBlockedKeywordUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UnblockNumberUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class SpamBlockViewModel @Inject constructor(
    observeBlockedNumbersUseCase: ObserveBlockedNumbersUseCase,
    observeBlockedKeywordsUseCase: ObserveBlockedKeywordsUseCase,
    private val unblockNumberUseCase: UnblockNumberUseCase,
    private val addBlockedKeywordUseCase: AddBlockedKeywordUseCase,
    private val removeBlockedKeywordUseCase: RemoveBlockedKeywordUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpamBlockUiState())
    val uiState: StateFlow<SpamBlockUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SpamBlockEvent>()
    val events: SharedFlow<SpamBlockEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                observeBlockedNumbersUseCase(),
                observeBlockedKeywordsUseCase()
            ) { numbers, keywords ->
                SpamBlockUiState(numbers = numbers, keywords = keywords)
            }.collect { _uiState.value = it }
        }
    }

    fun addKeyword(keyword: String) {
        viewModelScope.launch {
            when (addBlockedKeywordUseCase(keyword)) {
                is SmsResult.Success -> _events.emit(SpamBlockEvent.KeywordAdded)
                is SmsResult.Error -> _events.emit(SpamBlockEvent.ActionFailed)
            }
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            if (removeBlockedKeywordUseCase(keyword) is SmsResult.Error) {
                _events.emit(SpamBlockEvent.ActionFailed)
            }
        }
    }

    fun unblock(address: String) {
        viewModelScope.launch {
            if (unblockNumberUseCase(address) is SmsResult.Error) {
                _events.emit(SpamBlockEvent.ActionFailed)
            }
        }
    }
}
