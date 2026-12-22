package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetConversationPrivateUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class PrivateConversationsViewModel @Inject constructor(
    observePrivateConversationsUseCase: ObservePrivateConversationsUseCase,
    observePrivateVaultStatusUseCase: ObservePrivateVaultStatusUseCase,
    private val setConversationPrivateUseCase: SetConversationPrivateUseCase,
    private val trashConversationUseCase: TrashConversationUseCase,
    private val timeProvider: TimeProvider,
    private val mapper: SmsConversationMapper
) : ViewModel() {

    val isVaultPinSet: StateFlow<Boolean?> = observePrivateVaultStatusUseCase()
        .map { it.isPinSet }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    private val _uiState = MutableStateFlow<PrivateConversationsUiState>(PrivateConversationsUiState.Loading)
    val uiState: StateFlow<PrivateConversationsUiState> = _uiState.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            combine(
                observePrivateConversationsUseCase(),
                _selectedIds
            ) { conversations, selectedIds ->
                val now = timeProvider.nowMillis()
                val validIds = conversations.mapTo(mutableSetOf()) { it.id }
                val activeSelected = selectedIds.intersect(validIds)
                val mapped = conversations.map { conversation ->
                    mapper.map(conversation, now)
                }
                mapped to activeSelected
            }.collect { (items, activeSelected) ->
                _uiState.value = if (items.isEmpty()) {
                    PrivateConversationsUiState.Empty
                } else {
                    PrivateConversationsUiState.Content(
                        conversations = items,
                        selectedIds = activeSelected
                    )
                }
            }
        }
    }

    fun enterSelectionMode(conversationId: String) {
        _selectedIds.update { it + conversationId }
    }

    fun toggleSelection(conversationId: String) {
        _selectedIds.update { current ->
            if (conversationId in current) current - conversationId else current + conversationId
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun removeSelectedFromPrivate() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { setConversationPrivateUseCase(it, isPrivate = false) }
            clearSelection()
        }
    }

    fun deleteSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { trashConversationUseCase(it) }
            clearSelection()
        }
    }
}
