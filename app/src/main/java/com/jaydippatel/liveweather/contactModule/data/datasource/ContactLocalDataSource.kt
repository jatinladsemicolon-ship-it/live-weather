package com.jaydippatel.liveweather.contactModule.data.datasource

import com.jaydippatel.liveweather.contactModule.data.local.dao.BlockedCallNumberDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.ContactDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.QuickCallResponseDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.RecycleBinDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.SpeedDialDao
import com.jaydippatel.liveweather.contactModule.data.local.entity.BlockedCallNumberEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.CachedContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.QuickCallResponseEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.RecycledContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.SpeedDialEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface ContactLocalDataSource {
    fun observeContacts(): Flow<List<CachedContactEntity>>
    fun observeFavoriteContacts(): Flow<List<CachedContactEntity>>
    suspend fun getAllContacts(): List<CachedContactEntity>
    suspend fun getContactById(contactId: Long): CachedContactEntity?
    suspend fun searchContacts(query: String): List<CachedContactEntity>
    suspend fun replaceAllContacts(contacts: List<CachedContactEntity>)
    suspend fun upsertContacts(contacts: List<CachedContactEntity>)
    suspend fun setFavorite(contactId: Long, isFavorite: Boolean)
    suspend fun deleteContactById(contactId: Long)

    fun observeSpeedDials(): Flow<List<SpeedDialEntity>>
    suspend fun getSpeedDial(key: Int): SpeedDialEntity?
    suspend fun upsertSpeedDial(entry: SpeedDialEntity)
    suspend fun deleteSpeedDial(key: Int)

    fun observeRecycledContacts(): Flow<List<RecycledContactEntity>>
    suspend fun getRecycledContactById(id: String): RecycledContactEntity?
    suspend fun upsertRecycledContact(entity: RecycledContactEntity)
    suspend fun deleteRecycledContact(id: String)
    suspend fun clearRecycleBin()
    suspend fun purgeRecycledOlderThan(cutoffMillis: Long): Int

    fun observeBlockedNumbers(): Flow<List<BlockedCallNumberEntity>>
    suspend fun isBlocked(normalizedNumber: String): Boolean
    suspend fun upsertBlockedNumber(entity: BlockedCallNumberEntity)
    suspend fun deleteBlockedNumber(normalizedNumber: String)

    fun observeCustomQuickResponses(): Flow<List<QuickCallResponseEntity>>
    suspend fun getQuickResponseById(id: String): QuickCallResponseEntity?
    suspend fun existsQuickResponse(normalizedText: String): Boolean
    suspend fun insertQuickResponse(entity: QuickCallResponseEntity)
    suspend fun deleteQuickResponse(id: String)
}

@Singleton
class RoomContactLocalDataSource @Inject constructor(
    private val contactDao: ContactDao,
    private val speedDialDao: SpeedDialDao,
    private val recycleBinDao: RecycleBinDao,
    private val blockedCallNumberDao: BlockedCallNumberDao,
    private val quickCallResponseDao: QuickCallResponseDao
) : ContactLocalDataSource {

    override fun observeContacts(): Flow<List<CachedContactEntity>> = contactDao.observeContacts()
    override fun observeFavoriteContacts(): Flow<List<CachedContactEntity>> = contactDao.observeFavoriteContacts()
    override suspend fun getAllContacts(): List<CachedContactEntity> = contactDao.getAllContacts()
    override suspend fun getContactById(contactId: Long): CachedContactEntity? = contactDao.getContactById(contactId)
    override suspend fun searchContacts(query: String): List<CachedContactEntity> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val escaped = trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        val isPhoneQuery = trimmed.none { it.isLetter() }
        val normalizedDigits = if (isPhoneQuery) {
            val digits = trimmed.filter { it.isDigit() }
            if (digits.length > 10) digits.takeLast(10) else digits
        } else {
            ""
        }
        return contactDao.searchContactsForUnified(
            escapedQuery = escaped,
            digits = normalizedDigits,
            candidateLimit = 200
        )
    }
    override suspend fun replaceAllContacts(contacts: List<CachedContactEntity>) = contactDao.replaceAll(contacts)
    override suspend fun upsertContacts(contacts: List<CachedContactEntity>) = contactDao.upsertContacts(contacts)
    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) = contactDao.setFavorite(contactId, isFavorite)
    override suspend fun deleteContactById(contactId: Long) = contactDao.deleteById(contactId)

    override fun observeSpeedDials(): Flow<List<SpeedDialEntity>> = speedDialDao.observeSpeedDials()
    override suspend fun getSpeedDial(key: Int): SpeedDialEntity? = speedDialDao.getSpeedDial(key)
    override suspend fun upsertSpeedDial(entry: SpeedDialEntity) = speedDialDao.upsert(entry)
    override suspend fun deleteSpeedDial(key: Int) = speedDialDao.delete(key)

    override fun observeRecycledContacts(): Flow<List<RecycledContactEntity>> = recycleBinDao.observeRecycledContacts()
    override suspend fun getRecycledContactById(id: String): RecycledContactEntity? = recycleBinDao.getById(id)
    override suspend fun upsertRecycledContact(entity: RecycledContactEntity) = recycleBinDao.upsert(entity)
    override suspend fun deleteRecycledContact(id: String) = recycleBinDao.deleteById(id)
    override suspend fun clearRecycleBin() = recycleBinDao.clearAll()
    override suspend fun purgeRecycledOlderThan(cutoffMillis: Long): Int = recycleBinDao.purgeOlderThan(cutoffMillis)

    override fun observeBlockedNumbers(): Flow<List<BlockedCallNumberEntity>> = blockedCallNumberDao.observeBlockedNumbers()
    override suspend fun isBlocked(normalizedNumber: String): Boolean = blockedCallNumberDao.isBlocked(normalizedNumber)
    override suspend fun upsertBlockedNumber(entity: BlockedCallNumberEntity) = blockedCallNumberDao.upsert(entity)
    override suspend fun deleteBlockedNumber(normalizedNumber: String) = blockedCallNumberDao.delete(normalizedNumber)

    override fun observeCustomQuickResponses(): Flow<List<QuickCallResponseEntity>> = quickCallResponseDao.observeCustomQuickResponses()
    override suspend fun getQuickResponseById(id: String): QuickCallResponseEntity? = quickCallResponseDao.getById(id)
    override suspend fun existsQuickResponse(normalizedText: String): Boolean = quickCallResponseDao.existsByNormalizedText(normalizedText)
    override suspend fun insertQuickResponse(entity: QuickCallResponseEntity) = quickCallResponseDao.insert(entity)
    override suspend fun deleteQuickResponse(id: String) = quickCallResponseDao.deleteById(id)
}
