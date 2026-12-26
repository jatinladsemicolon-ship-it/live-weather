package com.jaydippatel.liveweather.contactModule.domain.usecase

import com.jaydippatel.liveweather.contactModule.core.ContactConstants
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.map
import com.jaydippatel.liveweather.contactModule.core.ContactValidationFailureReason
import com.jaydippatel.liveweather.contactModule.domain.model.AfterCallSummary
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.model.DialerSettings
import com.jaydippatel.liveweather.contactModule.domain.model.QuickCallResponse
import com.jaydippatel.liveweather.contactModule.domain.model.RecycledContact
import com.jaydippatel.liveweather.contactModule.domain.model.SpeedDialEntry
import com.jaydippatel.liveweather.contactModule.domain.repository.AfterCallRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.CallBlockRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.InCallStateRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.CallLogRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactCallRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactTransferRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.DialerSettingsRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.QuickResponseRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.RecycleBinRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.SpeedDialRepository
import com.jaydippatel.liveweather.contactModule.domain.validation.ContactValidator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

// ── Contacts ─────────────────────────────────────────────────────────────────

class ObserveContactsUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    operator fun invoke(): Flow<List<Contact>> = contactRepository.observeContacts()
}

class ObserveFavoriteContactsUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    operator fun invoke(): Flow<List<Contact>> = contactRepository.observeFavoriteContacts()
}

class SyncContactsUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(force: Boolean = false): ContactResult<List<Contact>> =
        contactRepository.syncContacts(force)
}

class SearchContactsUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(query: String): ContactResult<List<Contact>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return ContactResult.Success(emptyList())
        return contactRepository.searchContacts(trimmed)
    }
}

class SaveContactUseCase @Inject constructor(
    private val contactRepository: ContactRepository,
    private val validator: ContactValidator
) {
    suspend operator fun invoke(contact: Contact): ContactResult<Contact> {
        val validation = validator.validateContact(contact)
        if (validation is ContactResult.Error) return validation
        return contactRepository.saveContact(contact)
    }
}

class DeleteContactUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(contactId: Long): ContactResult<Unit> =
        contactRepository.deleteContact(contactId)
}

class ToggleFavoriteContactUseCase @Inject constructor(
    private val contactRepository: ContactRepository
) {
    suspend operator fun invoke(contactId: Long, isFavorite: Boolean): ContactResult<Unit> =
        contactRepository.toggleFavorite(contactId, isFavorite)
}

class ExportContactsUseCase @Inject constructor(
    private val contactTransferRepository: ContactTransferRepository
) {
    suspend operator fun invoke(): ContactResult<String> =
        contactTransferRepository.exportAllToVcf()
}

class ImportContactsUseCase @Inject constructor(
    private val contactTransferRepository: ContactTransferRepository
) {
    suspend operator fun invoke(vcfText: String): ContactResult<Int> =
        contactTransferRepository.importFromVcf(vcfText)
}

// ── Call Logs ────────────────────────────────────────────────────────────────

class GetCallLogsUseCase @Inject constructor(
    private val callLogRepository: CallLogRepository
) {
    suspend operator fun invoke(limit: Int = ContactConstants.DEFAULT_CALL_LOG_LIMIT): ContactResult<List<CallLogEntry>> =
        callLogRepository.getCallLogs(limit)
}

