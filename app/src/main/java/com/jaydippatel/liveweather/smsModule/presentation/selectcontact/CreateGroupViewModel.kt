package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroup
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.domain.usecase.CreateGroupUseCase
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
class CreateGroupViewModel @Inject constructor(
    private val createGroupUseCase: CreateGroupUseCase
) : ViewModel() {

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _events = MutableSharedFlow<CreateGroupEvent>()
    val events: SharedFlow<CreateGroupEvent> = _events.asSharedFlow()

    fun create(name: String, members: List<SmsGroupMember>) {
        if (_saving.value) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            emit(CreateGroupEvent.NameRequired)
            return
        }
        if (members.isEmpty()) return
        viewModelScope.launch {
            _saving.value = true
            when (val result = createGroupUseCase(trimmed, members)) {
                is SmsResult.Success -> emit(CreateGroupEvent.Created(result.data))
                is SmsResult.Error -> emit(CreateGroupEvent.Failed)
            }
            _saving.value = false
        }
    }

    private fun emit(event: CreateGroupEvent) {
        viewModelScope.launch { _events.emit(event) }
    }
}

sealed interface CreateGroupEvent {
    data object NameRequired : CreateGroupEvent
    data class Created(val group: SmsGroup) : CreateGroupEvent
    data object Failed : CreateGroupEvent
}
