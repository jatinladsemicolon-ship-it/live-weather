# FEATURE SPECIFICATION: SMS MODULE

This document describes the architecture, contracts, data flow, persistence, DI wiring, and test coverage for `smsModule` inside the Live Weather & Launcher application. It serves as the single-source-of-truth reference for developers and AI agents working on this feature.

---

## 1. Feature Overview & Current Scope

`smsModule` implements an **offline-first SMS/MMS messaging engine** built bottom-up following Clean Architecture + MVVM conventions:
* **Implemented:** `Core`, `Domain` (pure Kotlin), `Data` (Room + Android Telephony SMS/MMS/`SmsManager` + Contacts + Blocked Numbers/Keywords + Scheduled + Quick Reply + Groups + Private Vault + DataStore `SmsSettings`), `System Components` (`SmsReceiver`, `MmsReceiver`, `SmsSentResultReceiver`, `NotificationActionReceiver`, `ScheduledSmsReceiver`, `ScheduledSmsAlarmScheduler`, `AfterCallPhoneStateReceiver`, `AfterCallReminderReceiver`, `AfterCallReminderAlarmScheduler`, `SmsBootReceiver`, `HeadlessSmsSendService`, `SmsQueueFlushWorker`, `SmsSyncWorker`, `MmsSyncWorker`, `TrashAutoPurgeWorker`, `SmsNotificationHelper`, `DefaultSmsRoleHelper`), `DI` (Hilt), and `Unit/Repository Tests`.
* **Pending / Deferred:**
  * **Remaining UI Screens** (Search, Contact Picker, Bin/Trash, Starred, Scheduled, Blocked/Spam, Groups, Private Vault, SMS Settings, and `sms:`/`smsto:` deep-link intent filters on `ComposeActivity`).
  * **Instrumented DAO / Receiver Tests.**

---

## 2. Directory & Package Structure

```
com.jaydippatel.liveweather.smsModule
├── FEATURE_SPEC.md                                # This specification
├── core/
│   ├── AttachmentFileStore.kt                     # Attachment metadata abstraction + Android ContentResolver impl
│   ├── ConnectivityObserver.kt                    # Network connectivity Flow + current state check
│   ├── DispatcherProvider.kt                      # CoroutineDispatcher abstraction (main, io, default)
│   ├── SmsConstants.kt                      # Page size, limits, retry backoff, dedup window, sync cursor key
│   ├── SmsResult.kt                         # SmsResult<T>, SmsError, ValidationFailureReason
│   └── TimeAndIdProviders.kt                      # TimeProvider (SystemTimeProvider) & IdGenerator (UuidIdGenerator)
├── domain/                                        # Pure Kotlin only (no android.* imports)
│   ├── model/
│   │   └── SmsModels.kt                     # Conversation, Message, Participant, Attachment, enums, SyncState/Summary
│   ├── repository/
│   │   └── SmsRepositories.kt               # ConversationRepository, MessageRepository, MessageSender, MessageSyncRepository
│   ├── usecase/
│   │   └── SmsUseCases.kt                   # 8 use cases (Observe, Send, Retry, MarkRead, Delete, Sync, LoadOlder)
│   └── validation/
│       └── SmsValidation.kt                 # MessageValidator & RetryPolicy
├── data/
│   ├── datasource/
│   │   └── SmsLocalDataSource.kt            # Room local data source contract & RoomSmsLocalDataSource
│   ├── local/
│   │   ├── dao/SmsDaos.kt                   # ConversationDao, MessageDao, SyncCursorDao
│   │   └── entity/SmsEntities.kt            # 6 Room entities + MessageWithAttachments, ConversationWithParticipants
│   ├── mapper/
│   │   └── SmsMappers.kt                    # Entity/Telephony <-> Domain mappers + SmsErrorMapper
│   ├── repository/
│   │   ├── ConversationRepositoryImpl.kt          # Observe/get/markRead/delete conversations
│   │   ├── MessageRepositoryImpl.kt               # Observe/paginate/create outgoing/update delivery state
│   │   ├── MessageSenderImpl.kt                   # Offline-first send, retry, and queue flush
│   │   └── MessageSyncRepositoryImpl.kt           # Mutex-guarded incremental/full Telephony -> Room sync
│   └── telephony/
│       ├── TelephonyModels.kt                     # TelephonySmsRecord & SmsTelephonyDataSource contract
│       └── AndroidSmsTelephonyDataSource.kt # ContentResolver (Telephony.Sms) & SmsManager transport
└── di/
    └── SmsModule.kt                         # Hilt @Binds for Core, DataSources, and Repositories
```

