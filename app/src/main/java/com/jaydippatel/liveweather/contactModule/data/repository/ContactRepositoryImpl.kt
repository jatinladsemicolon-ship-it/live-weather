package com.jaydippatel.liveweather.contactModule.data.repository

import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.data.datasource.ContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactMappers.toDomain
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactMappers.toEntity
import com.jaydippatel.liveweather.contactModule.data.provider.ContactsProviderDataSource
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactRepositoryImpl @Inject constructor(
    private val localDataSource: ContactLocalDataSource,
    private val providerDataSource: ContactsProviderDataSource,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : ContactRepository {

    override fun observeContacts(): Flow<List<Contact>> =
        localDataSource.observeContacts()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeFavoriteContacts(): Flow<List<Contact>> =
        localDataSource.observeFavoriteContacts()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun syncContacts(force: Boolean): ContactResult<List<Contact>> =
        withContext(dispatchers.io) {
            runCatching {
                if (!force) {
                    val cached = localDataSource.getAllContacts()
                    if (cached.isNotEmpty()) {
                        return@withContext ContactResult.Success(cached.map { it.toDomain() })
                    }
                }
                val fetched = providerDataSource.fetchAllContacts()
                val entities = fetched.mapNotNull { it.toEntity() }
                localDataSource.replaceAllContacts(entities)
                ContactResult.Success(fetched)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun searchContacts(query: String): ContactResult<List<Contact>> =
        withContext(dispatchers.io) {
            runCatching {
                val results = localDataSource.searchContacts(query).map { it.toDomain() }
                ContactResult.Success(results)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun getContactById(contactId: Long): ContactResult<Contact> =
        withContext(dispatchers.io) {
            runCatching {
                val found = localDataSource.getContactById(contactId)
                    ?: return@withContext ContactResult.Error(ContactError.NotFound)
                ContactResult.Success(found.toDomain())
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun isNumberSaved(number: String): Boolean =
        withContext(dispatchers.io) {
            providerDataSource.isNumberSaved(number)
        }

    override suspend fun saveContact(contact: Contact): ContactResult<Contact> =
        withContext(dispatchers.io) {
            runCatching {
                val saved = if (contact.id == null) {
                    providerDataSource.insertContact(contact)
                } else {
                    providerDataSource.updateContact(contact)
                }
                saved.toEntity()?.let { localDataSource.upsertContacts(listOf(it)) }
                ContactResult.Success(saved)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deleteContact(contactId: Long): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                providerDataSource.deleteContact(contactId)
                localDataSource.deleteContactById(contactId)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun toggleFavorite(contactId: Long, isFavorite: Boolean): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                providerDataSource.setFavorite(contactId, isFavorite)
                localDataSource.setFavorite(contactId, isFavorite)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }
}
