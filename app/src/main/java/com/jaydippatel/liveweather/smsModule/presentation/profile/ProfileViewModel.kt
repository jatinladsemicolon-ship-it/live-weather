package com.jaydippatel.liveweather.smsModule.presentation.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.usecase.ArchiveConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MuteConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedNumbersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ResolveParticipantUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetConversationPrivateUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UnblockNumberUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeConversationsUseCase: ObserveConversationsUseCase,
    observePrivateConversationsUseCase: ObservePrivateConversationsUseCase,
    observeBlockedNumbersUseCase: ObserveBlockedNumbersUseCase,
    private val resolveParticipantUseCase: ResolveParticipantUseCase,
    private val muteConversationUseCase: MuteConversationUseCase,
    private val blockNumberUseCase: BlockNumberUseCase,
    private val unblockNumberUseCase: UnblockNumberUseCase,
    private val trashConversationUseCase: TrashConversationUseCase,
    private val archiveConversationUseCase: ArchiveConversationUseCase,
    private val setConversationPrivateUseCase: SetConversationPrivateUseCase,
    private val syncMessagesUseCase: SyncMessagesUseCase
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>(ProfileActivity.EXTRA_CONVERSATION_ID).orEmpty()
    private val initialTitle: String = savedStateHandle.get<String>(ProfileActivity.EXTRA_TITLE).orEmpty()
    private val initialAddress: String = savedStateHandle.get<String>(ProfileActivity.EXTRA_RECIPIENT_ADDRESS).orEmpty()

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            displayName = initialTitle.ifBlank { initialAddress },
            phoneNumber = initialAddress,
            isSavedContact = initialTitle.isNotBlank() && initialTitle != initialAddress,
            avatarColorRes = resolveAvatarColor(conversationId.ifBlank { initialTitle })
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ProfileEvent>()
    val events: SharedFlow<ProfileEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                observeConversationsUseCase(),
                observePrivateConversationsUseCase(),
                observeBlockedNumbersUseCase()
            ) { conversations, privateConversations, blockedContacts ->
                val conversation = conversations.firstOrNull { it.id == conversationId }
                    ?: privateConversations.firstOrNull { it.id == conversationId }
                val primaryParticipant = conversation?.participants?.firstOrNull { !it.isSelf }
                val phone = primaryParticipant?.address?.takeIf { it.isNotBlank() } ?: initialAddress
                val resolved = resolveParticipantUseCase(phone)
                val savedName = primaryParticipant?.displayName?.takeIf { it.isNotBlank() }
                    ?: conversation?.title?.takeIf { it.isNotBlank() && it != phone }
                    ?: resolved.displayName?.takeIf { it.isNotBlank() }
                    ?: initialTitle.takeIf { it.isNotBlank() && it != phone }
                val isSavedContact = savedName != null
                val name = savedName ?: phone
                val avatarUri = primaryParticipant?.avatarUri ?: resolved.avatarUri
                val normalizedTarget = normalizeDigits(phone)
                val isBlocked = blockedContacts.any {
                    it.displayNumber == phone ||
                        (normalizedTarget.isNotEmpty() && normalizeDigits(it.normalizedNumber) == normalizedTarget)
                }
                ProfileUiState(
                    displayName = name,
                    phoneNumber = phone,
                    isSavedContact = isSavedContact,
                    avatarUri = avatarUri,
                    avatarColorRes = resolveAvatarColor(conversationId.ifBlank { name }),
                    notificationsEnabled = !(conversation?.isMuted ?: false),
                    isBlocked = isBlocked,
                    isArchived = conversation?.isArchived ?: false,
                    isPrivate = conversation?.isPrivate ?: false
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            muteConversationUseCase(conversationId, muted = !enabled)
        }
    }

    fun refreshContacts() {
        viewModelScope.launch {
            syncMessagesUseCase(forceFull = false)
        }
    }

    fun confirmBlock() {
        val target = _uiState.value.phoneNumber.ifBlank { initialAddress }
        if (target.isBlank()) return
        viewModelScope.launch {
            when (blockNumberUseCase(target, _uiState.value.displayName.takeIf { it.isNotBlank() })) {
                is SmsResult.Success -> _events.emit(ProfileEvent.ShowMessage(R.string.sms_chat_blocked_success))
                is SmsResult.Error -> _events.emit(ProfileEvent.ShowMessage(R.string.sms_profile_action_failed))
            }
        }
    }

    fun unblock() {
        val target = _uiState.value.phoneNumber.ifBlank { initialAddress }
        if (target.isBlank()) return
        viewModelScope.launch {
            when (unblockNumberUseCase(target)) {
                is SmsResult.Success -> _events.emit(ProfileEvent.ShowMessage(R.string.sms_profile_unblocked_success))
                is SmsResult.Error -> _events.emit(ProfileEvent.ShowMessage(R.string.sms_profile_action_failed))
            }
        }
    }

    fun confirmDeleteConversation() {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            trashConversationUseCase(conversationId)
            _events.emit(ProfileEvent.CloseConversationFlow)
        }
    }

    fun toggleArchive() {
        if (conversationId.isBlank()) return
        val newArchived = !_uiState.value.isArchived
        viewModelScope.launch {
            archiveConversationUseCase(conversationId, archived = newArchived)
            if (newArchived) {
                _events.emit(ProfileEvent.CloseConversationFlow)
            }
        }
    }

    fun togglePrivate() {
        if (conversationId.isBlank()) return
        val newPrivate = !_uiState.value.isPrivate
        viewModelScope.launch {
            setConversationPrivateUseCase(conversationId, isPrivate = newPrivate)
            if (newPrivate) {
                _events.emit(ProfileEvent.CloseConversationFlow)
            }
        }
    }

    private fun resolveAvatarColor(key: String): Int =
        avatarColors[abs(key.hashCode()) % avatarColors.size]

    private fun normalizeDigits(input: String): String =
        input.filter { it.isDigit() }
}
