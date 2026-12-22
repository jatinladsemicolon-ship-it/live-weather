package com.jaydippatel.liveweather.smsModule.presentation.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.ArchiveConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationReadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationUnreadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MuteConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveSmsSettingsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.PinConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetConversationPrivateUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SmsInboxViewModel @Inject constructor(
    private val observeConversationsUseCase: ObserveConversationsUseCase,
    private val syncMessagesUseCase: SyncMessagesUseCase,
    private val pinConversationUseCase: PinConversationUseCase,
    private val muteConversationUseCase: MuteConversationUseCase,
    private val archiveConversationUseCase: ArchiveConversationUseCase,
    private val trashConversationUseCase: TrashConversationUseCase,
    private val blockNumberUseCase: BlockNumberUseCase,
    private val markConversationReadUseCase: MarkConversationReadUseCase,
    private val markConversationUnreadUseCase: MarkConversationUnreadUseCase,
    private val observePrivateVaultStatusUseCase: ObservePrivateVaultStatusUseCase,
    private val observeSmsSettingsUseCase: ObserveSmsSettingsUseCase,
    private val setConversationPrivateUseCase: SetConversationPrivateUseCase,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
    private val timeProvider: TimeProvider,
    private val mapper: SmsConversationMapper
) : ViewModel() {

    private val _uiState = MutableStateFlow<SmsInboxUiState>(SmsInboxUiState.Loading)
    val uiState: StateFlow<SmsInboxUiState> = _uiState.asStateFlow()

    private val _isSelectionMode = MutableStateFlow(false)
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _useColoredAvatar = MutableStateFlow(true)
    private val _isSyncing = MutableStateFlow(false)

    private val _quickOtpEnabled = MutableStateFlow(true)
    val quickOtpEnabled: StateFlow<Boolean> = _quickOtpEnabled.asStateFlow()

    private val _events = MutableSharedFlow<SmsInboxEvent>()
    val events: SharedFlow<SmsInboxEvent> = _events.asSharedFlow()

    private var observeJob: Job? = null
    private var hasSyncedOnce = false

    init {
        viewModelScope.launch {
            observeSmsSettingsUseCase().collect { settings ->
                _quickOtpEnabled.value = settings.quickOtpEnabled
            }
        }
    }

    fun onResumeCheck(hasRequiredPermissions: Boolean) {
        if (!defaultSmsRoleHelper.isDefaultSmsApp()) {
            emitEvent(SmsInboxEvent.NavigateToDefaultRole)
            return
        }
        if (!hasRequiredPermissions) {
            _uiState.value = SmsInboxUiState.PermissionRequired
            return
        }

        startObservingConversations()
        if (!hasSyncedOnce) {
            hasSyncedOnce = true
            syncMessages()
        }
    }

    fun onPermissionsResult(granted: Boolean) {
        if (granted) {
            startObservingConversations()
            syncMessages()
        } else {
            _uiState.value = SmsInboxUiState.PermissionRequired
        }
    }

    fun onRetrySync() {
        syncMessages()
    }

    fun togglePin(item: SmsConversationUiModel) {
        viewModelScope.launch {
            pinConversationUseCase(item.id, !item.isPinned)
        }
    }

    fun toggleMute(item: SmsConversationUiModel) {
        viewModelScope.launch {
            muteConversationUseCase(item.id, !item.isMuted)
        }
    }

    fun toggleRead(item: SmsConversationUiModel) {
        viewModelScope.launch {
            if (item.isUnread) {
                markConversationReadUseCase(item.id)
            } else {
                markConversationUnreadUseCase(item.id)
            }
        }
    }

    fun archiveConversation(item: SmsConversationUiModel) {
        viewModelScope.launch {
            archiveConversationUseCase(item.id, archived = true)
        }
    }

    fun trashConversation(item: SmsConversationUiModel) {
        viewModelScope.launch {
            trashConversationUseCase(item.id)
        }
    }

    fun moveToPrivate(item: SmsConversationUiModel) {
        viewModelScope.launch {
            setConversationPrivateUseCase(item.id, isPrivate = true)
        }
    }

    fun moveSelectedToPrivate() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { setConversationPrivateUseCase(it, isPrivate = true) }
            clearSelection()
        }
    }

    fun onPrivateVaultClicked() {
        viewModelScope.launch {
            val isPinSet = observePrivateVaultStatusUseCase().firstOrNull()?.isPinSet ?: false
            emitEvent(SmsInboxEvent.OpenPrivateVault(isPinSet))
        }
    }

    fun enterSelectionMode(conversationId: String? = null) {
        _isSelectionMode.value = true
        if (conversationId != null) {
            _selectedIds.update { it + conversationId }
        }
    }

    fun toggleSelection(conversationId: String) {
        val updated = if (conversationId in _selectedIds.value) {
            _selectedIds.value - conversationId
        } else {
            _selectedIds.value + conversationId
        }
        _selectedIds.value = updated
        if (updated.isEmpty()) {
            _isSelectionMode.value = false
        }
    }

    fun selectAll() {
        val state = _uiState.value as? SmsInboxUiState.Content ?: return
        val allIds = state.conversations.map { it.id }.toSet()
        if (allIds.isEmpty()) return
        if (_selectedIds.value.size == allIds.size && _selectedIds.value.containsAll(allIds)) {
            clearSelection()
        } else {
            _isSelectionMode.value = true
            _selectedIds.value = allIds
        }
    }

    fun clearSelection() {
        _isSelectionMode.value = false
        _selectedIds.value = emptySet()
    }

    fun setUseColoredAvatar(enabled: Boolean) {
        _useColoredAvatar.value = enabled
    }

    fun markAllRead() {
        val state = _uiState.value as? SmsInboxUiState.Content ?: return
        val unreadIds = state.conversations.filter { it.isUnread }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            unreadIds.forEach { markConversationReadUseCase(it) }
        }
    }

    fun blockSelected() {
        val selectedItems = selectedConversations()
        if (selectedItems.isEmpty()) return
        viewModelScope.launch {
            selectedItems.forEach { item ->
                val address = item.recipientAddress.ifBlank { item.title }
                if (address.isNotBlank()) {
                    blockNumberUseCase(address, item.title.takeIf { it.isNotBlank() })
                }
            }
            clearSelection()
            emitEvent(SmsInboxEvent.ShowMessage(R.string.sms_chat_blocked_success))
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

    fun pinSelected() {
        val selectedItems = selectedConversations()
        if (selectedItems.isEmpty()) return
        val shouldPin = selectedItems.any { !it.isPinned }
        viewModelScope.launch {
            selectedItems.forEach { pinConversationUseCase(it.id, shouldPin) }
            clearSelection()
        }
    }

    fun archiveSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { archiveConversationUseCase(it, archived = true) }
            clearSelection()
        }
    }

    fun markSelectedAsRead() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { markConversationReadUseCase(it) }
            clearSelection()
        }
    }

    fun markSelectedAsUnread() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { markConversationUnreadUseCase(it) }
            clearSelection()
        }
    }

    private fun selectedConversations(): List<SmsConversationUiModel> {
        val state = _uiState.value as? SmsInboxUiState.Content ?: return emptyList()
        val ids = _selectedIds.value
        return state.conversations.filter { it.id in ids }
    }

    private fun startObservingConversations() {
        if (observeJob?.isActive == true) return
        observeJob = viewModelScope.launch {
            combine(
                observeConversationsUseCase(),
                _isSelectionMode,
                _selectedIds,
                _useColoredAvatar,
                _isSyncing
            ) { conversations, isSelectionMode, selectedIds, useColoredAvatar, isSyncing ->
                val now = timeProvider.nowMillis()
                val validIds = conversations.mapTo(mutableSetOf()) { it.id }
                val activeSelected = selectedIds.intersect(validIds)
                val mapped = conversations.map { conversation ->
                    mapper.map(conversation, now).copy(useColoredAvatar = useColoredAvatar)
                }
                if (mapped.isEmpty()) {
                    SmsInboxUiState.Empty(isSyncing = isSyncing)
                } else {
                    SmsInboxUiState.Content(
                        conversations = mapped,
                        isSyncing = isSyncing,
                        isSelectionMode = isSelectionMode,
                        selectedIds = activeSelected
                    )
                }
            }
                .catch {
                    _uiState.value = SmsInboxUiState.Error(R.string.sms_inbox_sync_error)
                }
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    private fun syncMessages() {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                when (syncMessagesUseCase(forceFull = false)) {
                    is SmsResult.Success -> Unit
                    is SmsResult.Error -> {
                        val current = _uiState.value
                        if (current !is SmsInboxUiState.Content) {
                            _uiState.value = SmsInboxUiState.Error(R.string.sms_inbox_sync_error)
                        } else {
                            emitEvent(SmsInboxEvent.ShowMessage(R.string.sms_inbox_sync_error))
                        }
                    }
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun emitEvent(event: SmsInboxEvent) {
        viewModelScope.launch {
            _events.emit(event)
        }
    }
}
