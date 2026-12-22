package com.jaydippatel.liveweather.smsModule.presentation.spam

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.usecase.AddBlockedKeywordUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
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
class CustomBlockingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeBlockedKeywordsUseCase: ObserveBlockedKeywordsUseCase,
    observeBlockedNumbersUseCase: ObserveBlockedNumbersUseCase,
    private val addBlockedKeywordUseCase: AddBlockedKeywordUseCase,
    private val removeBlockedKeywordUseCase: RemoveBlockedKeywordUseCase,
    private val blockNumberUseCase: BlockNumberUseCase,
    private val unblockNumberUseCase: UnblockNumberUseCase
) : ViewModel() {

    private val initialTabName = savedStateHandle.get<String>(CustomBlockingActivity.EXTRA_INITIAL_TAB)
    private val activeTab = MutableStateFlow(
        runCatching {
            if (initialTabName != null) CustomBlockingTab.valueOf(initialTabName) else CustomBlockingTab.KEYWORDS
        }.getOrDefault(CustomBlockingTab.KEYWORDS)
    )

    private val _uiState = MutableStateFlow(CustomBlockingUiState(activeTab = activeTab.value))
    val uiState: StateFlow<CustomBlockingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CustomBlockingEvent>()
    val events: SharedFlow<CustomBlockingEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                activeTab,
                observeBlockedKeywordsUseCase(),
                observeBlockedNumbersUseCase()
            ) { tab, keywords, numbers ->
                CustomBlockingUiState(
                    activeTab = tab,
                    keywords = keywords,
                    numbers = numbers
                )
            }.collect { _uiState.value = it }
        }
    }

    fun selectTab(tab: CustomBlockingTab) {
        activeTab.value = tab
    }

    fun addKeyword(keyword: String) {
        viewModelScope.launch {
            if (addBlockedKeywordUseCase(keyword) is SmsResult.Error) {
                _events.emit(CustomBlockingEvent.ActionFailed)
            }
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            if (removeBlockedKeywordUseCase(keyword) is SmsResult.Error) {
                _events.emit(CustomBlockingEvent.ActionFailed)
            }
        }
    }

    fun blockNumbers(entries: List<Pair<String, String?>>) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            var anyError = false
            for ((number, name) in entries) {
                if (number.isBlank()) continue
                val result = blockNumberUseCase(
                    address = number,
                    contactName = name?.takeIf { it.isNotBlank() && it != number }
                )
                if (result is SmsResult.Error) {
                    anyError = true
                }
            }
            if (anyError) {
                _events.emit(CustomBlockingEvent.ActionFailed)
            }
        }
    }

    fun unblockNumber(address: String) {
        viewModelScope.launch {
            if (unblockNumberUseCase(address) is SmsResult.Error) {
                _events.emit(CustomBlockingEvent.ActionFailed)
            }
        }
    }
}