class GetContactCallHistoryUseCase @Inject constructor(
    private val callLogRepository: CallLogRepository
) {
    suspend operator fun invoke(
        number: String,
        limit: Int = ContactConstants.DEFAULT_CALL_LOG_LIMIT
    ): ContactResult<List<CallLogEntry>> {
        if (number.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        return callLogRepository.getCallLogsForNumber(number.trim(), limit)
    }
}

class DeleteCallLogUseCase @Inject constructor(
    private val callLogRepository: CallLogRepository
) {
    suspend operator fun invoke(callLogId: Long): ContactResult<Unit> =
        callLogRepository.deleteCallLog(callLogId)
}

class ClearCallLogsUseCase @Inject constructor(
    private val callLogRepository: CallLogRepository
) {
    suspend operator fun invoke(): ContactResult<Unit> =
        callLogRepository.clearAllCallLogs()
}

@Singleton
class RecordCompletedCallUseCase @Inject constructor(
    private val callLogRepository: CallLogRepository
) {
    private val writeLock = Mutex()

    suspend operator fun invoke(
        number: String,
        type: CallType,
        timestampMillis: Long,
        durationSeconds: Long
    ): ContactResult<Unit> = writeLock.withLock {
        val trimmed = number.trim()
        if (trimmed.isEmpty()) {
            return@withLock ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        val safeDuration = durationSeconds.coerceAtLeast(0L)
        if (hasSystemCallLog(trimmed, timestampMillis, safeDuration)) {
            return@withLock ContactResult.Success(Unit)
        }
        repeat(SYSTEM_LOG_POLL_COUNT) { attempt ->
            delay(SYSTEM_LOG_POLL_DELAY_MS)
            if (hasSystemCallLog(trimmed, timestampMillis, safeDuration)) {
                return@withLock ContactResult.Success(Unit)
            }
            if (attempt == SYSTEM_LOG_POLL_COUNT - 1) {
                return@withLock insertFallbackAndDropDuplicate(
                    number = trimmed,
                    type = type,
                    timestampMillis = timestampMillis,
                    durationSeconds = safeDuration
                )
            }
        }
        ContactResult.Success(Unit)
    }

    private suspend fun hasSystemCallLog(
        number: String,
        timestampMillis: Long,
        durationSeconds: Long
    ): Boolean = callLogRepository.findMatchingCallLogs(
        number = number,
        timestampMillis = timestampMillis,
        durationSeconds = durationSeconds
    ).isNotEmpty()

    private suspend fun insertFallbackAndDropDuplicate(
        number: String,
        type: CallType,
        timestampMillis: Long,
        durationSeconds: Long
    ): ContactResult<Unit> {
        val inserted = callLogRepository.insertCallLog(
            number = number,
            type = type,
            timestampMillis = timestampMillis,
            durationSeconds = durationSeconds
        )
        val insertedId = (inserted as? ContactResult.Success)?.data
            ?: return inserted.map { }
        repeat(POST_INSERT_POLL_COUNT) {
            delay(SYSTEM_LOG_POLL_DELAY_MS)
            val matches = callLogRepository.findMatchingCallLogs(
                number = number,
                timestampMillis = timestampMillis,
                durationSeconds = durationSeconds
            )
            if (matches.any { it.id != insertedId }) {
                callLogRepository.deleteCallLog(insertedId)
                return ContactResult.Success(Unit)
            }
        }
        return ContactResult.Success(Unit)
    }

    private companion object {
        const val SYSTEM_LOG_POLL_COUNT = 20
        const val POST_INSERT_POLL_COUNT = 15
        const val SYSTEM_LOG_POLL_DELAY_MS = 400L
    }
}

// ── Speed Dial ───────────────────────────────────────────────────────────────

class ObserveSpeedDialsUseCase @Inject constructor(
    private val speedDialRepository: SpeedDialRepository
) {
    operator fun invoke(): Flow<List<SpeedDialEntry>> = speedDialRepository.observeSpeedDials()
}

class AssignSpeedDialUseCase @Inject constructor(
    private val speedDialRepository: SpeedDialRepository,
    private val validator: ContactValidator
) {
    suspend operator fun invoke(entry: SpeedDialEntry): ContactResult<Unit> {
        val validation = validator.validateSpeedDial(entry.key, entry.number)
        if (validation is ContactResult.Error) return validation
        return speedDialRepository.assignSpeedDial(entry)
    }
}

class RemoveSpeedDialUseCase @Inject constructor(
    private val speedDialRepository: SpeedDialRepository
) {
    suspend operator fun invoke(key: Int): ContactResult<Unit> {
        if (key !in ContactConstants.SPEED_DIAL_MIN_KEY..ContactConstants.SPEED_DIAL_MAX_KEY) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.INVALID_SPEED_DIAL_KEY)
            )
        }
        return speedDialRepository.removeSpeedDial(key)
    }
}

