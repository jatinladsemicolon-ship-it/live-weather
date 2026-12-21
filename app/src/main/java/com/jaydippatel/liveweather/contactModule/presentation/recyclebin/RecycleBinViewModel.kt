package com.jaydippatel.liveweather.contactModule.presentation.recyclebin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.RecycledContact
import com.jaydippatel.liveweather.contactModule.domain.usecase.ClearRecycleBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveDialerSettingsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveRecycledContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.PurgeExpiredBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.RestoreContactFromBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.UpdateDialerSettingsUseCase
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
class RecycleBinViewModel @Inject constructor(
    observeRecycledContactsUseCase: ObserveRecycledContactsUseCase,
    observeDialerSettingsUseCase: ObserveDialerSettingsUseCase,
    private val restoreContactFromBinUseCase: RestoreContactFromBinUseCase,
    private val clearRecycleBinUseCase: ClearRecycleBinUseCase,
    private val purgeExpiredBinUseCase: PurgeExpiredBinUseCase,
    private val updateDialerSettingsUseCase: UpdateDialerSettingsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecycleBinUiState())
    val uiState: StateFlow<RecycleBinUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<RecycleBinEvent>()
    val events: SharedFlow<RecycleBinEvent> = _events.asSharedFlow()

    private var purgedForCurrentSetting = false

    init {
        viewModelScope.launch {
            combine(
                observeRecycledContactsUseCase(),
                observeDialerSettingsUseCase()
            ) { contacts, settings ->
                settings.autoDeleteRecycleBin to contacts
            }.collect { (autoDelete, contacts) ->
                if (autoDelete && !purgedForCurrentSetting) {
                    purgedForCurrentSetting = true
                    purgeExpiredBinUseCase(RecycleBinMapper.expiredCutoff(System.currentTimeMillis()))
                }
                if (!autoDelete) {
                    purgedForCurrentSetting = false
                }
                publish(autoDelete, contacts)
            }
        }
    }

    fun onAutoDeleteChanged(enabled: Boolean) {
        viewModelScope.launch {
            updateDialerSettingsUseCase.setAutoDeleteRecycleBin(enabled)
            if (enabled) {
                purgeExpiredBinUseCase(RecycleBinMapper.expiredCutoff(System.currentTimeMillis()))
            }
        }
    }

    fun restore(id: String) {
        viewModelScope.launch {
            when (val result = restoreContactFromBinUseCase(id)) {
                is ContactResult.Success -> _events.emit(RecycleBinEvent.ShowMessage(result.data.name))
                is ContactResult.Error -> _events.emit(RecycleBinEvent.ShowMessage(""))
            }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            clearRecycleBinUseCase()
        }
    }

    private fun publish(autoDelete: Boolean, contacts: List<RecycledContact>) {
        _uiState.value = RecycleBinUiState(
            autoDeleteEnabled = autoDelete,
            rows = RecycleBinMapper.map(contacts, autoDelete, System.currentTimeMillis())
        )
    }
}
