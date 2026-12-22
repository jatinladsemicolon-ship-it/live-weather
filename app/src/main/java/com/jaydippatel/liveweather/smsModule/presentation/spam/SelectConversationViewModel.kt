package com.jaydippatel.liveweather.smsModule.presentation.spam

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveConversationsUseCase
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationMapper
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SelectConversationUiState(
    val conversations: List<SmsConversationUiModel> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val isEmpty: Boolean = false
)

@HiltViewModel
class SelectConversationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeConversationsUseCase: ObserveConversationsUseCase,
    private val timeProvider: TimeProvider,
    private val mapper: SmsConversationMapper
) : ViewModel() {

    private val existingBlockedDigits: Set<String> =
        savedStateHandle.get<ArrayList<String>>(SelectConversationActivity.EXTRA_EXISTING_NUMBERS)
            .orEmpty()
            .map { it.filter { ch -> ch.isDigit() } }
            .filter { it.isNotEmpty() }
            .toSet()

    private val _uiState = MutableStateFlow(SelectConversationUiState())
    val uiState: StateFlow<SelectConversationUiState> = _uiState.asStateFlow()

    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val useColoredAvatar = MutableStateFlow(true)

    init {
        viewModelScope.launch {
            combine(
                observeConversationsUseCase(),
                selectedIds,
                useColoredAvatar
            ) { conversations, selected, colored ->
                val now = timeProvider.nowMillis()
                val items = conversations
                    .filterNot { it.id.startsWith(GROUP_CONVERSATION_PREFIX) }
                    .map { mapper.map(it, now).copy(useColoredAvatar = colored) }
                    .filterNot { item ->
                        val digits = item.recipientAddress.filter { ch -> ch.isDigit() }
                        digits.isNotEmpty() && digits in existingBlockedDigits
                    }
                val validSelected = selected.intersect(items.map { it.id }.toSet())
                SelectConversationUiState(
                    conversations = items,
                    selectedIds = validSelected,
                    isEmpty = items.isEmpty()
                )
            }.collect { _uiState.value = it }
        }
    }

    fun setUseColoredAvatar(enabled: Boolean) {
        useColoredAvatar.value = enabled
    }

    fun toggleSelection(id: String) {
        selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectedEntries(): Pair<ArrayList<String>, ArrayList<String>> {
        val state = _uiState.value
        val selectedItems = state.conversations.filter { it.id in state.selectedIds }
        val numbers = ArrayList(selectedItems.map { it.recipientAddress })
        val names = ArrayList(selectedItems.map { it.title })
        return numbers to names
    }

    private companion object {
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
