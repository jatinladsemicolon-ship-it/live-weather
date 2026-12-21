package com.jaydippatel.liveweather.smsModule

import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.domain.model.Attachment
import com.jaydippatel.liveweather.smsModule.domain.model.DeliveryState
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.LoadOlderMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationReadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RetryMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.validation.MessageValidator
import com.jaydippatel.liveweather.smsModule.domain.validation.RetryPolicy
import com.jaydippatel.liveweather.smsModule.domain.validation.SenderReplyabilityChecker
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.repository.ConversationRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSenderImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSyncRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SmsValidationAndUseCaseTest {

    private lateinit var validator: MessageValidator
    private lateinit var retryPolicy: RetryPolicy
    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var localDataSource: FakeSmsLocalDataSource
    private lateinit var telephonyDataSource: FakeSmsTelephonyDataSource
    private lateinit var connectivityObserver: FakeConnectivityObserver
    private lateinit var messageRepository: MessageRepositoryImpl
    private lateinit var messageSender: MessageSenderImpl
    private lateinit var conversationRepository: ConversationRepositoryImpl
    private lateinit var syncRepository: MessageSyncRepositoryImpl

    @Before
    fun setUp() {
        validator = MessageValidator()
        retryPolicy = RetryPolicy()
        timeProvider = FakeTimeProvider(1_000_000L)
        localDataSource = FakeSmsLocalDataSource()
        telephonyDataSource = FakeSmsTelephonyDataSource()
        connectivityObserver = FakeConnectivityObserver(true)
        val dispatchers = FakeDispatcherProvider()
        val errorMapper = SmsErrorMapper()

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
    fun `validator rejects blank body without attachments`() {
        val result = validator.validateOutgoing("10", "+15551234", "   ", emptyList())
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT)),
            result
        )
    }

    @Test
    fun `validator rejects oversized attachment`() {
        val bigAttachment = Attachment(
            id = "att1",
            uri = "content://media/1",
            mimeType = "image/jpeg",
            sizeBytes = SmsConstants.MAX_ATTACHMENT_SIZE_BYTES + 1
        )
        val result = validator.validateOutgoing("10", "+15551234", "", listOf(bigAttachment))
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.ATTACHMENT_TOO_LARGE)),
            result
        )
    }

    @Test
    fun `retry policy enforces backoff and max attempts`() {
        val failedMsg = sampleMessage(
            status = MessageStatus.FAILED,
            attemptCount = 1,
            lastAttemptAtMillis = 1_000_000L
        )
        val tooSoon = retryPolicy.canRetry(failedMsg, 1_001_000L)
        assertTrue(tooSoon is SmsResult.Error)

        val eligible = retryPolicy.canRetry(
            failedMsg,
            1_000_000L + SmsConstants.RETRY_BASE_BACKOFF_MILLIS
        )
        assertTrue(eligible is SmsResult.Success)

        val exhausted = failedMsg.copy(
            deliveryState = DeliveryState(
                status = MessageStatus.FAILED,
                attemptCount = SmsConstants.MAX_RETRY_ATTEMPTS,
                lastAttemptAtMillis = 1_000_000L
            )
        )
        val exhaustedResult = retryPolicy.canRetry(exhausted, 2_000_000L)
        assertEquals(
            SmsResult.Error(SmsError.ValidationError(ValidationFailureReason.MAX_RETRIES_EXCEEDED)),
            exhaustedResult
        )
    }

    @Test
    fun `send message use case creates image message and marks sent`() = runBlocking {
        val sendUseCase = SendMessageUseCase(messageRepository, messageSender, validator)
        val attachment = Attachment(
            id = "att_img",
            uri = "content://media/2",
            mimeType = "image/png",
            sizeBytes = 1024L
        )

        val result = sendUseCase("10", "+15551234", "Check this out", listOf(attachment))
        assertTrue(result is SmsResult.Success)
        val sent = (result as SmsResult.Success).data
        assertEquals(MessageType.IMAGE, sent.type)
        assertEquals(MessageStatus.SENT, sent.status)
        assertEquals(1, telephonyDataSource.sentCalls.size)
    }

    @Test
    fun `retry message use case resends failed message after backoff`() = runBlocking {
        val sendUseCase = SendMessageUseCase(messageRepository, messageSender, validator)
        val retryUseCase = RetryMessageUseCase(messageRepository, messageSender, retryPolicy, timeProvider)

        telephonyDataSource.nextSendFailure = IllegalStateException("Radio off")
        val firstAttempt = sendUseCase("10", "+15551234", "Hello")
        assertTrue(firstAttempt is SmsResult.Error)

        val stored = localDataSource.getMessageById("local_1")!!
        assertEquals(MessageStatus.FAILED.name, stored.message.status)

        telephonyDataSource.nextSendFailure = null
        timeProvider.currentTimeMillis += SmsConstants.RETRY_BASE_BACKOFF_MILLIS + 100L

        val retryResult = retryUseCase("local_1")
        assertTrue(retryResult is SmsResult.Success)
        assertEquals(MessageStatus.SENT, (retryResult as SmsResult.Success).data.status)
    }

    @Test
    fun `mark read and delete conversation reject blank id`() = runBlocking {
        val markRead = MarkConversationReadUseCase(conversationRepository)
        val deleteConv = DeleteConversationUseCase(conversationRepository)
        val loadOlder = LoadOlderMessagesUseCase(messageRepository)

        assertTrue(markRead("") is SmsResult.Error)
        assertTrue(deleteConv("  ") is SmsResult.Error)
        assertTrue(loadOlder("", 5000L) is SmsResult.Error)
    }

    @Test
    fun `sync messages use case delegates to sync repository`() = runBlocking {
        val syncUseCase = SyncMessagesUseCase(syncRepository)
        val result = syncUseCase(forceFull = false)
        assertTrue(result is SmsResult.Success)
        assertEquals(0, (result as SmsResult.Success).data.importedCount)
    }

    private fun sampleMessage(
        status: MessageStatus,
        attemptCount: Int,
        lastAttemptAtMillis: Long?
    ): Message = Message(
        id = "m1",
        localId = "m1",
        conversationId = "10",
        senderId = "self",
        recipientAddress = "+15551234",
        body = "Test",
        type = MessageType.TEXT,
        status = status,
        deliveryState = DeliveryState(status, attemptCount, lastAttemptAtMillis),
        attachments = emptyList(),
        createdAtMillis = 900_000L,
        updatedAtMillis = 900_000L,
        isRead = true,
        isIncoming = false
    )
}
