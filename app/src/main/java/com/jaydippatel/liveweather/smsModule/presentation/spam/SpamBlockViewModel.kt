package com.jaydippatel.liveweather.smsModule.presentation.spam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedKeywordsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedNumbersUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class SpamBlockViewModel @Inject constructor(
    observeBlockedKeywordsUseCase: ObserveBlockedKeywordsUseCase,
    observeBlockedNumbersUseCase: ObserveBlockedNumbersUseCase,
    observeBlockedConversationsUseCase: ObserveBlockedConversationsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpamBlockUiState())
    val uiState: StateFlow<SpamBlockUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                observeBlockedKeywordsUseCase(),
                observeBlockedNumbersUseCase(),
                observeBlockedConversationsUseCase()
            ) { keywords, numbers, conversations ->
                SpamBlockUiState(
                    keywordCount = keywords.size,
                    blockedNumberCount = numbers.size,
                    blockedConversationCount = conversations.size
                )
            }.collect { _uiState.value = it }
        }
    }
}
