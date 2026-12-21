package com.jaydippatel.liveweather.smsModule.presentation.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.ArchiveConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveArchivedConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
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
class ArchiveViewModel @Inject constructor(
    observeArchivedConversationsUseCase: ObserveArchivedConversationsUseCase,
    private val archiveConversationUseCase: ArchiveConversationUseCase,
    private val trashConversationUseCase: TrashConversationUseCase,
    private val timeProvider: TimeProvider,
    private val mapper: SmsConversationMapper
) : ViewModel() {

    private val _uiState = MutableStateFlow<ArchiveUiState>(ArchiveUiState.Loading)
    val uiState: StateFlow<ArchiveUiState> = _uiState.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            combine(
                observeArchivedConversationsUseCase(),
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
                    ArchiveUiState.Empty
                } else {
                    ArchiveUiState.Content(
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

    fun unarchiveSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { archiveConversationUseCase(it, archived = false) }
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
