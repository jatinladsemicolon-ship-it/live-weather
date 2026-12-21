package com.jaydippatel.liveweather.contactModule

import android.database.sqlite.SQLiteException
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.data.repository.CallLogRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.ContactRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.RecycleBinRepositoryImpl
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.usecase.ClearRecycleBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveDialerSettingsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.UpdateDialerSettingsUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContactRepositoryTest {

    private lateinit var localDataSource: FakeContactLocalDataSource
    private lateinit var contactsProvider: FakeContactsProviderDataSource
    private lateinit var callLogProvider: FakeCallLogProviderDataSource
    private lateinit var errorMapper: ContactErrorMapper
    private lateinit var contactRepository: ContactRepositoryImpl
    private lateinit var callLogRepository: CallLogRepositoryImpl
    private lateinit var recycleBinRepository: RecycleBinRepositoryImpl

    @Before
    fun setUp() {
        localDataSource = FakeContactLocalDataSource()
        contactsProvider = FakeContactsProviderDataSource()
        callLogProvider = FakeCallLogProviderDataSource()
        errorMapper = ContactErrorMapper()
        val dispatchers = FakeContactDispatcherProvider()

        contactRepository = ContactRepositoryImpl(localDataSource, contactsProvider, errorMapper, dispatchers)
        callLogRepository = CallLogRepositoryImpl(callLogProvider, errorMapper, dispatchers)
        recycleBinRepository = RecycleBinRepositoryImpl(
            localDataSource = localDataSource,
            contactRepository = contactRepository,
            idGenerator = FakeContactIdGenerator(),
            timeProvider = FakeContactTimeProvider(5_000L),
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
    }

    @Test
    fun `syncContacts maps SecurityException to PermissionDenied`() = runBlocking {
        contactsProvider.failure = SecurityException("READ_CONTACTS denied")
        val result = contactRepository.syncContacts(force = true)
        assertEquals(ContactResult.Error(ContactError.PermissionDenied), result)
    }

    @Test
    fun `callLogRepository filters by normalized number and marks missed read`() = runBlocking {
        callLogProvider.logs.addAll(
            listOf(
                CallLogEntry(1L, null, "Alice", "+1 (555) 111-2222", CallType.MISSED, 1000L),
                CallLogEntry(2L, null, "Bob", "+15553334444", CallType.OUTGOING, 2000L)
            )
        )

        val aliceLogs = (callLogRepository.getCallLogsForNumber("5551112222", 10) as ContactResult.Success).data
        assertEquals(1, aliceLogs.size)
        assertEquals(1L, aliceLogs.first().id)

        callLogRepository.markMissedCallsRead()
        assertTrue(callLogProvider.missedMarkedRead)
    }

    @Test
    fun `recycle bin purges expired contacts`() = runBlocking {
        recycleBinRepository.moveToRecycleBin(Contact(id = 1L, name = "Old", phoneNumber = "111"))
        val purged = (recycleBinRepository.purgeExpired(6_000L) as ContactResult.Success).data
        assertEquals(1, purged)
    }

    @Test
    fun `error mapper translates SQLiteException and IllegalStateException`() {
        assertTrue(errorMapper.map(SQLiteException("locked")) is ContactError.DatabaseError)
        assertTrue(errorMapper.map(IllegalStateException("bad")) is ContactError.ProviderError)
    }

    @Test
    fun `clearRecycleBin removes all bin entries and autoDeleteRecycleBin persists in settings`() = runBlocking {
        recycleBinRepository.moveToRecycleBin(Contact(id = 1L, name = "A", phoneNumber = "111"))
        recycleBinRepository.moveToRecycleBin(Contact(id = 2L, name = "B", phoneNumber = "222"))
        assertEquals(2, recycleBinRepository.observeRecycledContacts().first().size)

        val clearBin = ClearRecycleBinUseCase(recycleBinRepository)
        assertTrue(clearBin() is ContactResult.Success)
        assertTrue(recycleBinRepository.observeRecycledContacts().first().isEmpty())

        val settingsRepo = FakeDialerSettingsRepository()
        val observeSettings = ObserveDialerSettingsUseCase(settingsRepo)
        val updateSettings = UpdateDialerSettingsUseCase(settingsRepo)

        assertFalse(observeSettings().first().autoDeleteRecycleBin)
        assertTrue(updateSettings.setAutoDeleteRecycleBin(true) is ContactResult.Success)
        assertTrue(observeSettings().first().autoDeleteRecycleBin)
    }
}
