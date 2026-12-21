package com.jaydippatel.liveweather.contactModule

import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactIdGenerator
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.ContactTimeProvider
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.data.datasource.ContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.data.local.entity.BlockedCallNumberEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.CachedContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.QuickCallResponseEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.RecycledContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.SpeedDialEntity
import com.jaydippatel.liveweather.contactModule.data.provider.CallLogProviderDataSource
import com.jaydippatel.liveweather.contactModule.data.provider.ContactsProviderDataSource
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.model.DialerSettings
import com.jaydippatel.liveweather.contactModule.domain.repository.DialerSettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeContactDispatcherProvider : ContactDispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Unconfined
    override val io: CoroutineDispatcher = Dispatchers.Unconfined
    override val default: CoroutineDispatcher = Dispatchers.Unconfined
}

class FakeContactTimeProvider(var currentTimeMillis: Long = 10_000L) : ContactTimeProvider {
    override fun nowMillis(): Long = currentTimeMillis
}

class FakeContactIdGenerator : ContactIdGenerator {
    private var counter = 0
    override fun generateId(): String = "cid_${++counter}"
}

class FakeContactLocalDataSource : ContactLocalDataSource {
    private val contacts = LinkedHashMap<Long, CachedContactEntity>()
    private val speedDials = LinkedHashMap<Int, SpeedDialEntity>()
    private val recycled = LinkedHashMap<String, RecycledContactEntity>()
    private val blocked = LinkedHashMap<String, BlockedCallNumberEntity>()
    private val quickResponses = LinkedHashMap<String, QuickCallResponseEntity>()

    private val contactsFlow = MutableStateFlow<List<CachedContactEntity>>(emptyList())
    private val favoritesFlow = MutableStateFlow<List<CachedContactEntity>>(emptyList())
    private val speedDialsFlow = MutableStateFlow<List<SpeedDialEntity>>(emptyList())
    private val recycledFlow = MutableStateFlow<List<RecycledContactEntity>>(emptyList())
    private val blockedFlow = MutableStateFlow<List<BlockedCallNumberEntity>>(emptyList())
    private val quickFlow = MutableStateFlow<List<QuickCallResponseEntity>>(emptyList())

    override fun observeContacts(): Flow<List<CachedContactEntity>> = contactsFlow
    override fun observeFavoriteContacts(): Flow<List<CachedContactEntity>> = favoritesFlow
    override suspend fun getAllContacts(): List<CachedContactEntity> = contacts.values.toList()
    override suspend fun getContactById(contactId: Long): CachedContactEntity? = contacts[contactId]

    override suspend fun searchContacts(query: String): List<CachedContactEntity> =
        contacts.values.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.phoneNumber.contains(query, ignoreCase = true)
        }

    override suspend fun replaceAllContacts(contacts: List<CachedContactEntity>) {
        this.contacts.clear()
        contacts.forEach { this.contacts[it.id] = it }
        emitContacts()
    }

    override suspend fun upsertContacts(contacts: List<CachedContactEntity>) {
        contacts.forEach { this.contacts[it.id] = it }
        emitContacts()
    }

    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) {
        contacts[contactId]?.let { contacts[contactId] = it.copy(isFavorite = isFavorite) }
        emitContacts()
    }

    override suspend fun deleteContactById(contactId: Long) {
        contacts.remove(contactId)
        emitContacts()
    }

    override fun observeSpeedDials(): Flow<List<SpeedDialEntity>> = speedDialsFlow
    override suspend fun getSpeedDial(key: Int): SpeedDialEntity? = speedDials[key]
    override suspend fun upsertSpeedDial(entry: SpeedDialEntity) {
        speedDials[entry.key] = entry
        speedDialsFlow.value = speedDials.values.sortedBy { it.key }
    }

    override suspend fun deleteSpeedDial(key: Int) {
        speedDials.remove(key)
        speedDialsFlow.value = speedDials.values.sortedBy { it.key }
    }

    override fun observeRecycledContacts(): Flow<List<RecycledContactEntity>> = recycledFlow
    override suspend fun getRecycledContactById(id: String): RecycledContactEntity? = recycled[id]
    override suspend fun upsertRecycledContact(entity: RecycledContactEntity) {
        recycled[entity.id] = entity
        recycledFlow.value = recycled.values.sortedByDescending { it.deletedAtMillis }
    }

    override suspend fun deleteRecycledContact(id: String) {
        recycled.remove(id)
        recycledFlow.value = recycled.values.sortedByDescending { it.deletedAtMillis }
    }

    override suspend fun clearRecycleBin() {
        recycled.clear()
        recycledFlow.value = emptyList()
    }

    override suspend fun purgeRecycledOlderThan(cutoffMillis: Long): Int {
        val toDelete = recycled.values.filter { it.deletedAtMillis < cutoffMillis }.map { it.id }
        toDelete.forEach { recycled.remove(it) }
        recycledFlow.value = recycled.values.sortedByDescending { it.deletedAtMillis }
        return toDelete.size
    }

    override fun observeBlockedNumbers(): Flow<List<BlockedCallNumberEntity>> = blockedFlow
    override suspend fun isBlocked(normalizedNumber: String): Boolean = blocked.containsKey(normalizedNumber)
    override suspend fun upsertBlockedNumber(entity: BlockedCallNumberEntity) {
        blocked[entity.normalizedNumber] = entity
        blockedFlow.value = blocked.values.sortedByDescending { it.blockedAtMillis }
    }

    override suspend fun deleteBlockedNumber(normalizedNumber: String) {
        blocked.remove(normalizedNumber)
        blockedFlow.value = blocked.values.sortedByDescending { it.blockedAtMillis }
    }

    override fun observeCustomQuickResponses(): Flow<List<QuickCallResponseEntity>> = quickFlow
    override suspend fun getQuickResponseById(id: String): QuickCallResponseEntity? = quickResponses[id]
    override suspend fun existsQuickResponse(normalizedText: String): Boolean =
        quickResponses.values.any { it.normalizedText == normalizedText }

    override suspend fun insertQuickResponse(entity: QuickCallResponseEntity) {
        quickResponses[entity.id] = entity
        quickFlow.value = quickResponses.values.sortedBy { it.text }
    }

    override suspend fun deleteQuickResponse(id: String) {
        quickResponses.remove(id)
        quickFlow.value = quickResponses.values.sortedBy { it.text }
    }

    private fun emitContacts() {
        val sorted = contacts.values.sortedBy { it.name.lowercase() }
        contactsFlow.value = sorted
        favoritesFlow.value = sorted.filter { it.isFavorite }
    }
}

