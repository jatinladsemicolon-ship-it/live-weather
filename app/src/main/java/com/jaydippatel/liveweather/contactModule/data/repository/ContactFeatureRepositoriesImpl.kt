package com.jaydippatel.liveweather.contactModule.data.repository

import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactIdGenerator
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.ContactTimeProvider
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.data.datasource.ContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.data.local.entity.BlockedCallNumberEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.RecycledContactEntity
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactMappers.toDomain
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactMappers.toEntity
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.model.RecycledContact
import com.jaydippatel.liveweather.contactModule.domain.model.SpeedDialEntry
import com.jaydippatel.liveweather.contactModule.domain.repository.CallBlockRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.RecycleBinRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.SpeedDialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpeedDialRepositoryImpl @Inject constructor(
    private val localDataSource: ContactLocalDataSource,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : SpeedDialRepository {

    override fun observeSpeedDials(): Flow<List<SpeedDialEntry>> =
        localDataSource.observeSpeedDials()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun getSpeedDial(key: Int): SpeedDialEntry? =
        withContext(dispatchers.io) {
            localDataSource.getSpeedDial(key)?.toDomain()
        }

    override suspend fun assignSpeedDial(entry: SpeedDialEntry): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.upsertSpeedDial(entry.toEntity())
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun removeSpeedDial(key: Int): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteSpeedDial(key)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }
}

@Singleton
class RecycleBinRepositoryImpl @Inject constructor(
    private val localDataSource: ContactLocalDataSource,
    private val contactRepository: ContactRepository,
    private val idGenerator: ContactIdGenerator,
    private val timeProvider: ContactTimeProvider,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : RecycleBinRepository {

    override fun observeRecycledContacts(): Flow<List<RecycledContact>> =
        localDataSource.observeRecycledContacts()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun moveToRecycleBin(contact: Contact): ContactResult<RecycledContact> =
        withContext(dispatchers.io) {
            runCatching {
                val entity = RecycledContactEntity(
                    id = idGenerator.generateId(),
                    originalContactId = contact.id,
                    name = contact.name,
                    phoneNumber = contact.phoneNumber,
                    phoneNumber2 = contact.phoneNumber2,
                    email = contact.email,
                    photoUri = contact.photoUri,
                    storageLocation = contact.storageLocation,
                    isFavorite = contact.isFavorite,
                    company = contact.company,
                    jobTitle = contact.jobTitle,
                    notes = contact.notes,
                    deletedAtMillis = timeProvider.nowMillis()
                )
                localDataSource.upsertRecycledContact(entity)
                ContactResult.Success(entity.toDomain())
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun restoreFromRecycleBin(id: String): ContactResult<Contact> =
        withContext(dispatchers.io) {
            runCatching {
                val recycled = localDataSource.getRecycledContactById(id)
                    ?: return@withContext ContactResult.Error(ContactError.NotFound)
                val restoredResult = contactRepository.saveContact(
                    recycled.toDomain().contact.copy(id = null)
                )
                if (restoredResult is ContactResult.Success) {
                    localDataSource.deleteRecycledContact(id)
                }
                restoredResult
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deletePermanently(id: String): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteRecycledContact(id)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun clearRecycleBin(): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.clearRecycleBin()
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun purgeExpired(cutoffMillis: Long): ContactResult<Int> =
        withContext(dispatchers.io) {
            runCatching {
                ContactResult.Success(localDataSource.purgeRecycledOlderThan(cutoffMillis))
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }
}

@Singleton
class CallBlockRepositoryImpl @Inject constructor(
    private val localDataSource: ContactLocalDataSource,
    private val timeProvider: ContactTimeProvider,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : CallBlockRepository {

    override fun observeBlockedNumbers(): Flow<List<BlockedCallNumber>> =
        localDataSource.observeBlockedNumbers()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun isBlocked(number: String): Boolean =
        withContext(dispatchers.io) {
            val normalized = PhoneNumberNormalizer.normalize(number)
            if (normalized.isEmpty()) return@withContext false
            localDataSource.isBlocked(normalized)
        }

    override suspend fun blockNumber(number: String, contactName: String?): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val normalized = PhoneNumberNormalizer.normalize(number)
                localDataSource.upsertBlockedNumber(
                    BlockedCallNumberEntity(
                        normalizedNumber = normalized,
                        displayNumber = number,
                        contactName = contactName,
                        blockedAtMillis = timeProvider.nowMillis()
                    )
                )
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun unblockNumber(number: String): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteBlockedNumber(PhoneNumberNormalizer.normalize(number))
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }
}
