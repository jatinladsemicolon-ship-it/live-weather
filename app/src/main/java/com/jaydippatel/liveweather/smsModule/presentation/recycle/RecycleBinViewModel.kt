package com.jaydippatel.liveweather.smsModule.presentation.recycle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveTrashedConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RestoreConversationUseCase
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RecycleBinViewModel @Inject constructor(
    observeTrashedConversationsUseCase: ObserveTrashedConversationsUseCase,
    private val restoreConversationUseCase: RestoreConversationUseCase,
    private val deleteConversationUseCase: DeleteConversationUseCase,
    private val timeProvider: TimeProvider,
    private val mapper: SmsConversationMapper
) : ViewModel() {

    private val _uiState = MutableStateFlow<RecycleBinUiState>(RecycleBinUiState.Loading)
    val uiState: StateFlow<RecycleBinUiState> = _uiState.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            combine(
                observeTrashedConversationsUseCase(),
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
                    RecycleBinUiState.Empty
                } else {
                    RecycleBinUiState.Content(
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

    fun restoreSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { restoreConversationUseCase(it) }
            clearSelection()
        }
    }

    fun deleteSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { deleteConversationUseCase(it) }
            clearSelection()
        }
    }
}