class FakeContactsProviderDataSource : ContactsProviderDataSource {
    val systemContacts = mutableListOf<Contact>()
    private var nextId = 100L
    var failure: Throwable? = null

    override suspend fun fetchAllContacts(): List<Contact> {
        failure?.let { throw it }
        return systemContacts.toList()
    }

    override suspend fun isNumberSaved(number: String): Boolean =
        systemContacts.any { PhoneNumberNormalizer.areEqual(it.phoneNumber, number) }

    override suspend fun insertContact(contact: Contact): Contact {
        failure?.let { throw it }
        val created = contact.copy(id = nextId++)
        systemContacts.add(created)
        return created
    }

    override suspend fun updateContact(contact: Contact): Contact {
        failure?.let { throw it }
        val idx = systemContacts.indexOfFirst { it.id == contact.id }
        if (idx >= 0) systemContacts[idx] = contact
        return contact
    }

    override suspend fun deleteContact(contactId: Long) {
        failure?.let { throw it }
        systemContacts.removeAll { it.id == contactId }
    }

    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) {
        failure?.let { throw it }
        val idx = systemContacts.indexOfFirst { it.id == contactId }
        if (idx >= 0) systemContacts[idx] = systemContacts[idx].copy(isFavorite = isFavorite)
    }
}

class FakeCallLogProviderDataSource : CallLogProviderDataSource {
    val logs = mutableListOf<CallLogEntry>()
    var missedMarkedRead = false

    override suspend fun fetchCallLogs(limit: Int): List<CallLogEntry> = logs.take(limit)

    override suspend fun fetchCallLogsForNumber(number: String, limit: Int): List<CallLogEntry> =
        logs.filter { PhoneNumberNormalizer.areEqual(it.number, number) }.take(limit)

    override suspend fun deleteCallLog(callLogId: Long) {
        logs.removeAll { it.id == callLogId }
    }

    override suspend fun clearAllCallLogs() {
        logs.clear()
    }

    override suspend fun markMissedCallsRead(number: String?) {
        missedMarkedRead = true
    }
}

class FakeDialerSettingsRepository : DialerSettingsRepository {
    private val flow = MutableStateFlow(DialerSettings())
    override fun observeSettings(): Flow<DialerSettings> = flow

    override suspend fun setAfterCallEnabled(enabled: Boolean): ContactResult<Unit> {
        flow.value = flow.value.copy(afterCallEnabled = enabled)
        return ContactResult.Success(Unit)
    }

    override suspend fun setKeypadSoundEnabled(enabled: Boolean): ContactResult<Unit> {
        flow.value = flow.value.copy(keypadSoundEnabled = enabled)
        return ContactResult.Success(Unit)
    }

    override suspend fun setKeypadVibrationEnabled(enabled: Boolean): ContactResult<Unit> {
        flow.value = flow.value.copy(keypadVibrationEnabled = enabled)
        return ContactResult.Success(Unit)
    }

    override suspend fun setBlockUnknownNumbers(enabled: Boolean): ContactResult<Unit> {
        flow.value = flow.value.copy(blockUnknownNumbers = enabled)
        return ContactResult.Success(Unit)
    }

    override suspend fun setFlashOnCallEnabled(enabled: Boolean): ContactResult<Unit> {
        flow.value = flow.value.copy(flashOnCallEnabled = enabled)
        return ContactResult.Success(Unit)
    }

    override suspend fun setDefaultSimSubId(subId: Int): ContactResult<Unit> {
        flow.value = flow.value.copy(defaultSimSubId = subId)
        return ContactResult.Success(Unit)
    }

    override suspend fun setAutoDeleteRecycleBin(enabled: Boolean): ContactResult<Unit> {
        flow.value = flow.value.copy(autoDeleteRecycleBin = enabled)
        return ContactResult.Success(Unit)
    }

    override suspend fun resetToDefaults(): ContactResult<Unit> {
        flow.value = DialerSettings()
        return ContactResult.Success(Unit)
    }
}
