package com.jaydippatel.liveweather.smsModule

import android.database.sqlite.SQLiteException
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.repository.ConversationRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSenderImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSyncRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.telephony.TelephonySmsRecord
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.validation.SenderReplyabilityChecker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class SmsRepositoryTest {

    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var localDataSource: FakeSmsLocalDataSource
    private lateinit var telephonyDataSource: FakeSmsTelephonyDataSource
    private lateinit var connectivityObserver: FakeConnectivityObserver
    private lateinit var errorMapper: SmsErrorMapper
    private lateinit var messageRepository: MessageRepositoryImpl
    private lateinit var messageSender: MessageSenderImpl
    private lateinit var conversationRepository: ConversationRepositoryImpl
    private lateinit var syncRepository: MessageSyncRepositoryImpl

    @Before
    fun setUp() {
        timeProvider = FakeTimeProvider(2_000_000L)
        localDataSource = FakeSmsLocalDataSource()
        telephonyDataSource = FakeSmsTelephonyDataSource()
        connectivityObserver = FakeConnectivityObserver(true)
        errorMapper = SmsErrorMapper()
        val dispatchers = FakeDispatcherProvider()

        messageRepository = MessageRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            contactLookupRepository = FakeContactLookupRepository(),
            idGenerator = FakeIdGenerator(),
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
        messageSender = MessageSenderImpl(
            localDataSource = localDataSource,
            messageRepository = messageRepository,
            telephonyDataSource = telephonyDataSource,
            connectivityObserver = connectivityObserver,
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
        conversationRepository = ConversationRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            replyabilityChecker = SenderReplyabilityChecker(),
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
        syncRepository = MessageSyncRepositoryImpl(
            localDataSource = localDataSource,
            telephonyDataSource = telephonyDataSource,
            timeProvider = timeProvider,
            errorMapper = errorMapper,
            dispatchers = dispatchers
        )
    }

    @Test
    fun `offline send queues message and flushes when connectivity returns`() = runBlocking {
        connectivityObserver.state.value = false
        val created = (messageRepository.createOutgoingMessage(
            conversationId = "42",
            recipientAddress = "+15550000",
            body = "Offline hello",
            type = MessageType.TEXT,
            attachments = emptyList()
        ) as SmsResult.Success).data

        val offlineResult = messageSender.send(created)
        assertTrue(offlineResult is SmsResult.Success)
        assertEquals(MessageStatus.QUEUED, (offlineResult as SmsResult.Success).data.status)
        assertEquals(0, telephonyDataSource.sentCalls.size)

        connectivityObserver.state.value = true
        val flushed = messageSender.processPendingQueue()
        assertEquals(SmsResult.Success(1), flushed)
        assertEquals(1, telephonyDataSource.sentCalls.size)
        assertEquals(
            MessageStatus.SENT.name,
            localDataSource.getMessageById(created.id)?.message?.status
        )
    }

    @Test
    fun `loadOlderMessages fetches from telephony when cache exhausted and caches results`() = runBlocking {
        telephonyDataSource.providerMessages.addAll(
            listOf(
                TelephonySmsRecord(1L, 42L, "+15550000", "Old 1", 1000L, true, 1),
                TelephonySmsRecord(2L, 42L, "+15550000", "Old 2", 2000L, true, 1)
            )
        )

        val result = messageRepository.loadOlderMessages("42", beforeTimestampMillis = 5000L, limit = 10)
        assertTrue(result is SmsResult.Success)
        val loaded = (result as SmsResult.Success).data
        assertEquals(2, loaded.size)
        assertEquals("Old 2", loaded[0].body)
        assertEquals("Old 1", loaded[1].body)
    }

    @Test
    fun `sync deduplicates content and protects queued local messages`() = runBlocking {
        localDataSource.upsertMessages(
            messages = listOf(
                MessageEntity(
                    id = "sms_10",
                    localId = "local_q",
                    conversationId = "42",
                    senderId = "self",
                    recipientAddress = "+15550000",
                    body = "Still sending",
                    type = MessageType.TEXT.name,
                    status = MessageStatus.QUEUED.name,
                    attemptCount = 0,
                    lastAttemptAtMillis = null,
                    failureCode = null,
                    createdAtMillis = 3000L,
                    updatedAtMillis = 3000L,
                    isRead = true,
                    isIncoming = false
                )
            ),
            attachments = emptyList()
        )

        telephonyDataSource.providerMessages.addAll(
            listOf(
                TelephonySmsRecord(10L, 42L, "+15550000", "Still sending", 3000L, true, 2),
                TelephonySmsRecord(11L, 42L, "+15550000", "New incoming", 4000L, false, 1)
            )
        )

        val syncResult = syncRepository.sync(forceFull = false)
        assertTrue(syncResult is SmsResult.Success)
        val summary = (syncResult as SmsResult.Success).data
        assertEquals(1, summary.importedCount)
        assertEquals(0, summary.updatedCount)
        // Protected QUEUED status was NOT overwritten by sync
        assertEquals(MessageStatus.QUEUED.name, localDataSource.getMessageById("sms_10")?.message?.status)

        val conversations = conversationRepository.observeConversations().first()
        assertEquals(1, conversations.size)
        assertEquals(1, conversations.first().unreadCount)
    }

    @Test
    fun `error mapper translates security, sqlite, and io exceptions`() {
        assertEquals(SmsError.PermissionDenied, errorMapper.map(SecurityException("no perm")))
        assertTrue(errorMapper.map(SQLiteException("db locked")) is SmsError.DatabaseError)
        assertEquals(SmsError.NetworkUnavailable, errorMapper.map(IOException("timeout")))
    }
}
