package com.jaydippatel.liveweather.smsModule.presentation.spam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedNumbersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UnblockNumberUseCase
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationMapper
import dagger.hilt.android.lifecycle.HiltViewModel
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
class BlockedConversationsViewModel @Inject constructor(
    observeBlockedConversationsUseCase: ObserveBlockedConversationsUseCase,
    observeBlockedNumbersUseCase: ObserveBlockedNumbersUseCase,
    private val blockNumberUseCase: BlockNumberUseCase,
    private val unblockNumberUseCase: UnblockNumberUseCase,
    private val trashConversationUseCase: TrashConversationUseCase,
    private val timeProvider: TimeProvider,
    private val mapper: SmsConversationMapper
) : ViewModel() {

    private val _uiState = MutableStateFlow<BlockedConversationsUiState>(BlockedConversationsUiState.Loading)
    val uiState: StateFlow<BlockedConversationsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<BlockedConversationsEvent>()
    val events: SharedFlow<BlockedConversationsEvent> = _events.asSharedFlow()

    private val isSelectionMode = MutableStateFlow(false)
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val useColoredAvatar = MutableStateFlow(true)
    private val _blockedNumbers = MutableStateFlow<List<String>>(emptyList())
    val blockedNumbers: StateFlow<List<String>> = _blockedNumbers.asStateFlow()

    init {
        viewModelScope.launch {
            observeBlockedNumbersUseCase().collect { list ->
                _blockedNumbers.value = list.map { it.displayNumber }
            }
        }
        viewModelScope.launch {
            combine(
                observeBlockedConversationsUseCase(),
                isSelectionMode,
                selectedIds,
                useColoredAvatar
            ) { conversations, selecting, selected, colored ->
                if (conversations.isEmpty()) {
                    BlockedConversationsUiState.Empty
                } else {
                    val now = timeProvider.nowMillis()
                    val validSelected = selected.intersect(conversations.map { it.id }.toSet())
                    val mapped = conversations.map {
                        mapper.map(it, now).copy(useColoredAvatar = colored)
                    }
                    BlockedConversationsUiState.Content(
                        conversations = mapped,
                        isSelectionMode = selecting && validSelected.isNotEmpty(),
                        selectedIds = validSelected
                    )
                }
            }.collect { _uiState.value = it }
        }
    }

    fun setUseColoredAvatar(enabled: Boolean) {
        useColoredAvatar.value = enabled
    }

    fun enterSelectionMode(initialId: String) {
        isSelectionMode.value = true
        selectedIds.value = setOf(initialId)
    }

    fun toggleSelection(id: String) {
        selectedIds.update { current ->
            val next = if (id in current) current - id else current + id
            if (next.isEmpty()) {
                isSelectionMode.value = false
            }
            next
        }
    }

    fun clearSelection() {
        isSelectionMode.value = false
        selectedIds.value = emptySet()
    }

    fun blockNumbers(entries: List<Pair<String, String?>>) {
        if (entries.isEmpty()) return
        viewModelScope.launch {
            var anyError = false
            for ((number, name) in entries) {
                if (number.isBlank()) continue
                val result = blockNumberUseCase(
                    address = number,
                    contactName = name?.takeIf { it.isNotBlank() && it != number }
                )
                if (result is SmsResult.Error) {
                    anyError = true
                }
            }
            if (anyError) {
                _events.emit(BlockedConversationsEvent.ActionFailed)
            }
        }
    }

    fun unblockSelected() {
        val current = _uiState.value as? BlockedConversationsUiState.Content ?: return
        val targets = current.conversations.filter { it.id in current.selectedIds }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            var anyError = false
            for (item in targets) {
                val result = unblockNumberUseCase(item.recipientAddress)
                if (result is SmsResult.Error) {
                    anyError = true
                }
            }
            clearSelection()
            if (anyError) {
                _events.emit(BlockedConversationsEvent.ActionFailed)
            }
        }
    }

    fun deleteSelected() {
        val current = _uiState.value as? BlockedConversationsUiState.Content ?: return
        val targets = current.selectedIds.toList()
        if (targets.isEmpty()) return
        viewModelScope.launch {
            var anyError = false
            for (id in targets) {
                if (trashConversationUseCase(id) is SmsResult.Error) {
                    anyError = true
                }
            }
            clearSelection()
            if (anyError) {
                _events.emit(BlockedConversationsEvent.ActionFailed)
            }
        }
    }
}
