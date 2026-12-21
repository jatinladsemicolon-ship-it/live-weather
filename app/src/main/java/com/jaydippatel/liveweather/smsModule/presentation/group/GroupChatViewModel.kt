package com.jaydippatel.liveweather.smsModule.presentation.group

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveGroupsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendGroupMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class GroupChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeGroupsUseCase: ObserveGroupsUseCase,
    observeMessagesUseCase: ObserveMessagesUseCase,
    private val sendGroupMessageUseCase: SendGroupMessageUseCase
) : ViewModel() {

    val groupId: String = savedStateHandle.get<String>(GroupChatActivity.EXTRA_GROUP_ID).orEmpty()
    private val conversationId: String = "group_$groupId"
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())

    private val _uiState = MutableStateFlow(
        GroupChatUiState(title = savedStateHandle.get<String>(GroupChatActivity.EXTRA_TITLE).orEmpty())
    )
    val uiState: StateFlow<GroupChatUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GroupChatEvent>()
    val events: SharedFlow<GroupChatEvent> = _events.asSharedFlow()

    private var sawGroup = false

    init {
        if (groupId.isNotBlank()) {
            viewModelScope.launch {
                combine(
                    observeGroupsUseCase(),
                    observeMessagesUseCase(conversationId)
                ) { groups, messages ->
                    val group = groups.firstOrNull { it.id == groupId }
                    Triple(groups.isNotEmpty(), group, messages.sortedBy { it.createdAtMillis })
                }.collect { (hasGroups, group, messages) ->
                    if (group == null) {
                        if (sawGroup || hasGroups) {
                            _events.emit(GroupChatEvent.GroupClosed)
                        }
                    } else {
                        sawGroup = true
                        _uiState.update { state ->
                            state.copy(
                                title = group.name,
                                messages = messages.map(::toUi)
                            )
                        }
                    }
                }
            }
        }
    }

    fun send(body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || groupId.isBlank() || _uiState.value.isSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true) }
            val event = when (sendGroupMessageUseCase(groupId, trimmed)) {
                is SmsResult.Success -> GroupChatEvent.MessageSent
                is SmsResult.Error -> GroupChatEvent.SendFailed
            }
            _uiState.update { it.copy(isSending = false) }
            _events.emit(event)
        }
    }

    private fun toUi(message: Message) = GroupChatMessageUi(
        id = message.id,
        body = message.body,
        time = timeFormat.format(Date(message.createdAtMillis)).uppercase(Locale.getDefault()),
        isIncoming = message.isIncoming
    )
}
