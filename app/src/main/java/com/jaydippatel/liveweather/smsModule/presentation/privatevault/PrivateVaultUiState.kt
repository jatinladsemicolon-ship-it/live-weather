package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import androidx.annotation.StringRes
import com.jaydippatel.liveweather.smsModule.domain.model.PrivateVaultStatus
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationUiModel

enum class PinMode {
    UNLOCK,
    SETUP,
    CHANGE
}

enum class SecurityQuestionMode {
    SETUP,
    VERIFY
}

enum class RecoveryEmailMode {
    SETUP,
    VERIFY,
    EDIT
}

sealed interface PrivateVaultEvent {
    data object OpenPrivateConversations : PrivateVaultEvent
    data object OpenRecoveryEmailSetup : PrivateVaultEvent
    data object OpenSecurityQuestionSetup : PrivateVaultEvent
    data object OpenResetPin : PrivateVaultEvent
    data object FinishWithSuccess : PrivateVaultEvent
    data object VaultCleared : PrivateVaultEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : PrivateVaultEvent
}

data class PinUiState(
    val mode: PinMode = PinMode.UNLOCK,
    val enteredLength: Int = 0,
    val isConfirmStep: Boolean = false,
    @param:StringRes val errorResId: Int? = null,
    val vaultStatus: PrivateVaultStatus? = null
)

sealed interface PrivateConversationsUiState {
    data object Loading : PrivateConversationsUiState
    data object Empty : PrivateConversationsUiState
    data class Content(
        val conversations: List<SmsConversationUiModel>,
        val selectedIds: Set<String> = emptySet()
    ) : PrivateConversationsUiState {
        val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    }
}
