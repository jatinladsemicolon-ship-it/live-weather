package com.jaydippatel.liveweather.contactModule.domain.repository

import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.AfterCallSummary
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.model.DialerSettings
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.domain.model.QuickCallResponse
import com.jaydippatel.liveweather.contactModule.domain.model.RecycledContact
import com.jaydippatel.liveweather.contactModule.domain.model.SpeedDialEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ContactRepository {
    fun observeContacts(): Flow<List<Contact>>
    fun observeFavoriteContacts(): Flow<List<Contact>>
    suspend fun syncContacts(force: Boolean = false): ContactResult<List<Contact>>
    suspend fun searchContacts(query: String): ContactResult<List<Contact>>
    suspend fun getContactById(contactId: Long): ContactResult<Contact>
    suspend fun isNumberSaved(number: String): Boolean
    suspend fun saveContact(contact: Contact): ContactResult<Contact>
    suspend fun deleteContact(contactId: Long): ContactResult<Unit>
    suspend fun toggleFavorite(contactId: Long, isFavorite: Boolean): ContactResult<Unit>
}

interface CallLogRepository {
    suspend fun getCallLogs(limit: Int): ContactResult<List<CallLogEntry>>
    suspend fun getCallLogsForNumber(number: String, limit: Int): ContactResult<List<CallLogEntry>>
    suspend fun deleteCallLog(callLogId: Long): ContactResult<Unit>
    suspend fun clearAllCallLogs(): ContactResult<Unit>
    suspend fun markMissedCallsRead(number: String? = null): ContactResult<Unit>
    suspend fun insertCallLog(
        number: String,
        type: CallType,
        timestampMillis: Long,
        durationSeconds: Long
    ): ContactResult<Long>
    suspend fun findMatchingCallLogs(
        number: String,
        timestampMillis: Long,
        durationSeconds: Long
    ): List<CallLogEntry>
}

interface SpeedDialRepository {
    fun observeSpeedDials(): Flow<List<SpeedDialEntry>>
    suspend fun getSpeedDial(key: Int): SpeedDialEntry?
    suspend fun assignSpeedDial(entry: SpeedDialEntry): ContactResult<Unit>
    suspend fun removeSpeedDial(key: Int): ContactResult<Unit>
}

interface RecycleBinRepository {
    fun observeRecycledContacts(): Flow<List<RecycledContact>>
    suspend fun moveToRecycleBin(contact: Contact): ContactResult<RecycledContact>
    suspend fun restoreFromRecycleBin(id: String): ContactResult<Contact>
    suspend fun deletePermanently(id: String): ContactResult<Unit>
    suspend fun clearRecycleBin(): ContactResult<Unit>
    suspend fun purgeExpired(cutoffMillis: Long): ContactResult<Int>
}

interface CallBlockRepository {
    fun observeBlockedNumbers(): Flow<List<BlockedCallNumber>>
    suspend fun isBlocked(number: String): Boolean
    suspend fun blockNumber(number: String, contactName: String? = null): ContactResult<Unit>
    suspend fun unblockNumber(number: String): ContactResult<Unit>
}

interface QuickResponseRepository {
    fun observeQuickResponses(): Flow<List<QuickCallResponse>>
    suspend fun addQuickResponse(text: String): ContactResult<QuickCallResponse>
    suspend fun deleteQuickResponse(id: String): ContactResult<Unit>
}

interface ContactTransferRepository {
    suspend fun exportAllToVcf(): ContactResult<String>
    suspend fun importFromVcf(vcfText: String): ContactResult<Int>
}

interface ContactCallRepository {
    suspend fun placeCall(number: String, subscriptionId: Int? = null): ContactResult<Unit>
}

interface InCallStateRepository {
    val snapshots: StateFlow<List<InCallSnapshot>>
    fun answer()
    fun reject()
    fun disconnect()
    fun disconnectCall(callId: String)
    fun setMuted(muted: Boolean)
    fun setHeld(callId: String, held: Boolean)
    fun swapCalls(): Boolean
    fun mergeCalls(): Boolean
    fun setAudioRoute(routeName: String)
}

interface AfterCallRepository {
    /** Latest call log row. When [number] is set, only that number is considered. */
    suspend fun latestCall(number: String? = null): ContactResult<AfterCallSummary?>
}

interface DialerSettingsRepository {
    fun observeSettings(): Flow<DialerSettings>
    suspend fun setAfterCallEnabled(enabled: Boolean): ContactResult<Unit>
    suspend fun setKeypadSoundEnabled(enabled: Boolean): ContactResult<Unit>
    suspend fun setKeypadVibrationEnabled(enabled: Boolean): ContactResult<Unit>
    suspend fun setBlockUnknownNumbers(enabled: Boolean): ContactResult<Unit>
    suspend fun setFlashOnCallEnabled(enabled: Boolean): ContactResult<Unit>
    suspend fun setDefaultSimSubId(subId: Int): ContactResult<Unit>
    suspend fun setAutoDeleteRecycleBin(enabled: Boolean): ContactResult<Unit>
    suspend fun resetToDefaults(): ContactResult<Unit>
}