// ── Recycle Bin ──────────────────────────────────────────────────────────────

class ObserveRecycledContactsUseCase @Inject constructor(
    private val recycleBinRepository: RecycleBinRepository
) {
    operator fun invoke(): Flow<List<RecycledContact>> = recycleBinRepository.observeRecycledContacts()
}

class MoveContactToBinUseCase @Inject constructor(
    private val contactRepository: ContactRepository,
    private val recycleBinRepository: RecycleBinRepository
) {
    suspend operator fun invoke(contact: Contact): ContactResult<RecycledContact> {
        val id = contact.id ?: return ContactResult.Error(
            ContactError.ValidationError(ContactValidationFailureReason.INVALID_ID)
        )
        val moved = recycleBinRepository.moveToRecycleBin(contact)
        if (moved is ContactResult.Success) {
            contactRepository.deleteContact(id)
        }
        return moved
    }
}

class RestoreContactFromBinUseCase @Inject constructor(
    private val recycleBinRepository: RecycleBinRepository
) {
    suspend operator fun invoke(id: String): ContactResult<Contact> {
        if (id.isBlank()) {
            return ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.INVALID_ID))
        }
        return recycleBinRepository.restoreFromRecycleBin(id)
    }
}

class PurgeExpiredBinUseCase @Inject constructor(
    private val recycleBinRepository: RecycleBinRepository
) {
    suspend operator fun invoke(cutoffMillis: Long): ContactResult<Int> =
        recycleBinRepository.purgeExpired(cutoffMillis)
}

class ClearRecycleBinUseCase @Inject constructor(
    private val recycleBinRepository: RecycleBinRepository
) {
    suspend operator fun invoke(): ContactResult<Unit> =
        recycleBinRepository.clearRecycleBin()
}

class DeleteRecycledContactUseCase @Inject constructor(
    private val recycleBinRepository: RecycleBinRepository
) {
    suspend operator fun invoke(id: String): ContactResult<Unit> {
        if (id.isBlank()) {
            return ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.INVALID_ID))
        }
        return recycleBinRepository.deletePermanently(id)
    }
}

// ── Call Block & Screening ───────────────────────────────────────────────────

class ObserveBlockedCallNumbersUseCase @Inject constructor(
    private val callBlockRepository: CallBlockRepository
) {
    operator fun invoke(): Flow<List<BlockedCallNumber>> = callBlockRepository.observeBlockedNumbers()
}

class BlockCallNumberUseCase @Inject constructor(
    private val callBlockRepository: CallBlockRepository
) {
    suspend operator fun invoke(number: String, contactName: String? = null): ContactResult<Unit> {
        if (number.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        return callBlockRepository.blockNumber(number.trim(), contactName)
    }
}

class UnblockCallNumberUseCase @Inject constructor(
    private val callBlockRepository: CallBlockRepository
) {
    suspend operator fun invoke(number: String): ContactResult<Unit> {
        if (number.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        return callBlockRepository.unblockNumber(number.trim())
    }
}

class PlaceCallUseCase @Inject constructor(
    private val contactCallRepository: ContactCallRepository
) {
    suspend operator fun invoke(number: String, subscriptionId: Int? = null): ContactResult<Unit> {
        if (number.isBlank()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)
            )
        }
        return contactCallRepository.placeCall(number.trim(), subscriptionId)
    }
}

class ScreenIncomingCallUseCase @Inject constructor(
    private val callBlockRepository: CallBlockRepository,
    private val contactRepository: ContactRepository,
    private val dialerSettingsRepository: DialerSettingsRepository
) {
    suspend operator fun invoke(incomingNumber: String): Boolean {
        if (incomingNumber.isBlank()) return false
        if (callBlockRepository.isBlocked(incomingNumber)) return true
        val settings = dialerSettingsRepository.observeSettings().first()
        if (settings.blockUnknownNumbers && !contactRepository.isNumberSaved(incomingNumber)) {
            return true
        }
        return false
    }
}

// ── Quick Call Responses ─────────────────────────────────────────────────────

