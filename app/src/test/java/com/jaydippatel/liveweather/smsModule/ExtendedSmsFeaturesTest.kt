package com.jaydippatel.liveweather.smsModule

import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.repository.AfterCallReminderRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.BlockedNumberRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.ConversationRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.GroupRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSyncRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.PrivateVaultRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.QuickMessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.ScheduledMessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.telephony.TelephonyMmsPart
import com.jaydippatel.liveweather.smsModule.data.telephony.TelephonyMmsRecord
import com.jaydippatel.liveweather.smsModule.domain.model.ConversationType
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSettings
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSwipeAction
import com.jaydippatel.liveweather.smsModule.domain.usecase.AddBlockedKeywordUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.AddQuickMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ArchiveConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.CheckCanReplyUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ClearVaultPinUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.CreateAfterCallReminderUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.CreateGroupUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteAfterCallReminderUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteQuickMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.HandleIncomingSmsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationReadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationUnreadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveAfterCallRemindersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveQuickMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveSmsSettingsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.PurgeOldTrashedConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendGroupMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetConversationPrivateUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetPrivatePinUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetSecurityQuestionUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMmsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UpdateSmsSettingsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.VerifyPrivatePinUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.VerifySecurityAnswerUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.PinConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RestoreConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ScheduleMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SearchMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.StarMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UnblockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.validation.OtpExtractor
import com.jaydippatel.liveweather.smsModule.domain.validation.SenderReplyabilityChecker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExtendedSmsFeaturesTest {

    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var localDataSource: FakeSmsLocalDataSource
    private lateinit var telephonyDataSource: FakeSmsTelephonyDataSource
    private lateinit var conversationRepository: ConversationRepositoryImpl
    private lateinit var messageRepository: MessageRepositoryImpl
    private lateinit var blockedRepository: BlockedNumberRepositoryImpl
    private lateinit var scheduledRepository: ScheduledMessageRepositoryImpl
    private val otpExtractor = OtpExtractor()

    @Before
    fun setUp() {
        timeProvider = FakeTimeProvider(5_000_000L)
        localDataSource = FakeSmsLocalDataSource()
        telephonyDataSource = FakeSmsTelephonyDataSource()
        val dispatchers = FakeDispatcherProvider()
        val errorMapper = SmsErrorMapper()

        conversationRepository = ConversationRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            replyabilityChecker = SenderReplyabilityChecker(),
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
        messageRepository = MessageRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            contactLookupRepository = FakeContactLookupRepository(),
            idGenerator = FakeIdGenerator(),
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
        blockedRepository = BlockedNumberRepositoryImpl(
            localDataSource = localDataSource,
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
        scheduledRepository = ScheduledMessageRepositoryImpl(
            localDataSource = localDataSource,
            idGenerator = FakeIdGenerator(),
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
    }

    @Test
    fun `otp extractor detects verification codes and ignores non-otp text`() {
        assertEquals("482910", otpExtractor.extractOtp("Your verification code is 482910. Valid for 5 min."))
        assertEquals("7319", otpExtractor.extractOtp("OTP: 7319 for login"))
        assertNull(otpExtractor.extractOtp("Meet me at 2026 near gate 4"))
    }

    @Test
    fun `archive pin trash and restore move conversations across streams`() = runBlocking {
        localDataSource.upsertConversations(
            conversations = listOf(
                ConversationEntity("1", ConversationType.DIRECT.name, "Alice", 0, null, 100L),
                ConversationEntity("2", ConversationType.DIRECT.name, "Bob", 0, null, 200L)
            ),
            participants = emptyList(),
            refs = emptyList()
        )

        val pinUseCase = PinConversationUseCase(conversationRepository)
        val archiveUseCase = ArchiveConversationUseCase(conversationRepository)
        val trashUseCase = TrashConversationUseCase(conversationRepository)
        val restoreUseCase = RestoreConversationUseCase(conversationRepository)

        pinUseCase("1", true)
        assertEquals("1", conversationRepository.observeConversations().first().first().id)

        archiveUseCase("1", true)
        assertEquals(listOf("2"), conversationRepository.observeConversations().first().map { it.id })
        assertEquals(listOf("1"), conversationRepository.observeArchivedConversations().first().map { it.id })

        trashUseCase("2")
        assertTrue(conversationRepository.observeConversations().first().isEmpty())
        assertEquals(listOf("2"), conversationRepository.observeTrashedConversations().first().map { it.id })

        restoreUseCase("2")
        assertEquals(listOf("2"), conversationRepository.observeConversations().first().map { it.id })
    }

    @Test
    fun `star and search messages work across local store`() = runBlocking {
        val msg = (messageRepository.createOutgoingMessage(
            conversationId = "10",
            recipientAddress = "+15551111",
            body = "Flight ticket confirmed",
            type = MessageType.TEXT,
            attachments = emptyList()
        ) as SmsResult.Success).data

        val starUseCase = StarMessageUseCase(messageRepository)
        val searchUseCase = SearchMessagesUseCase(messageRepository)

        starUseCase(msg.id, true)
        assertEquals(1, messageRepository.observeStarredMessages().first().size)

        val searchResult = searchUseCase("ticket") as SmsResult.Success
        assertEquals(1, searchResult.data.size)
        assertEquals(msg.id, searchResult.data.first().id)
    }

    @Test
    fun `block and unblock normalize phone numbers`() = runBlocking {
        val blockUseCase = BlockNumberUseCase(blockedRepository)
        val unblockUseCase = UnblockNumberUseCase(blockedRepository)

        blockUseCase("+1 (555) 123-4567", "Spammer")
        assertTrue(blockedRepository.isBlocked("5551234567"))
        assertEquals(1, blockedRepository.observeBlockedNumbers().first().size)

        unblockUseCase("555-123-4567")
        assertFalse(blockedRepository.isBlocked("+15551234567"))
    }

    @Test
    fun `schedule message returns due items and marks dispatched`() = runBlocking {
        val scheduleUseCase = ScheduleMessageUseCase(scheduledRepository)
        val created = (scheduleUseCase(
            conversationId = "10",
            recipientAddress = "+15551111",
            body = "Happy Birthday!",
            scheduledAtMillis = 6_000_000L
        ) as SmsResult.Success).data

        assertTrue(scheduledRepository.getDueScheduledMessages(5_500_000L).isEmpty())
        val due = scheduledRepository.getDueScheduledMessages(6_000_000L)
        assertEquals(1, due.size)
        assertEquals(created.id, due.first().id)

        scheduledRepository.markScheduledDispatched(created.id)
        assertTrue(scheduledRepository.getDueScheduledMessages(6_500_000L).isEmpty())
    }

    @Test
    fun `handle incoming sms skips blocked sender and saves unblocked sender`() = runBlocking {
        val handleIncoming = com.jaydippatel.liveweather.smsModule.domain.usecase.HandleIncomingSmsUseCase(
            blockedNumberRepository = blockedRepository,
            messageRepository = messageRepository
        )
        blockedRepository.blockNumber("+15559999", "Spam")

        val blockedResult = handleIncoming("77", "+15559999", "Spam offer", 1000L, false)
        assertEquals(SmsResult.Success(null), blockedResult)

        val allowedResult = handleIncoming("78", "+15558888", "Hello!", 2000L, true)
        assertTrue(allowedResult is SmsResult.Success)
        val saved = (allowedResult as SmsResult.Success).data!!
        assertEquals("78", saved.conversationId)
        assertEquals("Hello!", saved.message.body)
    }

    @Test
    fun `quick reply exposes defaults, prevents duplicates and default deletion, allows custom add and delete`() = runBlocking {
        val quickRepo = QuickMessageRepositoryImpl(
            localDataSource = localDataSource,
            idGenerator = FakeIdGenerator(),
            timeProvider = timeProvider,
            errorMapper = SmsErrorMapper(),
            dispatchers = FakeDispatcherProvider()
        )
        val observeQuick = ObserveQuickMessagesUseCase(quickRepo)
        val addQuick = AddQuickMessageUseCase(quickRepo)
        val deleteQuick = DeleteQuickMessageUseCase(quickRepo)

        val initial = observeQuick().first()
        assertEquals(SmsConstants.DEFAULT_QUICK_MESSAGES.size, initial.size)
        assertTrue(initial.none { it.canDelete })

        // Reject blank
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT)),
            addQuick("   ")
        )
        // Reject case-insensitive duplicate of default
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.DUPLICATE_ENTRY)),
            addQuick("on the way.")
        )
        // Cannot delete default
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.CANNOT_DELETE_DEFAULT)),
            deleteQuick(initial.first().id)
        )

        // Add custom quick message
        val added = (addQuick("In a meeting, text me.") as SmsResult.Success).data
        assertTrue(added.canDelete)
        assertEquals(SmsConstants.DEFAULT_QUICK_MESSAGES.size + 1, observeQuick().first().size)

        // Reject duplicate of custom
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.DUPLICATE_ENTRY)),
            addQuick("in a meeting, text me.")
        )

        // Delete custom
        assertTrue(deleteQuick(added.id) is SmsResult.Success)
        assertEquals(SmsConstants.DEFAULT_QUICK_MESSAGES.size, observeQuick().first().size)
    }

    @Test
    fun `keyword blocking filters incoming sms`() = runBlocking {
        val addKeyword = AddBlockedKeywordUseCase(blockedRepository)
        val handleIncoming = HandleIncomingSmsUseCase(blockedRepository, messageRepository)

        addKeyword("WIN PRIZE")
        assertTrue(blockedRepository.isKeywordBlocked("Click here to win prize now!"))
        assertEquals(
            SmsResult.Success(null),
            handleIncoming("99", "+15557777", "You can WIN PRIZE today", 1000L, false)
        )
    }

    @Test
    fun `private vault hashes pin, verifies security answer, and isolates private conversations`() = runBlocking {
        val vaultRepo = PrivateVaultRepositoryImpl(
            localDataSource = localDataSource,
            errorMapper = SmsErrorMapper(),
            dispatchers = FakeDispatcherProvider()
        )
        val setPin = SetPrivatePinUseCase(vaultRepo)
        val verifyPin = VerifyPrivatePinUseCase(vaultRepo)
        val setSecQ = SetSecurityQuestionUseCase(vaultRepo)
        val verifySecA = VerifySecurityAnswerUseCase(vaultRepo)
        val setPrivate = SetConversationPrivateUseCase(conversationRepository)

        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.INVALID_PIN)),
            setPin("12")
        )
        assertTrue(setPin("2580") is SmsResult.Success)
        assertEquals(SmsResult.Success(true), verifyPin("2580"))
        assertEquals(SmsResult.Success(false), verifyPin("1111"))

        assertTrue(setSecQ("Pet name?", "Rex") is SmsResult.Success)
        assertEquals(SmsResult.Success(true), verifySecA("rex"))

        localDataSource.upsertConversations(
            conversations = listOf(ConversationEntity("50", ConversationType.DIRECT.name, "Secret", 0, null, 100L)),
            participants = emptyList(),
            refs = emptyList()
        )
        setPrivate("50", true)
        assertTrue(conversationRepository.observeConversations().first().isEmpty())
        assertEquals(listOf("50"), conversationRepository.observePrivateConversations().first().map { it.id })

        val clearPin = ClearVaultPinUseCase(vaultRepo)
        assertTrue(clearPin() is SmsResult.Success)
        assertEquals(SmsResult.Success(false), verifyPin("2580"))
    }

    @Test
    fun `group repository creates group and dispatches to all members`() = runBlocking {
        val groupRepo = GroupRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            idGenerator = FakeIdGenerator(),
            timeProvider = timeProvider,
            errorMapper = SmsErrorMapper(),
            dispatchers = FakeDispatcherProvider()
        )
        val createGroup = CreateGroupUseCase(groupRepo)
        val sendGroup = SendGroupMessageUseCase(groupRepo)

        val created = (createGroup(
            "Family",
            listOf(
                SmsGroupMember("m1", "", "Mom", "+15551001"),
                SmsGroupMember("m2", "", "Dad", "+15551002")
            )
        ) as SmsResult.Success).data

        val sent = sendGroup(created.id, "Dinner at 8!")
        assertTrue(sent is SmsResult.Success)
        assertEquals(2, telephonyDataSource.sentCalls.size)
        assertEquals("group_${created.id}", (sent as SmsResult.Success).data.conversationId)
    }

    @Test
    fun `mms sync imports media attachments and trash purge removes old items`() = runBlocking {
        val syncRepo = MessageSyncRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            timeProvider = timeProvider,
            errorMapper = SmsErrorMapper(),
            dispatchers = FakeDispatcherProvider()
        )
        telephonyDataSource.providerMms.add(
            TelephonyMmsRecord(
                providerId = 77L,
                threadId = 12L,
                address = "+15554321",
                timestampMillis = 9_000L,
                isRead = false,
                isIncoming = true,
                parts = listOf(
                    TelephonyMmsPart(1L, "text/plain", "Photo!", "content://mms/part/1"),
                    TelephonyMmsPart(2L, "image/jpeg", null, "content://mms/part/2")
                )
            )
        )
        val syncMms = SyncMmsUseCase(syncRepo)
        val summary = (syncMms() as SmsResult.Success).data
        assertEquals(1, summary.importedCount)
        val imported = localDataSource.getMessageById("mms_77")!!
        assertEquals(MessageType.IMAGE.name, imported.message.type)
        assertEquals(1, imported.attachments.size)

        localDataSource.upsertConversations(
            conversations = listOf(
                ConversationEntity("old_trash", ConversationType.DIRECT.name, "Old", 0, null, 100L, isTrashed = true, trashedAtMillis = 100L),
                ConversationEntity("new_trash", ConversationType.DIRECT.name, "New", 0, null, 900L, isTrashed = true, trashedAtMillis = 900L)
            ),
            participants = emptyList(),
            refs = emptyList()
        )
        val purgeUseCase = PurgeOldTrashedConversationsUseCase(conversationRepository)
        val purged = (purgeUseCase(500L) as SmsResult.Success).data
        assertEquals(1, purged)
        assertEquals(listOf("new_trash"), conversationRepository.observeTrashedConversations().first().map { it.id })
    }

    @Test
    fun `mark conversation read and unread update unread count and telephony state`() = runBlocking {
        val handleIncoming = HandleIncomingSmsUseCase(blockedRepository, messageRepository)
        val markRead = MarkConversationReadUseCase(conversationRepository)
        val markUnread = MarkConversationUnreadUseCase(conversationRepository)

        handleIncoming("88", "+15551234", "Hey there", 1000L, true)
        assertEquals(1, conversationRepository.observeConversations().first().first().unreadCount)

        assertTrue(markRead("88") is SmsResult.Success)
        assertEquals(0, conversationRepository.observeConversations().first().first().unreadCount)
        assertTrue(telephonyDataSource.readThreads.contains(88L))

        assertTrue(markUnread("88") is SmsResult.Success)
        assertEquals(1, conversationRepository.observeConversations().first().first().unreadCount)
        assertFalse(telephonyDataSource.readThreads.contains(88L))
        assertTrue(markUnread(" ") is SmsResult.Error)
    }

    @Test
    fun `sms settings observe update and reset to defaults`() = runBlocking {
        val settingsRepo = FakeSmsSettingsRepository()
        val observeSettings = ObserveSmsSettingsUseCase(settingsRepo)
        val updateSettings = UpdateSmsSettingsUseCase(settingsRepo)

        assertEquals(SmsSettings(), observeSettings().first())

        updateSettings.setQuickOtpEnabled(false)
        updateSettings.setDeliveryReportsEnabled(true)
        updateSettings.setSwipeLeftAction(SmsSwipeAction.MARK_READ)
        updateSettings.setSwipeRightAction(SmsSwipeAction.NONE)

        val updated = observeSettings().first()
        assertFalse(updated.quickOtpEnabled)
        assertTrue(updated.deliveryReportsEnabled)
        assertEquals(SmsSwipeAction.MARK_READ, updated.swipeLeftAction)
        assertEquals(SmsSwipeAction.NONE, updated.swipeRightAction)

        updateSettings.resetToDefaults()
        assertEquals(SmsSettings(), observeSettings().first())
    }

    @Test
    fun `sender replyability detects alphanumeric short codes and allows normal phone numbers`() {
        val checkCanReply = CheckCanReplyUseCase(SenderReplyabilityChecker())
        assertFalse(checkCanReply("AD-HDFCBK"))
        assertFalse(checkCanReply("57575"))
        assertFalse(checkCanReply("57575-01"))
        assertFalse(checkCanReply("NOREPLY"))
        assertTrue(checkCanReply("+15551234567"))
        assertTrue(checkCanReply("+91 98765 43210"))
    }

    @Test
    fun `after call reminder creates observes triggers and deletes reminders`() = runBlocking {
        val reminderRepo = AfterCallReminderRepositoryImpl(
            localDataSource = localDataSource,
            idGenerator = FakeIdGenerator(),
            timeProvider = timeProvider,
            errorMapper = SmsErrorMapper(),
            dispatchers = FakeDispatcherProvider()
        )
        val observe = ObserveAfterCallRemindersUseCase(reminderRepo)
        val create = CreateAfterCallReminderUseCase(reminderRepo)
        val delete = DeleteAfterCallReminderUseCase(reminderRepo)

        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT)),
            create("+15551234", "   ", 9_000_000L)
        )

        val created = (create("+15551234", "Call back with quote", 9_000_000L) as SmsResult.Success).data
        assertEquals(1, observe().first().size)

        reminderRepo.markTriggered(created.id)
        assertTrue(observe().first().isEmpty())

        val second = (create("+15559999", "Send invoice", 9_500_000L) as SmsResult.Success).data
        assertTrue(delete(second.id) is SmsResult.Success)
        assertTrue(observe().first().isEmpty())
    }
}
