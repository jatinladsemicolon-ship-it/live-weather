package com.jaydippatel.liveweather.presentation.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetCallLogsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveFavoriteContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.PlaceCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SyncContactsUseCase
import com.jaydippatel.liveweather.contactModule.presentation.dialer.DialerCallFilter
import com.jaydippatel.liveweather.contactModule.presentation.dialer.RecentCallMapper
import com.jaydippatel.liveweather.contactModule.presentation.dialer.RecentListItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DialerTabUiState(
    val hasCallLogPermission: Boolean = false,
    val callLogOpenSettings: Boolean = false,
    val recentCalls: List<RecentListItem.Call> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val contactsOpenSettings: Boolean = false,
    val favoriteItems: List<DialerFavoriteItem> = listOf(DialerFavoriteItem.AddButton)
)

sealed interface DialerTabEvent {
    data object CallUnavailable : DialerTabEvent
}

@HiltViewModel
class DialerTabViewModel @Inject constructor(
    private val getCallLogsUseCase: GetCallLogsUseCase,
    private val observeFavoriteContactsUseCase: ObserveFavoriteContactsUseCase,
    private val syncContactsUseCase: SyncContactsUseCase,
    private val placeCallUseCase: PlaceCallUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(DialerTabUiState())
    val uiState: StateFlow<DialerTabUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DialerTabEvent>()
    val events: SharedFlow<DialerTabEvent> = _events.asSharedFlow()

    private var favoritesJob: Job? = null

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun loadRecentCalls() {
        _uiState.update { it.copy(hasCallLogPermission = true, callLogOpenSettings = false) }
        viewModelScope.launch {
            when (val result = getCallLogsUseCase(limit = 20)) {
                is ContactResult.Success -> {
                    val calls = RecentCallMapper.map(result.data, DialerCallFilter.ALL)
                        .filterIsInstance<RecentListItem.Call>()
                        .take(MAX_RECENT_CALLS)
                    _uiState.update { it.copy(recentCalls = calls) }
                }
                is ContactResult.Error -> Unit
            }
        }
    }

    fun onCallLogPermissionDenied(openSettings: Boolean) {
        _uiState.update {
            it.copy(
                hasCallLogPermission = false,
                callLogOpenSettings = openSettings,
                recentCalls = emptyList()
            )
        }
    }

    fun loadFavorites() {
        _uiState.update { it.copy(hasContactsPermission = true, contactsOpenSettings = false) }
        if (favoritesJob == null) {
            favoritesJob = viewModelScope.launch {
                observeFavoriteContactsUseCase().collect { contacts ->
                    val mapped = contacts.take(MAX_FAVORITES).map { contact ->
                        val seed = contact.name.ifBlank { contact.phoneNumber }
                        val colorRes = avatarColors[abs(seed.hashCode()) % avatarColors.size]
                        DialerFavoriteItem.Person(contact = contact, colorRes = colorRes)
                    } + DialerFavoriteItem.AddButton
                    _uiState.update { it.copy(favoriteItems = mapped) }
                }
            }
        }
        viewModelScope.launch {
            syncContactsUseCase()
        }
    }

    fun onContactsPermissionDenied(openSettings: Boolean) {
        _uiState.update {
            it.copy(
                hasContactsPermission = false,
                contactsOpenSettings = openSettings
            )
        }
    }

    fun placeCall(number: String) {
        if (number.isBlank()) return
        viewModelScope.launch {
            when (placeCallUseCase(number)) {
                is ContactResult.Error -> _events.emit(DialerTabEvent.CallUnavailable)
                is ContactResult.Success -> Unit
            }
        }
    }

    private companion object {
        const val MAX_RECENT_CALLS = 3
        const val MAX_FAVORITES = 4
    }
}
