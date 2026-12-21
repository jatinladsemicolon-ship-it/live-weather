package com.jaydippatel.liveweather.contactModule

import com.jaydippatel.liveweather.contactModule.core.ContactConstants
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.ContactValidationFailureReason
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.data.repository.CallBlockRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.CallLogRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.ContactRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.QuickResponseRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.RecycleBinRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.SpeedDialRepositoryImpl
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.model.SpeedDialEntry
import com.jaydippatel.liveweather.contactModule.domain.usecase.AddQuickResponseUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.AssignSpeedDialUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.BlockCallNumberUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DeleteQuickResponseUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.MoveContactToBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveQuickResponsesUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.RestoreContactFromBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SaveContactUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ScreenIncomingCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SyncContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.validation.ContactValidator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContactValidationAndUseCaseTest {

    private lateinit var validator: ContactValidator
    private lateinit var timeProvider: FakeContactTimeProvider
    private lateinit var localDataSource: FakeContactLocalDataSource
    private lateinit var contactsProvider: FakeContactsProviderDataSource
    private lateinit var callLogProvider: FakeCallLogProviderDataSource
    private lateinit var settingsRepository: FakeDialerSettingsRepository
    private lateinit var contactRepository: ContactRepositoryImpl
    private lateinit var callLogRepository: CallLogRepositoryImpl
    private lateinit var speedDialRepository: SpeedDialRepositoryImpl
    private lateinit var recycleBinRepository: RecycleBinRepositoryImpl
    private lateinit var callBlockRepository: CallBlockRepositoryImpl
    private lateinit var quickResponseRepository: QuickResponseRepositoryImpl

    @Before
    fun setUp() {
        validator = ContactValidator()
        timeProvider = FakeContactTimeProvider(10_000L)
        localDataSource = FakeContactLocalDataSource()
        contactsProvider = FakeContactsProviderDataSource()
        callLogProvider = FakeCallLogProviderDataSource()
        settingsRepository = FakeDialerSettingsRepository()
        val dispatchers = FakeContactDispatcherProvider()
        val errorMapper = ContactErrorMapper()
        val idGenerator = FakeContactIdGenerator()

        contactRepository = ContactRepositoryImpl(localDataSource, contactsProvider, errorMapper, dispatchers)
        callLogRepository = CallLogRepositoryImpl(callLogProvider, errorMapper, dispatchers)
        speedDialRepository = SpeedDialRepositoryImpl(localDataSource, errorMapper, dispatchers)
        recycleBinRepository = RecycleBinRepositoryImpl(localDataSource, contactRepository, idGenerator, timeProvider, errorMapper, dispatchers)
        callBlockRepository = CallBlockRepositoryImpl(localDataSource, timeProvider, errorMapper, dispatchers)
        quickResponseRepository = QuickResponseRepositoryImpl(localDataSource, idGenerator, timeProvider, errorMapper, dispatchers)
    }

    @Test
    fun `validator rejects blank name or phone and invalid speed dial key`() {
        assertEquals(
            ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.EMPTY_NAME)),
            validator.validateContact(Contact(name = " ", phoneNumber = "12345"))
        )
        assertEquals(
            ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.EMPTY_PHONE_NUMBER)),
            validator.validateContact(Contact(name = "Alice", phoneNumber = ""))
        )
        assertEquals(
            ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.INVALID_SPEED_DIAL_KEY)),
            validator.validateSpeedDial(0, "12345")
        )
    }

    @Test
    fun `save sync and move to recycle bin then restore contact`() = runBlocking {
        val save = SaveContactUseCase(contactRepository, validator)
        val sync = SyncContactsUseCase(contactRepository)
        val moveToBin = MoveContactToBinUseCase(contactRepository, recycleBinRepository)
        val restore = RestoreContactFromBinUseCase(recycleBinRepository)

        val saved = (save(Contact(name = "Alice", phoneNumber = "+15551234")) as ContactResult.Success).data
        assertEquals(1, (sync() as ContactResult.Success).data.size)

        val recycled = (moveToBin(saved) as ContactResult.Success).data
        assertTrue(localDataSource.getAllContacts().isEmpty())
        assertEquals(1, recycleBinRepository.observeRecycledContacts().first().size)

        val restored = (restore(recycled.id) as ContactResult.Success).data
        assertEquals("Alice", restored.name)
        assertTrue(recycleBinRepository.observeRecycledContacts().first().isEmpty())
    }

    @Test
    fun `speed dial assigns and observes entries`() = runBlocking {
        val assign = AssignSpeedDialUseCase(speedDialRepository, validator)
        assertTrue(assign(SpeedDialEntry(2, "Mom", "+15559999")) is ContactResult.Success)
        assertEquals("Mom", speedDialRepository.observeSpeedDials().first().first().name)
    }

    @Test
    fun `screen incoming call blocks explicit number and unknown numbers when enabled`() = runBlocking {
        val block = BlockCallNumberUseCase(callBlockRepository)
        val screen = ScreenIncomingCallUseCase(callBlockRepository, contactRepository, settingsRepository)

        contactsProvider.systemContacts.add(Contact(id = 1L, name = "Saved", phoneNumber = "+15550001"))
        block("+1 (555) 222-3333", "Spam")

        assertTrue(screen("5552223333"))
        assertFalse(screen("5550001"))
        assertFalse(screen("5559999"))

        settingsRepository.setBlockUnknownNumbers(true)
        assertTrue(screen("5559999"))
        assertFalse(screen("+15550001"))
    }

    @Test
    fun `quick responses prevent duplicates and default deletion`() = runBlocking {
        val observe = ObserveQuickResponsesUseCase(quickResponseRepository)
        val add = AddQuickResponseUseCase(quickResponseRepository)
        val delete = DeleteQuickResponseUseCase(quickResponseRepository)

        val defaults = observe().first()
        assertEquals(ContactConstants.DEFAULT_QUICK_RESPONSES.size, defaults.size)
        assertTrue(defaults.none { it.canDelete })

        assertEquals(
            ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.CANNOT_DELETE_DEFAULT)),
            delete(defaults.first().id)
        )
        assertEquals(
            ContactResult.Error(ContactError.ValidationError(ContactValidationFailureReason.DUPLICATE_ENTRY)),
            add("i'm on my way.")
        )

        val custom = (add("Driving, will call back.") as ContactResult.Success).data
        assertTrue(custom.canDelete)
        assertTrue(delete(custom.id) is ContactResult.Success)
    }
}
