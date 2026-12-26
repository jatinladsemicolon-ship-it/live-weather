package com.jaydippatel.liveweather.contactModule.presentation.dialer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.domain.usecase.BlockCallNumberUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DeleteCallLogUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetCallLogsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveInCallUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DialerViewModel @Inject constructor(
    private val getCallLogsUseCase: GetCallLogsUseCase,
    private val deleteCallLogUseCase: DeleteCallLogUseCase,
    private val blockCallNumberUseCase: BlockCallNumberUseCase,
    observeInCallUseCase: ObserveInCallUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val activeCalls: StateFlow<List<InCallSnapshot>> = observeInCallUseCase()

    private val _uiState = MutableStateFlow<DialerUiState>(DialerUiState.Loading)
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DialerEvent>()
    val events: SharedFlow<DialerEvent> = _events.asSharedFlow()

    private var rawLogs: List<CallLogEntry> = emptyList()
    private val selectedIds = linkedSetOf<Long>()
    private var loadJob: Job? = null

    private val filter: DialerCallFilter
        get() = savedStateHandle.get<String>(KEY_FILTER)
            ?.let { runCatching { DialerCallFilter.valueOf(it) }.getOrNull() }
            ?: DialerCallFilter.ALL

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (_uiState.value !is DialerUiState.Ready) {
                _uiState.value = DialerUiState.Loading
            }
            when (val result = getCallLogsUseCase()) {
                is ContactResult.Success -> {
                    rawLogs = result.data
                    publish()
                }

                is ContactResult.Error -> {
                    if (result.error is ContactError.PermissionDenied) {
                        _uiState.value = DialerUiState.PermissionDenied(openSettings = false)
                    } else if (_uiState.value !is DialerUiState.Ready) {
                        rawLogs = emptyList()
                        publish()
                    }
                }
            }
        }
    }

    fun onFilterSelected(selected: DialerCallFilter) {
        savedStateHandle[KEY_FILTER] = selected.name
        if (rawLogs.isEmpty() && _uiState.value !is DialerUiState.Ready) return
        publish()
    }

    fun onPermissionDenied(openSettings: Boolean) {
        _uiState.value = DialerUiState.PermissionDenied(openSettings = openSettings)
    }

    fun onPlaceCall(number: String) {
        if (number.isBlank()) return
        viewModelScope.launch {
            _events.emit(DialerEvent.PlaceCall(number))
        }
    }

    fun startSelection(ids: List<Long>) {
        if (ids.isEmpty()) return
        if (selectedIds.isEmpty()) selectedIds.addAll(ids) else toggleSelection(ids)
        publish()
    }

    fun toggleSelection(ids: List<Long>) {
        if (ids.isEmpty()) return
        if (ids.all { it in selectedIds }) {
            selectedIds.removeAll(ids.toSet())
        } else {
            selectedIds.addAll(ids)
        }
        publish()
    }

    fun clearSelection() {
        if (selectedIds.isEmpty()) return
        selectedIds.clear()
        publish()
    }

    fun toggleSelectAll() {
        val visible = visibleCallIds()
        if (visible.isNotEmpty() && visible.all { it in selectedIds }) {
            selectedIds.clear()
        } else {
            selectedIds.addAll(visible)
        }
        publish()
    }

    fun deleteSelected() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { deleteCallLogUseCase(it) }
            selectedIds.clear()
            load()
        }
    }

    fun blockSelected() {
        val numbers = rawLogs.filter { it.id in selectedIds }
            .map { it.number to it.name }
            .distinctBy { it.first }
        if (numbers.isEmpty()) return
        viewModelScope.launch {
            numbers.forEach { (number, name) ->
                blockCallNumberUseCase(number, name)
            }
            selectedIds.clear()
            publish()
        }
    }

    fun isSelecting(): Boolean = selectedIds.isNotEmpty()

    private fun visibleCallIds(): List<Long> =
        RecentCallMapper.map(rawLogs, filter)
            .filterIsInstance<RecentListItem.Call>()
            .flatMap { it.groupedIds }

    private fun publish() {
        selectedIds.retainAll(rawLogs.map { it.id }.toSet())
        _uiState.value = DialerUiState.Ready(
            filter = filter,
            items = RecentCallMapper.map(rawLogs, filter),
            selectedIds = selectedIds.toSet()
        )
    }

    private companion object {
        const val KEY_FILTER = "dialer_call_filter"
    }
}
