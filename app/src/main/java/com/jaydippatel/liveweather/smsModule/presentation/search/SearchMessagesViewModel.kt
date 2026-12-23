package com.jaydippatel.liveweather.smsModule.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ResolveParticipantUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SearchMessagesUseCase
import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchMessagesViewModel @Inject constructor(
    private val searchMessagesUseCase: SearchMessagesUseCase,
    private val resolveParticipantUseCase: ResolveParticipantUseCase,
    private val observePrivateVaultStatusUseCase: ObservePrivateVaultStatusUseCase,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val _uiState = MutableStateFlow<SearchMessagesUiState>(SearchMessagesUiState.Prompt)
    val uiState: StateFlow<SearchMessagesUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SearchMessagesEvent>()
    val events: SharedFlow<SearchMessagesEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            query
                .map { it.trim() }
                .debounce(QUERY_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { text ->
                    if (text.isEmpty()) {
                        _uiState.value = SearchMessagesUiState.Prompt
                        return@collectLatest
                    }
                    _uiState.value = SearchMessagesUiState.Loading
                    _uiState.value = when (val result = searchMessagesUseCase(text)) {
                        is SmsResult.Success -> {
                            if (result.data.isEmpty()) {
                                SearchMessagesUiState.Empty
                            } else {
                                SearchMessagesUiState.Content(
                                    messages = result.data.map { mapMessage(it) },
                                    query = text
                                )
                            }
                        }
                        is SmsResult.Error -> SearchMessagesUiState.Error
                    }
                }
        }
    }

    fun onQueryChanged(value: String) {
        query.value = value
    }

    fun onPrivateVaultClicked() {
        viewModelScope.launch {
            val isPinSet = observePrivateVaultStatusUseCase().firstOrNull()?.isPinSet ?: false
            _events.emit(SearchMessagesEvent.OpenPrivateVault(isPinSet))
        }
    }

    private suspend fun mapMessage(message: Message) =
        SmsListedMessageMapper.map(
            message = message,
            participant = resolveParticipantUseCase(messageAddress(message)),
            nowMillis = timeProvider.nowMillis()
        )

    private fun messageAddress(message: Message): String =
        if (message.isIncoming) message.senderId else message.recipientAddress

    private companion object {
        const val QUERY_DEBOUNCE_MS = 300L
    }
}
