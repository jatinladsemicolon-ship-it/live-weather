package com.jaydippatel.liveweather.contactModule.presentation.dialer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.SpeedDialEntry
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetCallLogsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveSpeedDialsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.PlaceCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SearchContactsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class KeypadViewModel @Inject constructor(
    private val placeCallUseCase: PlaceCallUseCase,
    private val searchContactsUseCase: SearchContactsUseCase,
    private val getCallLogsUseCase: GetCallLogsUseCase,
    observeSpeedDialsUseCase: ObserveSpeedDialsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(KeypadUiState())
    val uiState: StateFlow<KeypadUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<KeypadEvent>()
    val events: SharedFlow<KeypadEvent> = _events.asSharedFlow()

    private var speedDials: List<SpeedDialEntry> = emptyList()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            observeSpeedDialsUseCase().collect { entries ->
                speedDials = entries
            }
        }
    }

    fun onDigit(digit: String) {
        if (digit.length != 1) return
        val next = _uiState.value.number + digit
        _uiState.update { it.copy(number = next) }
        refreshMatches(next)
    }

    fun onBackspace() {
        val current = _uiState.value.number
        if (current.isEmpty()) return
        val next = current.dropLast(1)
        _uiState.update { it.copy(number = next) }
        refreshMatches(next)
    }

    fun onClear() {
        searchJob?.cancel()
        _uiState.update { KeypadUiState() }
    }

    fun onCall() {
        placeCall(_uiState.value.number)
    }

    fun placeCall(number: String) {
        if (number.isBlank()) return
        viewModelScope.launch {
            when (placeCallUseCase(number)) {
                is ContactResult.Error -> _events.emit(KeypadEvent.PlaceFailed)
                is ContactResult.Success -> Unit
            }
        }
    }

    fun onSpeedDial(key: Int) {
        val number = speedDials.firstOrNull { it.key == key }?.number ?: return
        placeCall(number)
    }

    private fun refreshMatches(query: String) {
        searchJob?.cancel()
        val digits = query.filter { it.isDigit() }
        if (digits.isEmpty()) {
            _uiState.update { it.copy(matches = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            val items = LinkedHashMap<String, KeypadMatchItem>()

            val contacts = (searchContactsUseCase(digits) as? ContactResult.Success)?.data.orEmpty()
            contacts.forEach { contact ->
                val number = contact.phoneNumber
                val normalized = number.filter { it.isDigit() }
                if (normalized.contains(digits) && !items.containsKey(normalized)) {
                    items[normalized] = KeypadMatchItem(
                        id = "contact_${contact.id}_$normalized",
                        title = contact.name.ifBlank { number },
                        number = number,
                        photoUri = contact.photoUri,
                        isSaved = true
                    )
                }
            }

            val logs = (getCallLogsUseCase(limit = 100) as? ContactResult.Success)?.data.orEmpty()
            logs.forEach { log ->
                val normalized = log.number.filter { it.isDigit() }
                if (normalized.contains(digits) && !items.containsKey(normalized)) {
                    val hasName = !log.name.isNullOrBlank()
                    items[normalized] = KeypadMatchItem(
                        id = "log_${log.id}_$normalized",
                        title = log.name?.takeIf { it.isNotBlank() } ?: log.number,
                        number = log.number,
                        photoUri = log.photoUri,
                        isSaved = hasName
                    )
                }
            }

            _uiState.update { it.copy(matches = items.values.toList()) }
        }
    }
}