Unit tests live under `app/src/test/java/com/jaydippatel/liveweather/smsModule/`:
* `FakeSmsFixtures.kt`
* `SmsValidationAndUseCaseTest.kt`
* `SmsRepositoryTest.kt`

---

## 3. Core Abstractions (`core/`)

* **`SmsResult<out T>` & `SmsError`:** Typed result wrapper with sealed errors: `NetworkUnavailable`, `PermissionDenied`, `NotFound`, `DefaultSmsAppRequired`, `ValidationError(ValidationFailureReason)`, `DatabaseError`, `SendFailed`, `SyncFailed`, `Unknown`.
* **`DispatcherProvider`:** Injected coroutine dispatchers (`main`, `io`, `default`) for deterministic testing.
* **`ConnectivityObserver`:** Reactive `Flow<Boolean>` + `isCurrentlyConnected()` backed by `ConnectivityManager.NetworkCallback`.
* **`TimeProvider` & `IdGenerator`:** Testable clock and UUID generation (`localId` for offline-created messages).
* **`AttachmentFileStore`:** Resolves `content://` and `file://` metadata (MIME type, file name, size, existence) without leaking `Context` into `domain/`.
* **`SmsConstants`:**
  * `DEFAULT_PAGE_SIZE = 30`
  * `MAX_MESSAGE_BODY_LENGTH = 5_000`
  * `MAX_ATTACHMENTS_PER_MESSAGE = 10`
  * `MAX_ATTACHMENT_SIZE_BYTES = 25 MB`
  * `MAX_RETRY_ATTEMPTS = 3`
  * `RETRY_BASE_BACKOFF_MILLIS = 5_000L` (exponential: `5s * 2^(attempt - 1)`)
  * `DUPLICATE_WINDOW_MILLIS = 3_000L`

---

## 4. Domain Layer (`domain/`)

Pure Kotlin with zero Android framework dependencies.

### Models
* `Conversation` (`id`, `type: ConversationType`, `title`, `participants`, `lastMessage`, `unreadCount`, `updatedAtMillis`, `isArchived`, `isPinned`, `isMuted`)
* `Message` (`id`, `localId`, `conversationId`, `senderId`, `recipientAddress`, `body`, `type: MessageType`, `status: MessageStatus`, `deliveryState: DeliveryState`, `attachments`, `createdAtMillis`, `updatedAtMillis`, `isRead`, `isIncoming`)
* `MessageStatus`: `QUEUED`, `SENDING`, `SENT`, `DELIVERED`, `READ`, `FAILED`
* `DeliveryState`: `status`, `attemptCount`, `lastAttemptAtMillis`, `failureReason`

### Business Rules & Use Cases
* **`MessageValidator`:** Rejects blank `conversationId`, blank `recipientAddress`, empty content (blank body with no attachments), body > 5,000 chars, > 10 attachments, or attachment > 25 MB.
* **`RetryPolicy`:** Allows retry only for `FAILED` or `QUEUED` messages under `MAX_RETRY_ATTEMPTS` and after exponential backoff has elapsed.
* **Use Cases:** `ObserveConversationsUseCase`, `ObserveMessagesUseCase`, `SendMessageUseCase`, `RetryMessageUseCase`, `MarkConversationReadUseCase`, `MarkConversationUnreadUseCase`, `DeleteConversationUseCase`, `SyncMessagesUseCase`, `LoadOlderMessagesUseCase`, plus extended use cases (`ArchiveConversationUseCase`, `PinConversationUseCase`, `MuteConversationUseCase`, `TrashConversationUseCase`, `RestoreConversationUseCase`, `StarMessageUseCase`, `SearchMessagesUseCase`, `BlockNumberUseCase`, `UnblockNumberUseCase`, `ScheduleMessageUseCase`, `CancelScheduledMessageUseCase`, `ResolveParticipantUseCase`, `HandleIncomingSmsUseCase`, `ObserveQuickMessagesUseCase`, `AddQuickMessageUseCase`, `DeleteQuickMessageUseCase`, `AddBlockedKeywordUseCase`, `RemoveBlockedKeywordUseCase`, `SetConversationPrivateUseCase`, `CheckCanReplyUseCase`, `SetPrivatePinUseCase`, `VerifyPrivatePinUseCase`, `ClearVaultPinUseCase`, `CreateGroupUseCase`, `SendGroupMessageUseCase`, `SyncMmsUseCase`, `ObserveAfterCallRemindersUseCase`, `CreateAfterCallReminderUseCase`, `DeleteAfterCallReminderUseCase`, `PurgeOldTrashedConversationsUseCase`).

---

## 5. Data Layer, Persistence & Sync (`data/`)

