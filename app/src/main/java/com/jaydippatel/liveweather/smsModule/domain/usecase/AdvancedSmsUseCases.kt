package com.jaydippatel.liveweather.smsModule.domain.usecase

import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.domain.model.AfterCallReminder
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.PrivateVaultStatus
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroup
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSettings
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSwipeAction
import com.jaydippatel.liveweather.smsModule.domain.model.SyncSummary
import com.jaydippatel.liveweather.smsModule.domain.repository.AfterCallReminderRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.BlockedNumberRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ConversationRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.GroupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSyncRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.PrivateVaultRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.SmsSettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

// ── Spam Keyword Blocking ────────────────────────────────────────────────────

class ObserveBlockedKeywordsUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository
) {
    operator fun invoke(): Flow<List<BlockedKeyword>> =
        blockedNumberRepository.observeBlockedKeywords()
}

class AddBlockedKeywordUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository
) {
    suspend operator fun invoke(keyword: String): SmsResult<Unit> {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return blockedNumberRepository.addBlockedKeyword(trimmed)
    }
}

class RemoveBlockedKeywordUseCase @Inject constructor(
    private val blockedNumberRepository: BlockedNumberRepository
) {
    suspend operator fun invoke(keyword: String): SmsResult<Unit> {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return blockedNumberRepository.removeBlockedKeyword(trimmed)
    }
}

class ObserveBlockedConversationsUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    operator fun invoke(): Flow<List<Conversation>> =
        conversationRepository.observeBlockedConversations()
}

// ── Private Vault ────────────────────────────────────────────────────────────

class ObservePrivateConversationsUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    operator fun invoke(): Flow<List<Conversation>> =
        conversationRepository.observePrivateConversations()
}

class SetConversationPrivateUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(conversationId: String, isPrivate: Boolean): SmsResult<Unit> {
        if (conversationId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return conversationRepository.setPrivate(conversationId, isPrivate)
    }
}

class ObservePrivateVaultStatusUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    operator fun invoke(): Flow<PrivateVaultStatus> =
        privateVaultRepository.observeVaultStatus()
}

class SetPrivatePinUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(pin: String): SmsResult<Unit> {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_PIN))
        }
        return privateVaultRepository.setPin(pin)
    }
}

class VerifyPrivatePinUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(pin: String): SmsResult<Boolean> {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_PIN))
        }
        return privateVaultRepository.verifyPin(pin)
    }
}

class SetPrivateBiometricUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(enabled: Boolean): SmsResult<Unit> =
        privateVaultRepository.setBiometricEnabled(enabled)
}

class SetSecurityQuestionUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(question: String, answer: String): SmsResult<Unit> {
        if (question.isBlank() || answer.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return privateVaultRepository.setSecurityQuestion(question.trim(), answer.trim())
    }
}

class VerifySecurityAnswerUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(answer: String): SmsResult<Boolean> {
        if (answer.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return privateVaultRepository.verifySecurityAnswer(answer.trim())
    }
}

class SetRecoveryEmailUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(email: String): SmsResult<Unit> {
        if (email.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return privateVaultRepository.setRecoveryEmail(email.trim())
    }
}

class ClearVaultPinUseCase @Inject constructor(
    private val privateVaultRepository: PrivateVaultRepository
) {
    suspend operator fun invoke(): SmsResult<Unit> =
        privateVaultRepository.clearVaultPin()
}

// ── Group Chat ───────────────────────────────────────────────────────────────

class ObserveGroupsUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    operator fun invoke(): Flow<List<SmsGroup>> = groupRepository.observeGroups()
}

class CreateGroupUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(name: String, members: List<SmsGroupMember>): SmsResult<SmsGroup> {
        if (name.isBlank() || members.isEmpty()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return groupRepository.createGroup(name.trim(), members)
    }
}

class SendGroupMessageUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(groupId: String, body: String): SmsResult<Message> {
        if (groupId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        if (body.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return groupRepository.sendGroupMessage(groupId, body.trim())
    }
}

class RenameGroupUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(groupId: String, newName: String): SmsResult<Unit> {
        if (groupId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        if (newName.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return groupRepository.renameGroup(groupId, newName.trim())
    }
}

class AddGroupMembersUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(groupId: String, members: List<SmsGroupMember>): SmsResult<Unit> {
        if (groupId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        if (members.isEmpty() || members.all { it.phoneNumber.isBlank() }) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_RECIPIENT))
        }
        return groupRepository.addGroupMembers(
            groupId,
            members.filter { it.phoneNumber.isNotBlank() }
        )
    }
}

class RemoveGroupMemberUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(groupId: String, memberId: String): SmsResult<Unit> {
        if (groupId.isBlank() || memberId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return groupRepository.removeGroupMember(groupId, memberId)
    }
}

class DeleteGroupUseCase @Inject constructor(
    private val groupRepository: GroupRepository
) {
    suspend operator fun invoke(groupId: String): SmsResult<Unit> {
        if (groupId.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return groupRepository.deleteGroup(groupId)
    }
}

// ── MMS Sync & Trash Purge ───────────────────────────────────────────────────

class SyncMmsUseCase @Inject constructor(
    private val syncRepository: MessageSyncRepository
) {
    suspend operator fun invoke(forceFull: Boolean = false): SmsResult<SyncSummary> =
        syncRepository.syncMms(forceFull = forceFull)
}

class PurgeOldTrashedConversationsUseCase @Inject constructor(
    private val conversationRepository: ConversationRepository
) {
    suspend operator fun invoke(cutoffMillis: Long): SmsResult<Int> =
        conversationRepository.purgeTrashedOlderThan(cutoffMillis)
}

// ── SMS Settings ─────────────────────────────────────────────────────────────

class ObserveSmsSettingsUseCase @Inject constructor(
    private val settingsRepository: SmsSettingsRepository
) {
    operator fun invoke(): Flow<SmsSettings> = settingsRepository.observeSettings()
}

class UpdateSmsSettingsUseCase @Inject constructor(
    private val settingsRepository: SmsSettingsRepository
) {
    suspend fun setQuickOtpEnabled(enabled: Boolean): SmsResult<Unit> =
        settingsRepository.setQuickOtpEnabled(enabled)

    suspend fun setColoredAvatarsEnabled(enabled: Boolean): SmsResult<Unit> =
        settingsRepository.setColoredAvatarsEnabled(enabled)

    suspend fun setAfterCallEnabled(enabled: Boolean): SmsResult<Unit> =
        settingsRepository.setAfterCallEnabled(enabled)

    suspend fun setDeliveryReportsEnabled(enabled: Boolean): SmsResult<Unit> =
        settingsRepository.setDeliveryReportsEnabled(enabled)

    suspend fun setAutoDeleteOtpEnabled(enabled: Boolean): SmsResult<Unit> =
        settingsRepository.setAutoDeleteOtpEnabled(enabled)

    suspend fun setSwipeLeftAction(action: SmsSwipeAction): SmsResult<Unit> =
        settingsRepository.setSwipeLeftAction(action)

    suspend fun setSwipeRightAction(action: SmsSwipeAction): SmsResult<Unit> =
        settingsRepository.setSwipeRightAction(action)

    suspend fun resetToDefaults(): SmsResult<Unit> =
        settingsRepository.resetToDefaults()
}

// ── After-Call Reminders ─────────────────────────────────────────────────────

class ObserveAfterCallRemindersUseCase @Inject constructor(
    private val reminderRepository: AfterCallReminderRepository
) {
    operator fun invoke(): Flow<List<AfterCallReminder>> = reminderRepository.observeReminders()
}

class CreateAfterCallReminderUseCase @Inject constructor(
    private val reminderRepository: AfterCallReminderRepository
) {
    suspend operator fun invoke(
        phoneNumber: String,
        title: String,
        remindAtMillis: Long
    ): SmsResult<AfterCallReminder> {
        if (title.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT))
        }
        return reminderRepository.createReminder(phoneNumber.trim(), title.trim(), remindAtMillis)
    }
}

class DeleteAfterCallReminderUseCase @Inject constructor(
    private val reminderRepository: AfterCallReminderRepository
) {
    suspend operator fun invoke(id: String): SmsResult<Unit> {
        if (id.isBlank()) {
            return SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_CONVERSATION_ID))
        }
        return reminderRepository.deleteReminder(id)
    }
}
