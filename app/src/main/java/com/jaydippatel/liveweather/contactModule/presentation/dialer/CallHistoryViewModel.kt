package com.jaydippatel.liveweather.contactModule.presentation.dialer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.usecase.DeleteCallLogUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetContactCallHistoryUseCase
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
class CallHistoryViewModel @Inject constructor(
    private val getContactCallHistoryUseCase: GetContactCallHistoryUseCase,
    private val deleteCallLogUseCase: DeleteCallLogUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val number: String = savedStateHandle.get<String>(CallHistoryActivity.EXTRA_NUMBER).orEmpty()
    val title: String = savedStateHandle.get<String>(CallHistoryActivity.EXTRA_TITLE).orEmpty()
    val photoUri: String? = savedStateHandle.get<String>(CallHistoryActivity.EXTRA_PHOTO)

    private val _uiState = MutableStateFlow<CallHistoryUiState>(CallHistoryUiState.Loading)
    val uiState: StateFlow<CallHistoryUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CallHistoryEvent>()
    val events: SharedFlow<CallHistoryEvent> = _events.asSharedFlow()

    private var rawLogs: List<CallLogEntry> = emptyList()

    fun load() {
        viewModelScope.launch {
            if (_uiState.value !is CallHistoryUiState.Ready) {
                _uiState.value = CallHistoryUiState.Loading
            }
            when (val result = getContactCallHistoryUseCase(number)) {
                is ContactResult.Success -> {
                    rawLogs = result.data
                    publish()
                }
                is ContactResult.Error -> {
                    rawLogs = emptyList()
                    _uiState.value = CallHistoryUiState.Empty
                }
            }
        }
    }

    fun deleteHistory() {
        val ids = rawLogs.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            for (id in ids) {
                val result = deleteCallLogUseCase(id)
                if (result is ContactResult.Error) {
                    _events.emit(CallHistoryEvent.ShowMessage(R.string.contact_history_delete_failed))
                    load()
                    return@launch
                }
            }
            rawLogs = emptyList()
            publish()
        }
    }

    private fun publish() {
        _uiState.value = if (rawLogs.isEmpty()) {
            CallHistoryUiState.Empty
        } else {
            CallHistoryUiState.Ready(CallHistoryMapper.map(rawLogs))
        }
    }
}