### Room Database (`AppDatabase` v10)
* Registered in `com.jaydippatel.liveweather.data.local.AppDatabase` (`version = 10`) and exposed via `DatabaseModule`.
* **Tables:** `sms_conversations`, `sms_participants`, `sms_conversation_participants`, `sms_messages`, `sms_attachments` (FK cascade delete on `messageId`), `sms_sync_cursors`, `sms_blocked_numbers`, `sms_blocked_keywords`, `sms_scheduled_messages`, `sms_quick_messages`, `sms_groups`, `sms_group_members`, `sms_private_vault_config`, `sms_after_call_reminders`.

### Offline-First Send Queue, Pagination & Conflict Handling
* **Send Flow:** `SendMessageUseCase` validates input, persists a `QUEUED` `MessageEntity` immediately in Room (updating conversation preview/timestamp), and calls `MessageSender.send`.
  * If offline: message stays `QUEUED` and is flushed later via `MessageSender.processPendingQueue()`.
  * If online: transitions `SENDING` → `SENT` via `AndroidSmsTelephonyDataSource.sendSms(...)` (multipart-aware via `SmsManager`, and inserts into `Telephony.Sms.Sent` when default SMS app), or `FAILED` with mapped `SmsError` on failure.
* **Pagination (`LoadOlderMessages`):** Queries Room (`createdAtMillis < beforeTimestampMillis`) first; if local cache is exhausted, queries `Telephony.Sms` for older rows, caches them in Room, and returns the domain list.
* **Sync & Conflict Handling (`MessageSyncRepositoryImpl`):**
  * Guarded by a `Mutex` and exposes `Flow<SyncState>` (`Idle`, `Syncing`, `Completed(SyncSummary)`, `Failed`).
  * Uses `SyncCursorEntity` (`telephony_sms_last_sync`) for incremental `DATE > cursor` queries (`forceFull = true` resets cursor to `0`).
  * **Deduplication:** Matches by `id` (`sms_<providerId>`) or content window (`conversationId`, `body`, `±3s`).
  * **Conflict Protection:** Never overwrites local messages in `QUEUED`, `SENDING`, or `FAILED` state with provider snapshots.

---

## 6. Dependency Injection (`di/SmsModule.kt`)

* Bound in `SingletonComponent` via `@Binds`: `DispatcherProvider`, `ConnectivityObserver`, `TimeProvider`, `IdGenerator`, `AttachmentFileStore`, `SmsLocalDataSource`, `SmsTelephonyDataSource`, `ConversationRepository`, `MessageRepository`, `MessageSender`, `MessageSyncRepository`.
* DAOs (`ConversationDao`, `MessageDao`, `SyncCursorDao`) are provided by `com.jaydippatel.liveweather.di.DatabaseModule`.

---

## 7. Testing Coverage

* Uses **JUnit 4 + `runBlocking` + hand-written fakes** (`FakeSmsFixtures.kt`) with no extra test libraries.
* Covers `MessageValidator`, `RetryPolicy`, all use cases, offline queue + flush, pagination fallback, incremental sync deduplication + conflict protection, and `SmsErrorMapper`.

---

## 8. Remaining / Upcoming Work

### 8.1 Presentation / UI Layer (Pending / Upcoming — XML + ViewBinding + MVVM)
*(Inbox, Chat, Archive, Default SMS Role, Profile/Details, and Quick Reply are already in `presentation/`.)*

* Search (`SearchMsgActivity`)
* New Message / Contact Picker (`SelectContactMsgActivity`, `SelectConversationMsgActivity`)
* Bin / Trash (`BinMsgActivity`)
* Starred Messages (`StarredMessagesMsgActivity`)
* Scheduled Messages (`ScheduledMessagesMsgActivity`)
* Blocked & Spam (`BlockedConversationsMsgActivity`, `BlockContactPickerMsgActivity`, `SpamBlockMsgActivity`, `CustomBlockingMsgActivity`)
* Groups (`CreateGroupMsgActivity`, `GroupChatMsgActivity`, `GroupDetailsMsgActivity`)
* Private Vault (`PinMsgActivity`, `SecurityQuestionMsgActivity`, `RecoveryEmailMsgActivity`, `PrivateConversationsMsgActivity`, `PrivateSettingsMsgActivity`)
* SMS Settings (`SettingsMsgActivity`)
* Deep-link intent filters (`sms:`, `smsto:`, `mms:`, `mmsto:` on `ComposeActivity` in `AndroidManifest.xml`)

### 8.2 Additional Testing
* Instrumented Room DAO tests and `AppDatabase` migration verification.
* Receiver and WorkManager integration tests.