class ObserveQuickResponsesUseCase @Inject constructor(
    private val quickResponseRepository: QuickResponseRepository
) {
    operator fun invoke(): Flow<List<QuickCallResponse>> =
        quickResponseRepository.observeQuickResponses()
}

class AddQuickResponseUseCase @Inject constructor(
    private val quickResponseRepository: QuickResponseRepository
) {
    suspend operator fun invoke(text: String): ContactResult<QuickCallResponse> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return ContactResult.Error(
                ContactError.ValidationError(ContactValidationFailureReason.EMPTY_CONTENT)
            )
        }
        return quickResponseRepository.addQuickResponse(trimmed)
    }
}

class DeleteQuickResponseUseCase @Inject constructor(
    private val quickResponseRepository: QuickResponseRepository
) {
    suspend operator fun invoke(id: String): ContactResult<Unit> {
        if (id.isBlank()) {
            return ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.INVALID_ID))
        }
        return quickResponseRepository.deleteQuickResponse(id)
    }
}

// ── Dialer Settings ──────────────────────────────────────────────────────────

class ObserveDialerSettingsUseCase @Inject constructor(
    private val settingsRepository: DialerSettingsRepository
) {
    operator fun invoke(): Flow<DialerSettings> = settingsRepository.observeSettings()
}

class UpdateDialerSettingsUseCase @Inject constructor(
    private val settingsRepository: DialerSettingsRepository
) {
    suspend fun setAfterCallEnabled(enabled: Boolean): ContactResult<Unit> =
        settingsRepository.setAfterCallEnabled(enabled)

    suspend fun setKeypadSoundEnabled(enabled: Boolean): ContactResult<Unit> =
        settingsRepository.setKeypadSoundEnabled(enabled)

    suspend fun setKeypadVibrationEnabled(enabled: Boolean): ContactResult<Unit> =
        settingsRepository.setKeypadVibrationEnabled(enabled)

    suspend fun setBlockUnknownNumbers(enabled: Boolean): ContactResult<Unit> =
        settingsRepository.setBlockUnknownNumbers(enabled)

    suspend fun setFlashOnCallEnabled(enabled: Boolean): ContactResult<Unit> =
        settingsRepository.setFlashOnCallEnabled(enabled)

    suspend fun setDefaultSimSubId(subId: Int): ContactResult<Unit> =
        settingsRepository.setDefaultSimSubId(subId)

    suspend fun setAutoDeleteRecycleBin(enabled: Boolean): ContactResult<Unit> =
        settingsRepository.setAutoDeleteRecycleBin(enabled)

    suspend fun resetToDefaults(): ContactResult<Unit> =
        settingsRepository.resetToDefaults()
}

// ── In-call ──────────────────────────────────────────────────────────────────

class ObserveInCallUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(): StateFlow<List<InCallSnapshot>> = inCallStateRepository.snapshots
}

class AnswerCallUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke() = inCallStateRepository.answer()
}

class RejectCallUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke() = inCallStateRepository.reject()
}

class DisconnectCallUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke() = inCallStateRepository.disconnect()
}

class DisconnectSpecificCallUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(callId: String) = inCallStateRepository.disconnectCall(callId)
}

class SetCallMutedUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(muted: Boolean) = inCallStateRepository.setMuted(muted)
}

class SetCallHeldUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(callId: String, held: Boolean) = inCallStateRepository.setHeld(callId, held)
}

class SwapCallsUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(): Boolean = inCallStateRepository.swapCalls()
}

class MergeCallsUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(): Boolean = inCallStateRepository.mergeCalls()
}

class SetCallAudioRouteUseCase @Inject constructor(
    private val inCallStateRepository: InCallStateRepository
) {
    operator fun invoke(routeName: String) = inCallStateRepository.setAudioRoute(routeName)
}

// ── After-call ───────────────────────────────────────────────────────────────

class LoadAfterCallUseCase @Inject constructor(
    private val afterCallRepository: AfterCallRepository
) {
    suspend operator fun invoke(number: String? = null): ContactResult<AfterCallSummary?> =
        afterCallRepository.latestCall(number)
}
